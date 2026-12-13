package ru.nsu.photoflow.presentation.dto

import kotlinx.serialization.Serializable
import ru.nsu.photoflow.core.block_types.BlockTypeId
import ru.nsu.photoflow.core.signature.BlockSignature

@Serializable
data class BlockTypeResponse(
    val id: BlockTypeId,
    val version: Int,
    val signature: BlockSignature,
    val action: String?,
)
