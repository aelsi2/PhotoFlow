package ru.nsu.photoflow.application.exception

class BlockTypeMissingException : RuntimeException("Block type not found")

class InvalidBlockTypeException(
    message: String,
) : RuntimeException(message)

class InferenceUnavailableException(
    message: String,
) : RuntimeException(message)
