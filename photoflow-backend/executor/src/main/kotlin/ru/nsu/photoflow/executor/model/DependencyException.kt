package ru.nsu.photoflow.executor.model

/**
 * Thrown when awaiting an output of a block if it fails.
 */
class DependencyException(val blockId: UInt, cause: Throwable?) : Exception("Block dependency failed: $blockId", cause)