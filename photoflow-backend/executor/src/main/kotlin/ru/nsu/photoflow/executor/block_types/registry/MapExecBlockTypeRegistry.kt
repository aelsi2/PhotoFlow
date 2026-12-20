package ru.nsu.photoflow.executor.block_types.registry

import ru.nsu.photoflow.core.block_types.BlockInputState
import ru.nsu.photoflow.core.block_types.BlockType
import ru.nsu.photoflow.core.block_types.BlockTypeId
import ru.nsu.photoflow.core.parameters.ParamValueSet
import ru.nsu.photoflow.core.pipeline.Block
import ru.nsu.photoflow.core.pipeline.BlockState
import ru.nsu.photoflow.core.signature.BlockSignature
import ru.nsu.photoflow.executor.block_types.ExecAction
import ru.nsu.photoflow.executor.block_types.ExecBlockType

/**
 * An implementation of [ExecBlockTypeRegistry] based on a [BlockTypeId] -> [BlockType] map.
 */
class MapExecBlockTypeRegistry(private val types: Map<BlockTypeId, ExecBlockType>) : ExecBlockTypeRegistry {
    constructor(vararg types: Pair<BlockTypeId, ExecBlockType>) : this(types.associate { it })
    constructor() : this(mapOf())

    override fun isKnown(blockTypeId: BlockTypeId): Boolean = types[blockTypeId] != null

    override fun resolve(block: Block, params: ParamValueSet, inputs: BlockInputState): BlockSignature {
        val typeId = block.typeId
        require(isKnown(typeId)) {
            "Unknown type id: $typeId"
        }
        return types.getValue(typeId).getSignature(block.id, params, inputs)
    }

    override fun getAction(blockState: BlockState): ExecAction {
        val typeId = blockState.block.typeId
        require(isKnown(typeId)) {
            "Unknown type id: $typeId"
        }
        return types.getValue(typeId).getAction(blockState)
    }
}