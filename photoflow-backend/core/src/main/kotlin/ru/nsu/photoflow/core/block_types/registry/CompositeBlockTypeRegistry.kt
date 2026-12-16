package ru.nsu.photoflow.core.block_types.registry

import ru.nsu.photoflow.core.block_types.BlockInputState
import ru.nsu.photoflow.core.block_types.BlockTypeId
import ru.nsu.photoflow.core.parameters.ParamValueSet
import ru.nsu.photoflow.core.pipeline.Block
import ru.nsu.photoflow.core.signature.BlockSignature

/**
 * An implementation of [BlockTypeRegistry] that finds the first matching registry and forwards [resolve] to it.
 */
class CompositeBlockTypeRegistry(private val registries: List<BlockTypeRegistry>) : BlockTypeRegistry {
    constructor(vararg registries: BlockTypeRegistry) : this(registries.toList())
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
}