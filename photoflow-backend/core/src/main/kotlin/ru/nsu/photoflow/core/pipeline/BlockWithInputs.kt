package ru.nsu.photoflow.core.pipeline

import kotlinx.serialization.Serializable

/**
 * A block paired with its input connections. Produced by [PipelineData.topoSort].
 */
@Serializable
data class BlockWithInputs(
    val block: Block,
    val inputs: Map<String, Output>,
) {
    @Serializable
    data class Output(
        val block: BlockWithInputs,
        val blockOutputKey: String,
    )
}