package ru.nsu.photoflow.infrastructure.repository

import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update
import ru.nsu.photoflow.application.exception.ConflictException
import ru.nsu.photoflow.application.repository.PipelineRepository
import ru.nsu.photoflow.application.repository.PipelineUpdateResult
import ru.nsu.photoflow.core.pipeline.Pipeline
import ru.nsu.photoflow.core.pipeline.PipelineData
import ru.nsu.photoflow.core.pipeline.PipelineKey
import ru.nsu.photoflow.infrastructure.db.PipelinesTable
import ru.nsu.photoflow.infrastructure.db.Runs
import ru.nsu.photoflow.infrastructure.db.publish
import ru.nsu.photoflow.infrastructure.db.retire
import ru.nsu.photoflow.infrastructure.files.PipelineFiles

class SqlitePipelineRepository(
    private val database: Database,
    private val files: PipelineFiles,
) : PipelineRepository {
    private fun checkName(
        name: String,
        except: UInt? = null,
    ) {
        val owner =
            PipelinesTable
                .select(PipelinesTable.id)
                .where { PipelinesTable.name eq name }
                .singleOrNull()
                ?.get(PipelinesTable.id)
        if (owner != null && owner.value.toUInt() != except) throw ConflictException("Pipeline name already in use")
    }

    override fun create(data: PipelineData): Pipeline =
        transaction(database) {
            checkName(data.name)
            val id = PipelinesTable.insert { it[PipelinesTable.name] = data.name } get PipelinesTable.id
            val key = PipelineKey(id.value.toUInt(), 1u)
            val pipeline = Pipeline(key, data)
            publish(files, pipeline)
            pipeline
        }

    override fun update(pipeline: Pipeline): PipelineUpdateResult =
        transaction(database) {
            val key = pipeline.key
            checkName(pipeline.data.name, key.id)
            val nextKey = key.copy(version = key.version + 1u)
            val updated =
                PipelinesTable.update({
                    (PipelinesTable.id eq key.id.toInt()) and (PipelinesTable.version eq key.version.toInt())
                }) {
                    it[name] = pipeline.data.name
                    it[version] = nextKey.version.toInt()
                }
            if (updated == 0) {
                return@transaction if (keyFor(key.id) == null) {
                    PipelineUpdateResult.NotFound
                } else {
                    PipelineUpdateResult.VersionConflict
                }
            }
            files.load(key)
            val saved = pipeline.copy(key = nextKey)
            publish(files, saved, previous = key)
            PipelineUpdateResult.Saved(saved)
        }

    override fun findAll(): List<Pipeline> =
        transaction(database) {
            PipelinesTable.selectAll().map { files.load(it.toKey()) }
        }

    override fun findById(id: UInt): Pipeline? =
        transaction(database) {
            keyFor(id)?.let(files::load)
        }

    override fun deleteById(id: UInt): Boolean =
        transaction(database) {
            val key = keyFor(id) ?: return@transaction false
            val active =
                Runs
                    .select(Runs.id)
                    .where {
                        (Runs.pipelineId eq id.toInt()) and Runs.finishedAt.isNull()
                    }.limit(1)
            if (!active.empty()) throw ConflictException("Cannot delete a pipeline with active runs")
            val deleted = PipelinesTable.deleteWhere { PipelinesTable.id eq id.toInt() } > 0
            if (deleted) retire(files, key)
            deleted
        }

    private fun keyFor(id: UInt) =
        PipelinesTable
            .selectAll()
            .where { PipelinesTable.id eq id.toInt() }
            .singleOrNull()
            ?.toKey()
}

private fun ResultRow.toKey() =
    PipelineKey(
        id = this[PipelinesTable.id].value.toUInt(),
        version = this[PipelinesTable.version].toUInt(),
    )
