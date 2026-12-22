package ru.nsu.photoflow.presentation.dto

import kotlinx.serialization.Serializable
import ru.nsu.photoflow.core.pipeline.BlockSet
import ru.nsu.photoflow.core.pipeline.Connection
import ru.nsu.photoflow.core.signature.ParamSchema

@Serializable
data class CreatePipelineRequest(
    val name: String,
    val directory: String? = null,
    val parameters: ParamSchema = ParamSchema(),
    val blocks: BlockSet = BlockSet(),
    val connections: Set<Connection> = emptySet(),
)
