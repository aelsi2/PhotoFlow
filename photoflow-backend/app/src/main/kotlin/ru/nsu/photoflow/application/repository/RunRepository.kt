package ru.nsu.photoflow.application.repository

import ru.nsu.photoflow.application.model.PipelineRun
import ru.nsu.photoflow.application.model.RecordedEvent
import ru.nsu.photoflow.application.model.RunSummary
import ru.nsu.photoflow.application.model.RunTask
import ru.nsu.photoflow.core.parameters.ParamValueSet
import ru.nsu.photoflow.core.pipeline.Pipeline
import ru.nsu.photoflow.core.runs.events.Log
import ru.nsu.photoflow.core.runs.events.RunEvent

interface RunRepository {
    fun create(
        pipeline: Pipeline,
        parameters: ParamValueSet,
    ): PipelineRun

    fun getAll(
        pipelineId: UInt?,
        active: Boolean? = null,
    ): List<RunSummary>

    fun find(id: UInt): PipelineRun?

    fun record(event: RunEvent)

    fun events(
        id: UInt,
        after: Long,
    ): List<RecordedEvent>

    fun logs(
        id: UInt,
        blockId: UInt?,
    ): List<Log>
}

interface RunDispatcher {
    fun schedule(task: RunTask)

    fun cancel(id: UInt)
}
