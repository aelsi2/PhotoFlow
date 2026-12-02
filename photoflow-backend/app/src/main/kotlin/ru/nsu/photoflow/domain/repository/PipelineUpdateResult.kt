package ru.nsu.photoflow.domain.repository

sealed interface PipelineUpdateResult {
    data object Success : PipelineUpdateResult

    data object NotFound : PipelineUpdateResult
}
