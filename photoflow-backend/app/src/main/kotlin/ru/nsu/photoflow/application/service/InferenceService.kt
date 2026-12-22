package ru.nsu.photoflow.application.service

import ru.nsu.photoflow.application.exception.BlockTypeMissingException
import ru.nsu.photoflow.application.repository.BlockTypeRepository
import ru.nsu.photoflow.core.block_types.BlockInputState
import ru.nsu.photoflow.core.block_types.BlockTypeId
import ru.nsu.photoflow.core.block_types.registry.BlockTypeRegistry
import ru.nsu.photoflow.core.block_types.registry.BuiltInBlockTypeRegistry
import ru.nsu.photoflow.core.block_types.registry.CompositeBlockTypeRegistry
import ru.nsu.photoflow.core.parameters.ParamValueSet
import ru.nsu.photoflow.core.pipeline.Block
import ru.nsu.photoflow.core.pipeline.BlockPosition
import ru.nsu.photoflow.core.signature.BlockSignature

class InferenceService(
    private val repository: BlockTypeRepository,
    private val evaluator: ScriptInference,
) {
    internal fun initialSignature(script: String) = evaluator.evaluate(script, requireRun = true)

    internal fun registryFor(ids: Set<BlockTypeId>): BlockTypeRegistry {
        val users = ids.filterIsInstance<BlockTypeId.User>()
        if (users.isEmpty()) return BuiltInBlockTypeRegistry
        val scripts = users.mapNotNull(repository::findById).associate { it.id to requireNotNull(it.script) }
        return CompositeBlockTypeRegistry(BuiltInBlockTypeRegistry, UserBlockTypeRegistry(evaluator, scripts))
    }

    fun infer(
        id: BlockTypeId,
        params: ParamValueSet,
        inputs: BlockInputState,
        blockId: UInt = 0u,
    ): BlockSignature {
        val registry = registryFor(setOf(id))
        if (!registry.isKnown(id)) throw BlockTypeMissingException()
        return registry.resolve(Block(blockId, BlockPosition(0.0, 0.0), id, params), params, inputs)
    }
}

private class UserBlockTypeRegistry(
    private val evaluator: ScriptInference,
    private val scripts: Map<BlockTypeId.User, String>,
) : BlockTypeRegistry {
    override fun isKnown(blockTypeId: BlockTypeId) = blockTypeId is BlockTypeId.User && blockTypeId in scripts

    override fun resolve(
        block: Block,
        params: ParamValueSet,
        inputs: BlockInputState,
    ): BlockSignature {
        val id = block.typeId
        require(id is BlockTypeId.User)
        return evaluator.evaluate(scripts.getValue(id), block.id, params, inputs)
    }
}
