package ru.nsu.photoflow.application.exception

class ConflictException(
    message: String,
) : RuntimeException(message)

sealed class PipelineException(
    message: String,
    cause: Throwable? = null,
) : RuntimeException(message, cause)

class PipelineNotFoundException(
    id: UInt,
) : PipelineException("Pipeline with id=$id not found")

class InvalidPipelineException(
    message: String,
) : PipelineException(message)
