package ru.nsu.photoflow.infrastructure.db

import org.jetbrains.exposed.v1.core.dao.id.IntIdTable
import org.jetbrains.exposed.v1.core.dao.id.LongIdTable
import ru.nsu.photoflow.application.model.RunState

internal object Runs : IntIdTable("runs") {
    val pipelineId = integer("pipeline_id").index()
    val version = integer("version")
    val status = enumerationByName<RunState>("status", 16).default(RunState.PENDING)
    val createdAt = long("created_at")
    val startedAt = long("started_at").nullable()
    val finishedAt = long("finished_at").nullable()
    val pipeline = text("pipeline")
    val parameters = text("parameters")
    val blocks = text("blocks")
}

internal object RunEvents : LongIdTable("run_events") {
    val runId = integer("run_id").index()
    val payload = text("payload")
    val isLog = bool("is_log")
    val blockId = long("block_id").nullable()
}
