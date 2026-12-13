package ru.nsu.photoflow.application.service

import ru.nsu.photoflow.application.exception.BlockTypeMissingException
import ru.nsu.photoflow.application.exception.ConflictException
import ru.nsu.photoflow.application.model.BlockDefinition
import ru.nsu.photoflow.application.repository.BlockTypeRepository
import ru.nsu.photoflow.application.repository.PipelineRepository
import ru.nsu.photoflow.application.repository.TransactionRunner
import ru.nsu.photoflow.core.block_types.BlockInputState
import ru.nsu.photoflow.core.block_types.BlockTypeId
import ru.nsu.photoflow.core.block_types.BuiltinBlockTypeId
import ru.nsu.photoflow.core.block_types.builtin.CastBlockType
import ru.nsu.photoflow.core.block_types.builtin.CollectBlockType
import ru.nsu.photoflow.core.block_types.builtin.ExportBlockType
import ru.nsu.photoflow.core.block_types.builtin.ImportBlockType
import ru.nsu.photoflow.core.block_types.builtin.SplitBlockType
import ru.nsu.photoflow.core.parameters.ParamValueSet
import ru.nsu.photoflow.core.signature.BlockSignature

class BlockTypeService(
    private val repository: BlockTypeRepository,
    private val pipelines: PipelineRepository,
    private val transactions: TransactionRunner,
) {
    private val builtins =
        mapOf(
            BuiltinBlockTypeId.IMPORT to ImportBlockType(),
            BuiltinBlockTypeId.EXPORT to ExportBlockType(),
            BuiltinBlockTypeId.SPLIT to SplitBlockType(),
            BuiltinBlockTypeId.COLLECT to CollectBlockType(),
            BuiltinBlockTypeId.CAST to CastBlockType(),
        )

    fun getAll(): List<BlockDefinition<BlockTypeId>> =
        builtins.map { (id, type) -> BlockDefinition(BlockTypeId.Builtin(id), 1, type.getSignature()) } +
            repository.findAll()

    fun get(id: BlockTypeId): BlockDefinition<BlockTypeId> =
        when (id) {
            is BlockTypeId.Builtin -> BlockDefinition(id, 1, builtins.getValue(id.builtinId).getSignature())
            is BlockTypeId.User -> repository.findById(id) ?: throw BlockTypeMissingException()
        }

    fun infer(
        id: BlockTypeId,
        blockId: UInt,
        params: ParamValueSet,
        inputs: BlockInputState,
    ) = when (id) {
        is BlockTypeId.Builtin -> builtins.getValue(id.builtinId).getSignature(blockId, params, inputs)
        is BlockTypeId.User -> get(id).signature
    }

    private fun checkName(
        name: String,
        except: BlockTypeId.User? = null,
    ) {
        require(name.isNotBlank())
        val owner = repository.findIdByName(name)
        if (builtins.values.any { it.getSignature().name == name } || (owner != null && owner != except)) {
            throw ConflictException("Block type name already in use")
        }
    }

    fun create(name: String) =
        transactions.run {
            checkName(name)
            repository.create(BlockSignature(name))
        }

    private fun checkUsage(id: BlockTypeId.User) {
        val affected = pipelines.findAll().filter { pipeline -> pipeline.data.blocks.any { it.typeId == id } }
        if (affected.isNotEmpty()) {
            val ids = affected.joinToString { it.key.id.toString() }
            throw ConflictException("Used by pipelines: $ids")
        }
    }

    fun save(
        id: BlockTypeId.User,
        version: Int,
        signature: BlockSignature,
        action: String,
        confirm: Boolean,
    ) = transactions.run {
        require(action.isNotBlank())
        val old = get(id)
        if (version != old.version) versionConflict()
        checkName(signature.name, id)
        if (!confirm && old.signature != signature) checkUsage(id)
        val updated = BlockDefinition(id, version + 1, signature, action)
        if (!repository.update(updated, version)) versionConflict()
        updated
    }

    private fun versionConflict(): Nothing = throw ConflictException("Block type changed. Reload before saving.")

    fun delete(id: BlockTypeId.User) {
        transactions.run {
            checkUsage(id)
            if (!repository.deleteById(id)) throw BlockTypeMissingException()
        }
    }
}
