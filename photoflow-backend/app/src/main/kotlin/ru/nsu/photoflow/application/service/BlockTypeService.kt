package ru.nsu.photoflow.application.service

import ru.nsu.photoflow.application.exception.BlockTypeMissingException
import ru.nsu.photoflow.application.exception.ConflictException
import ru.nsu.photoflow.application.exception.InvalidBlockTypeException
import ru.nsu.photoflow.application.model.BlockDefinition
import ru.nsu.photoflow.application.repository.BlockTypeRepository
import ru.nsu.photoflow.application.repository.TransactionRunner
import ru.nsu.photoflow.core.block_types.BlockTypeId
import ru.nsu.photoflow.core.block_types.BuiltinBlockTypeId
import ru.nsu.photoflow.core.parameters.ParamValueSet
import ru.nsu.photoflow.core.pipeline.Pipeline
import ru.nsu.photoflow.core.signature.BlockSignature

class BlockTypeService(
    private val repository: BlockTypeRepository,
    private val pipelines: PipelineService,
    private val inference: InferenceService,
    private val transactions: TransactionRunner,
) {
    private val builtins =
        BuiltinBlockTypeId.entries.associate { type ->
            val id = BlockTypeId.Builtin(type)
            id to BlockDefinition(id, 1, inference.infer(id, ParamValueSet(), emptyMap()))
        }

    fun getAll(): List<BlockDefinition<BlockTypeId>> = builtins.values + repository.findAll()

    fun get(id: BlockTypeId): BlockDefinition<BlockTypeId> =
        when (id) {
            is BlockTypeId.Builtin -> builtins.getValue(id)
            is BlockTypeId.User -> repository.findById(id) ?: throw BlockTypeMissingException()
        }

    private fun checkName(
        name: String,
        except: BlockTypeId.User? = null,
    ) {
        if (name.isBlank()) throw InvalidBlockTypeException("Block type name must not be blank")
        val owner = repository.findIdByName(name)
        if (builtins.values.any { it.signature.name == name } || (owner != null && owner != except)) {
            throw ConflictException("Block type name already in use")
        }
    }

    fun create(name: String) =
        transactions.run {
            checkName(name)
            val literal =
                name
                    .replace("\\", "\\\\")
                    .replace("'", "\\'")
                    .replace("\n", "\\n")
                    .replace("\r", "\\r")
            repository.create(BlockSignature(name), "blockType { name '$literal' }\n")
        }

    private fun using(id: BlockTypeId.User) = pipelines.getAll().filter { id in it.data.collectBlockTypes() }

    private fun checkAffected(affected: List<Pipeline>) {
        val ids = affected.map { it.key.id }
        if (ids.isNotEmpty()) throw ConflictException("Affected pipelines: ${ids.joinToString()}", ids)
    }

    fun save(
        id: BlockTypeId.User,
        version: Int,
        script: String,
        confirm: Boolean,
    ): BlockDefinition<BlockTypeId.User> {
        if (version < 1) throw InvalidBlockTypeException("Version must be positive")
        if (get(id).version != version) versionConflict()
        val signature = inference.initialSignature(script)
        return transactions.run {
            val old = get(id)
            if (version != old.version) versionConflict()
            checkName(signature.name, id)
            val candidates =
                if (!confirm && old.script != script) {
                    using(id).filter { pipelines.isValid(it.data) }
                } else {
                    emptyList()
                }
            val updated = BlockDefinition(id, version + 1, signature, script)
            if (!repository.update(updated, version)) versionConflict()
            if (!confirm) checkAffected(candidates.filterNot { pipelines.isValid(it.data) })
            updated
        }
    }

    private fun versionConflict(): Nothing = throw ConflictException("Block type changed. Reload before saving.")

    fun delete(id: BlockTypeId.User) {
        transactions.run {
            get(id)
            checkAffected(using(id))
            if (!repository.deleteById(id)) throw BlockTypeMissingException()
        }
    }
}
