package ru.nsu.photoflow.application.repository

import ru.nsu.photoflow.core.pipeline.Pipeline

sealed interface PipelineUpdateResult {
    data class Saved(
        val pipeline: Pipeline,
    ) : PipelineUpdateResult

    data object NotFound : PipelineUpdateResult

    data object VersionConflict : PipelineUpdateResult
}
