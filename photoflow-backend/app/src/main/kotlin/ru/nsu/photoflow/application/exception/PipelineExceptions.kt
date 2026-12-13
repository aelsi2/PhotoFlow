package ru.nsu.photoflow.application.exception

sealed class PipelineException(
    message: String,
    cause: Throwable? = null,
) : RuntimeException(message, cause)

class PipelineNotFoundException(
    id: Int,
) : PipelineException("Pipeline with id=$id not found")

class InvalidPipelineException(
    message: String,
    cause: Throwable? = null,
) : PipelineException(message, cause)
