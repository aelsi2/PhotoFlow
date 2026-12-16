package ru.nsu.photoflow.core.block_types.registry

import ru.nsu.photoflow.core.block_types.BlockInputState
import ru.nsu.photoflow.core.block_types.BlockTypeId
import ru.nsu.photoflow.core.parameters.ParamValueSet
import ru.nsu.photoflow.core.pipeline.Block
import ru.nsu.photoflow.core.signature.BlockSignature

/**
 *  Interface for a registry resolving block signatures by block type IDs.
 */
interface BlockTypeRegistry {
    /**
     * Checks if the block type with the specified is present in the registry.
     */
    fun isKnown(blockTypeId: BlockTypeId): Boolean

    /**
     * Resolves the signature for a block based on the current parameter values and input connections.
     */
    fun resolve(block: Block, params: ParamValueSet, inputs: BlockInputState): BlockSignature
}