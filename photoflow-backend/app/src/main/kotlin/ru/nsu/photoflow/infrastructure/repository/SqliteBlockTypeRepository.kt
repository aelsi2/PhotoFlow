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
import ru.nsu.photoflow.infrastructure.db.BlockTypesTable as Types

class SqliteBlockTypeRepository(
    private val database: Database,
) : BlockTypeRepository {
    override fun findAll() =
        transaction(database) {
            Types.selectAll().map { it.toDefinition() }
        }

    override fun findById(id: BlockTypeId.User) =
        transaction(database) {
            Types
                .selectAll()
                .where { Types.id eq id.id.toInt() }
                .singleOrNull()
                ?.toDefinition()
        }

    override fun findIdByName(name: String) =
        transaction(database) {
            Types
                .select(Types.id)
                .where { Types.name eq name }
                .singleOrNull()
                ?.toUserId()
        }

    override fun create(signature: BlockSignature) =
        transaction(database) {
            val key =
                Types.insert {
                    it[Types.name] = signature.name
                    it[Types.signature] = ModelSerializer.NETWORK.encodeToString(signature)
                } get Types.id
            BlockDefinition(BlockTypeId.User(key.value.toUInt()), 1, signature)
        }

    override fun update(
        definition: BlockDefinition<BlockTypeId.User>,
        expectedVersion: Int,
    ) = transaction(database) {
        val id = definition.id.id.toInt()
        Types.update({ (Types.id eq id) and (Types.version eq expectedVersion) }) {
            it[Types.name] = definition.signature.name
            it[Types.version] = definition.version
            it[Types.signature] = ModelSerializer.NETWORK.encodeToString(definition.signature)
            it[Types.action] = definition.action
        } == 1
    }

    override fun deleteById(id: BlockTypeId.User) =
        transaction(database) {
            Types.deleteWhere { Types.id eq id.id.toInt() } == 1
        }
}

private fun ResultRow.toUserId() = BlockTypeId.User(this[Types.id].value.toUInt())

private fun ResultRow.toDefinition() =
    BlockDefinition(
        toUserId(),
        this[Types.version],
        ModelSerializer.NETWORK.decodeFromString<BlockSignature>(this[Types.signature]),
        this[Types.action],
    )
