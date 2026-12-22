package ru.nsu.photoflow.presentation.dto

import kotlinx.serialization.Serializable
import ru.nsu.photoflow.core.signature.OutputType

@Serializable
data class InferBlockTypeResponse(
    val outputs: Map<String, OutputType>,
)
