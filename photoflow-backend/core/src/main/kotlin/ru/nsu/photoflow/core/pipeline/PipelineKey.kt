package ru.nsu.photoflow.core.pipeline

import kotlinx.serialization.Serializable

/**
 * A key that identifies a pipeline in the system.
 */
@Serializable
data class PipelineKey(
    val id: UInt,
    val version: UInt,
)
