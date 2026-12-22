package ru.nsu.photoflow.presentation.mapper

import ru.nsu.photoflow.application.model.BlockDefinition
import ru.nsu.photoflow.core.block_types.BlockTypeId
import ru.nsu.photoflow.presentation.dto.BlockTypeResponse

fun BlockDefinition<BlockTypeId>.toResponse() = BlockTypeResponse(id, version, signature, script)
