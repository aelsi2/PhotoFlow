package ru.nsu.photoflow.core.pipeline

import kotlinx.serialization.Serializable

/**
 * Pipeline with its key and data. The key is to be stored in the database, and the data - in a separate file.
 */
@Serializable
data class Pipeline(
    val key: PipelineKey,
    val data: PipelineData,
)