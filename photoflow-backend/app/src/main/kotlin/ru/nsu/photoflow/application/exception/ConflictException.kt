package ru.nsu.photoflow.application.exception

class ConflictException(
    message: String,
    val affectedPipelineIds: List<UInt> = emptyList(),
) : RuntimeException(message)
