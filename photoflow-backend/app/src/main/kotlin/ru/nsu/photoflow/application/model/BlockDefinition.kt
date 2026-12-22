package ru.nsu.photoflow.application.model

import ru.nsu.photoflow.core.block_types.BlockTypeId
import ru.nsu.photoflow.core.signature.BlockSignature

data class BlockDefinition<out T : BlockTypeId>(
    val id: T,
    val version: Int,
    val signature: BlockSignature,
    val script: String? = null,
)
