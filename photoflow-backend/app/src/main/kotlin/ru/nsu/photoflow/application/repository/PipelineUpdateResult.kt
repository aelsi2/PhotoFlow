package ru.nsu.photoflow.application.repository

sealed interface PipelineUpdateResult {
    data object Success : PipelineUpdateResult

    data object NotFound : PipelineUpdateResult
}
