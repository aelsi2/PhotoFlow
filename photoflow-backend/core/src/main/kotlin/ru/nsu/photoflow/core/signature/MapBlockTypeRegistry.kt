package ru.nsu.photoflow.core.signature

import ru.nsu.photoflow.core.block_types.BlockInputState
import ru.nsu.photoflow.core.block_types.BlockType
import ru.nsu.photoflow.core.block_types.BlockTypeId
import ru.nsu.photoflow.core.parameters.ParamValueSet
import ru.nsu.photoflow.core.pipeline.Block

/**
 * Block type registry implementation based on a map.
 */
class MapBlockTypeRegistry(private val types: Map<BlockTypeId, BlockType>) : BlockTypeRegistry {
    constructor(vararg types: Pair<BlockTypeId, BlockType>) : this(types.associate { it })
    constructor() : this(mapOf())

    override fun isKnown(blockTypeId: BlockTypeId): Boolean = types[blockTypeId] != null

    override fun resolve(block: Block, params: ParamValueSet, inputs: BlockInputState): BlockSignature {
        require(isKnown(block.typeId)) {
            "Unknown type id: ${block.typeId}"
        }
        return types[block.typeId]!!.getSignature(block.id, params, inputs)
    }
}