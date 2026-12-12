package ru.nsu.photoflow.core.pipeline

import kotlinx.serialization.Serializable

/**
 * Connection between two ports of two blocks in a pipeline.
 */
@Serializable
data class Connection(
    val fromId: UInt,
    val toId: UInt,
    val fromPort: String,
    val toPort: String,
)
