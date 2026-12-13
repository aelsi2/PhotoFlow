package ru.nsu.photoflow.application.service

import kotlinx.serialization.Serializable
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.neq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update
import ru.nsu.photoflow.application.exception.ConflictException
import ru.nsu.photoflow.application.repository.PipelineRepository
import ru.nsu.photoflow.core.block_types.BlockInputState
import ru.nsu.photoflow.core.block_types.BlockTypeId
import ru.nsu.photoflow.core.block_types.BuiltinBlockTypeId
import ru.nsu.photoflow.core.block_types.builtin.CastBlockType
import ru.nsu.photoflow.core.block_types.builtin.CollectBlockType
import ru.nsu.photoflow.core.block_types.builtin.ExportBlockType
import ru.nsu.photoflow.core.block_types.builtin.ImportBlockType
import ru.nsu.photoflow.core.block_types.builtin.SplitBlockType
import ru.nsu.photoflow.core.parameters.ParamValueSet
import ru.nsu.photoflow.core.serialization.ModelSerializer
import ru.nsu.photoflow.core.signature.BlockSignature
import ru.nsu.photoflow.infrastructure.db.BlockTypesTable as Types

@Serializable
data class BlockDefinition(
    val id: BlockTypeId,
    val version: Int,
    val signature: BlockSignature,
    val action: String? = null,
)

class BlockTypeMissing : RuntimeException()

class BlockTypeService(
    private val db: Database,
    private val pipelines: PipelineRepository,
) {
    private val builtins =
        mapOf(
            BuiltinBlockTypeId.IMPORT to ImportBlockType(),
            BuiltinBlockTypeId.EXPORT to ExportBlockType(),
            BuiltinBlockTypeId.SPLIT to SplitBlockType(),
            BuiltinBlockTypeId.COLLECT to CollectBlockType(),
            BuiltinBlockTypeId.CAST to CastBlockType(),
        )

    private fun ResultRow.definition() =
        BlockDefinition(
            BlockTypeId.User(this[Types.id].value.toUInt()),
            this[Types.version],
            ModelSerializer.NETWORK.decodeFromString(this[Types.signature]),
            this[Types.action],
        )

    fun getAll() =
        transaction(db) {
            builtins.map { (id, type) -> BlockDefinition(BlockTypeId.Builtin(id), 1, type.getSignature()) } +
                Types.selectAll().map { it.definition() }
        }

    fun get(id: BlockTypeId): BlockDefinition =
        when (id) {
            is BlockTypeId.Builtin -> BlockDefinition(id, 1, builtins.getValue(id.builtinId).getSignature())
            is BlockTypeId.User ->
                transaction(db) {
                    Types
                        .selectAll()
                        .where { Types.id eq id.id.toInt() }
                        .singleOrNull()
                        ?.definition() ?: throw BlockTypeMissing()
                }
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
        except: Int = 0,
    ) {
        require(name.isNotBlank())
        if (builtins.values.any { it.getSignature().name == name } ||
            Types.selectAll().where { (Types.name eq name) and (Types.id neq except) }.any()
        ) {
            throw ConflictException("Block type name already in use")
        }
    }

    fun create(name: String) =
        transaction(db) {
            checkName(name)
            val signature = BlockSignature(name)
            val key =
                Types.insert {
                    it[Types.name] = name
                    it[Types.signature] = ModelSerializer.NETWORK.encodeToString(signature)
                } get Types.id
            BlockDefinition(BlockTypeId.User(key.value.toUInt()), 1, signature)
        }

    private fun checkUsage(id: BlockTypeId.User) {
        val affected = pipelines.findAll().filter { pipeline -> pipeline.data.blocks.any { it.typeId == id } }
        if (affected.isNotEmpty()) throw ConflictException("Used by pipelines: " + affected.joinToString { it.key.id.toString() })
    }

    fun save(
        id: BlockTypeId.User,
        version: Int,
        signature: BlockSignature,
        action: String,
        confirm: Boolean,
    ) = transaction(db) {
        require(action.isNotBlank())
        val old = get(id)
        if (version != old.version) throw ConflictException("Block type changed. Reload before saving.")
        checkName(signature.name, id.id.toInt())
        if (!confirm && old.signature != signature) checkUsage(id)
        Types.update({ Types.id eq id.id.toInt() }) {
            it[Types.name] = signature.name
            it[Types.version] = version + 1
            it[Types.signature] = ModelSerializer.NETWORK.encodeToString(signature)
            it[Types.action] = action
        }
        BlockDefinition(id, version + 1, signature, action)
    }

    fun delete(id: BlockTypeId.User) {
        transaction(db) {
            get(id)
            checkUsage(id)
            Types.deleteWhere { Types.id eq id.id.toInt() }
        }
    }
}
