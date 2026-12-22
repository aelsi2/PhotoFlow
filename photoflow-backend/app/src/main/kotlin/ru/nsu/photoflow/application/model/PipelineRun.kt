package ru.nsu.photoflow.application.model

import kotlinx.serialization.Serializable
import ru.nsu.photoflow.core.parameters.ParamValueSet
import ru.nsu.photoflow.core.pipeline.Pipeline
import ru.nsu.photoflow.core.runs.events.BlockStatus
import ru.nsu.photoflow.core.runs.events.RunEvent

@Serializable
enum class RunState {
    PENDING,
    RUNNING,
    FINISHED,
    ERROR,
    CANCELLED,
    INVALID,
}

@Serializable
data class RunSummary(
    val id: UInt,
    val pipelineId: UInt,
    val version: UInt,
    val status: RunState,
    val createdAt: Long,
    val startedAt: Long?,
    val finishedAt: Long?,
)

data class PipelineRun(
    val summary: RunSummary,
    val pipeline: Pipeline,
    val parameters: ParamValueSet,
    val blocks: Map<UInt, BlockStatus>,
)

data class RunTask(
    val run: PipelineRun,
    val scripts: Map<UInt, String>,
)

data class RecordedEvent(
    val id: Long,
    val event: RunEvent,
)
