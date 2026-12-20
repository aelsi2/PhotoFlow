package ru.nsu.photoflow.executor.block_types.registry

import ru.nsu.photoflow.core.block_types.BlockInputState
import ru.nsu.photoflow.core.block_types.BlockTypeId
import ru.nsu.photoflow.core.parameters.ParamValueSet
import ru.nsu.photoflow.core.pipeline.Block
import ru.nsu.photoflow.core.pipeline.BlockState
import ru.nsu.photoflow.core.signature.BlockSignature
import ru.nsu.photoflow.executor.block_types.ExecAction

/**
 * An implementation of [ExecBlockTypeRegistry] that finds the first matching registry and forwards [resolve] to it.
 */
class CompositeExecBlockTypeRegistry(private val registries: List<ExecBlockTypeRegistry>) : ExecBlockTypeRegistry {
    constructor(vararg registries: ExecBlockTypeRegistry) : this(registries.toList())
    constructor() : this(listOf())

    override fun isKnown(blockTypeId: BlockTypeId): Boolean = registries.any { it.isKnown(blockTypeId) }

    override fun resolve(
        block: Block,
        params: ParamValueSet,
        inputs: BlockInputState
    ): BlockSignature {
        val registry = registries.firstOrNull { it.isKnown(block.typeId) }
        require(registry != null) {
            "Unknown type id: ${block.typeId}"
        }
        return registry.resolve(block, params, inputs)
    }

    override fun getAction(blockState: BlockState): ExecAction {
        val registry = registries.firstOrNull { it.isKnown(blockState.block.typeId) }
        require(registry != null) {
            "Unknown type id: ${blockState.block.typeId}"
        }
        return registry.getAction(blockState)
    }
}