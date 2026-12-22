package ru.nsu.photoflow.infrastructure.repository

import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update
import ru.nsu.photoflow.application.model.BlockDefinition
import ru.nsu.photoflow.application.repository.BlockTypeRepository
import ru.nsu.photoflow.core.block_types.BlockTypeId
import ru.nsu.photoflow.core.serialization.ModelSerializer
import ru.nsu.photoflow.core.signature.BlockSignature
import ru.nsu.photoflow.infrastructure.db.databaseFile
import ru.nsu.photoflow.infrastructure.files.BlockScripts
import java.nio.file.Path
import ru.nsu.photoflow.infrastructure.db.BlockTypesTable as Types

class SqliteBlockTypeRepository(
    private val database: Database,
) : BlockTypeRepository {
    private val scripts = transaction(database) { BlockScripts(Path.of("${databaseFile()}.block-types")) }

    override fun findAll() =
        transaction(database) {
            Types.selectAll().map { it.toDefinition(scripts) }
        }

    override fun findById(id: BlockTypeId.User) =
        transaction(database) {
            Types
                .selectAll()
                .where { Types.id eq id.id.toInt() }
                .singleOrNull()
                ?.toDefinition(scripts)
        }

    override fun findIdByName(name: String) =
        transaction(database) {
            Types
                .select(Types.id)
                .where { Types.name eq name }
                .singleOrNull()
                ?.toUserId()
        }

    override fun create(
        signature: BlockSignature,
        script: String,
    ) = transaction(database) {
        val key =
            Types.insert {
                it[Types.name] = signature.name
                it[Types.signature] = ModelSerializer.NETWORK.encodeToString(signature)
            } get Types.id
        scripts.save(this, key.value, 1, script)
        BlockDefinition(BlockTypeId.User(key.value.toUInt()), 1, signature, script)
    }

    override fun update(
        definition: BlockDefinition<BlockTypeId.User>,
        expectedVersion: Int,
    ) = transaction(database) {
        val id = definition.id.id.toInt()
        val updated =
            Types.update({ (Types.id eq id) and (Types.version eq expectedVersion) }) {
                it[Types.name] = definition.signature.name
                it[Types.version] = definition.version
                it[Types.signature] = ModelSerializer.NETWORK.encodeToString(definition.signature)
            } == 1
        if (updated) {
            scripts.save(this, id, definition.version, requireNotNull(definition.script))
            scripts.retire(this, id, expectedVersion)
        }
        updated
    }

    override fun deleteById(id: BlockTypeId.User) =
        transaction(database) {
            val key = id.id.toInt()
            val version =
                Types
                    .select(Types.version)
                    .where { Types.id eq key }
                    .singleOrNull()
                    ?.get(Types.version)
                    ?: return@transaction false
            val deleted = Types.deleteWhere { Types.id eq key } == 1
            if (deleted) scripts.retire(this, key, version)
            deleted
        }
}

private fun ResultRow.toUserId() = BlockTypeId.User(this[Types.id].value.toUInt())

private fun ResultRow.toDefinition(scripts: BlockScripts) =
    BlockDefinition(
        toUserId(),
        this[Types.version],
        ModelSerializer.NETWORK.decodeFromString<BlockSignature>(this[Types.signature]),
        scripts.read(this[Types.id].value, this[Types.version]),
    )
