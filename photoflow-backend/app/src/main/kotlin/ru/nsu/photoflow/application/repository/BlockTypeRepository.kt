package ru.nsu.photoflow.application.repository

import ru.nsu.photoflow.application.model.BlockDefinition
import ru.nsu.photoflow.core.block_types.BlockTypeId
import ru.nsu.photoflow.core.signature.BlockSignature

interface BlockTypeRepository {
    fun findAll(): List<BlockDefinition<BlockTypeId.User>>

    fun findById(id: BlockTypeId.User): BlockDefinition<BlockTypeId.User>?

    fun findIdByName(name: String): BlockTypeId.User?

    fun create(
        signature: BlockSignature,
        script: String,
    ): BlockDefinition<BlockTypeId.User>

    fun update(
        definition: BlockDefinition<BlockTypeId.User>,
        expectedVersion: Int,
    ): Boolean

    fun deleteById(id: BlockTypeId.User): Boolean
}
