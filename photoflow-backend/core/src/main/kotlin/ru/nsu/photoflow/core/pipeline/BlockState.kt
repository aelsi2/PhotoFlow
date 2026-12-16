package ru.nsu.photoflow.core.pipeline

import ru.nsu.photoflow.core.signature.BlockSignature

/**
 * A block paired with its input connections and optionally its signature. Produced by [PipelineData.topoSort].
 */
data class BlockState(
    val block: Block,
    val inputs: Map<String, Output>,
    val signature: BlockSignature? = null
) {
    data class Output(
        val block: BlockState,
        val blockOutputKey: String,
    )
}