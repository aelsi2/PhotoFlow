package ru.nsu.photoflow.presentation.mapper

import ru.nsu.photoflow.core.signature.BlockSignature
import ru.nsu.photoflow.presentation.dto.InferBlockTypeResponse

fun BlockSignature.toResponse() = InferBlockTypeResponse(outputs.associate { it.key to it.type })
