package ru.nsu.photoflow.presentation.dto

import kotlinx.serialization.Serializable
import ru.nsu.photoflow.application.model.RunSummary
import ru.nsu.photoflow.core.parameters.ParamValueSet
import ru.nsu.photoflow.core.runs.events.BlockStatus

@Serializable
data class CreateRunRequest(
    val parameters: ParamValueSet = ParamValueSet(),
)

@Serializable
data class RunResponse(
    val run: RunSummary,
    val pipeline: PipelineResponse,
    val parameters: ParamValueSet,
    val blocks: Map<UInt, BlockStatus>,
)
