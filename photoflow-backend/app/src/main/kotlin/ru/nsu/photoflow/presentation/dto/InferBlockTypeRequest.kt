package ru.nsu.photoflow.presentation.dto

import kotlinx.serialization.Serializable
import ru.nsu.photoflow.core.block_types.BlockInputState
import ru.nsu.photoflow.core.block_types.BlockTypeId
import ru.nsu.photoflow.core.parameters.ParamValueSet

@Serializable
data class InferBlockTypeRequest(
    val blockTypeId: BlockTypeId,
    val inputs: BlockInputState = emptyMap(),
    val parameters: ParamValueSet = ParamValueSet(),
    val blockId: UInt = 0u,
)
