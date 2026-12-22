package ru.nsu.photoflow.infrastructure.repository

import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greater
import org.jetbrains.exposed.v1.core.isNotNull
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import org.jetbrains.exposed.v1.jdbc.andWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update
import ru.nsu.photoflow.application.model.PipelineRun
import ru.nsu.photoflow.application.model.RecordedEvent
import ru.nsu.photoflow.application.model.RunState
import ru.nsu.photoflow.application.model.RunSummary
import ru.nsu.photoflow.application.repository.RunRepository
import ru.nsu.photoflow.core.parameters.ParamValueSet
import ru.nsu.photoflow.core.pipeline.Pipeline
import ru.nsu.photoflow.core.runs.events.BlockStatus
import ru.nsu.photoflow.core.runs.events.BlockStatusUpdate
import ru.nsu.photoflow.core.runs.events.Log
import ru.nsu.photoflow.core.runs.events.RunEvent
import ru.nsu.photoflow.core.runs.events.RunStatus
import ru.nsu.photoflow.core.runs.events.RunStatusUpdate
import ru.nsu.photoflow.core.serialization.ModelSerializer
import ru.nsu.photoflow.infrastructure.db.RunEvents
import ru.nsu.photoflow.infrastructure.db.Runs

private val json = ModelSerializer.FILE
private const val EVENT_BATCH = 128

class SqliteRunRepository(
    private val database: Database,
) : RunRepository {
    init {
        transaction(database) {
            SchemaUtils.create(Runs, RunEvents)
            Runs
                .select(Runs.id)
                .where { Runs.finishedAt.isNull() }
                .map { it[Runs.id].value.toUInt() }
                .forEach { record(RunStatusUpdate(it, RunStatus.ERROR)) }
        }
    }

    override fun create(
        pipeline: Pipeline,
        parameters: ParamValueSet,
    ) = transaction(database) {
        val initial = pipeline.data.blocks.associate { it.id to BlockStatus(0, 0, 0, 0, false) }
        val id =
            Runs.insert {
                it[Runs.pipelineId] = pipeline.key.id.toInt()
                it[Runs.version] = pipeline.key.version.toInt()
                it[Runs.createdAt] = System.currentTimeMillis()
                it[Runs.pipeline] = json.encodeToString(pipeline)
                it[Runs.parameters] = json.encodeToString(parameters)
                it[Runs.blocks] = json.encodeToString(initial)
            } get Runs.id
        checkNotNull(find(id.value.toUInt()))
    }

    override fun getAll(
        pipelineId: UInt?,
        active: Boolean?,
    ) = transaction(database) {
        val query =
            Runs.select(
                Runs.id,
                Runs.pipelineId,
                Runs.version,
                Runs.status,
                Runs.createdAt,
                Runs.startedAt,
                Runs.finishedAt,
            )
        if (pipelineId != null) query.andWhere { Runs.pipelineId eq pipelineId.toInt() }
        if (active != null) query.andWhere { if (active) Runs.finishedAt.isNull() else Runs.finishedAt.isNotNull() }
        query
            .orderBy(Runs.finishedAt.isNull() to SortOrder.DESC, Runs.id to SortOrder.DESC)
            .map { it.summary() }
    }

    override fun find(id: UInt) =
        transaction(database) {
            Runs.selectAll().where { Runs.id eq id.toInt() }.singleOrNull()?.let {
                PipelineRun(
                    it.summary(),
                    json.decodeFromString(it[Runs.pipeline]),
                    json.decodeFromString(it[Runs.parameters]),
                    json.decodeFromString(it[Runs.blocks]),
                )
            }
        }

    @Synchronized
    override fun record(event: RunEvent) {
        transaction(database) {
            val key = event.runId.toInt()
            val active = (Runs.id eq key) and Runs.finishedAt.isNull()
            when (event) {
                is RunStatusUpdate -> {
                    val updated =
                        Runs.update({ active }) {
                            it[status] = RunState.valueOf(event.status.name)
                            val time = if (event.status.isTerminal) finishedAt else startedAt
                            it[time] = event.timestampMs
                        }
                    if (updated == 0) return@transaction
                    if (event.status.isTerminal) finishBlocks(event)
                }
                is BlockStatusUpdate -> {
                    val row = Runs.select(Runs.blocks).where { active }.singleOrNull() ?: return@transaction
                    val states = json.decodeFromString<MutableMap<UInt, BlockStatus>>(row[Runs.blocks])
                    states[event.blockId] = event.blockStatus
                    Runs.update({ active }) { it[blocks] = json.encodeToString(states) }
                }
                is Log -> if (Runs.select(Runs.id).where { active }.empty()) return@transaction
            }
            append(event)
        }
    }

    private fun finishBlocks(event: RunStatusUpdate) {
        val key = event.runId.toInt()
        val row = Runs.select(Runs.blocks).where { Runs.id eq key }.single()
        val states = json.decodeFromString<MutableMap<UInt, BlockStatus>>(row[Runs.blocks])
        val active = states.filterValues { it.numRunning != 0 || it.numQueued != 0 }
        if (active.isEmpty()) return
        for ((id, status) in active) {
            val final = status.copy(numQueued = 0, numRunning = 0)
            states[id] = final
            append(BlockStatusUpdate(event.runId, id, final, event.timestampMs))
        }
        Runs.update({ Runs.id eq key }) { it[blocks] = json.encodeToString(states) }
    }

    private fun append(event: RunEvent) {
        RunEvents.insert {
            it[runId] = event.runId.toInt()
            it[isLog] = event is Log
            it[blockId] = (event as? Log)?.blockId?.toLong()
            it[payload] = json.encodeToString(event)
        }
    }

    override fun events(
        id: UInt,
        after: Long,
    ) = transaction(database) {
        RunEvents
            .selectAll()
            .where { (RunEvents.runId eq id.toInt()) and (RunEvents.id greater after) }
            .orderBy(RunEvents.id)
            .limit(EVENT_BATCH)
            .map { RecordedEvent(it[RunEvents.id].value, json.decodeFromString(it[RunEvents.payload])) }
    }

    override fun logs(
        id: UInt,
        blockId: UInt?,
    ) = transaction(database) {
        val query = RunEvents.selectAll().where { (RunEvents.runId eq id.toInt()) and (RunEvents.isLog eq true) }
        if (blockId != null) query.andWhere { RunEvents.blockId eq blockId.toLong() }
        query.orderBy(RunEvents.id).map { json.decodeFromString<RunEvent>(it[RunEvents.payload]) as Log }
    }
}

private fun ResultRow.summary() =
    RunSummary(
        this[Runs.id].value.toUInt(),
        this[Runs.pipelineId].toUInt(),
        this[Runs.version].toUInt(),
        this[Runs.status],
        this[Runs.createdAt],
        this[Runs.startedAt],
        this[Runs.finishedAt],
    )
