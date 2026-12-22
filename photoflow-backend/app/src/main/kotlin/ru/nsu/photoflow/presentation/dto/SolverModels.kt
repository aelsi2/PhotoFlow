package ru.nsu.photoflow.presentation.dto

import kotlinx.serialization.Serializable
import ru.nsu.photoflow.core.artifact_types.ArtifactPattern
import ru.nsu.photoflow.core.pipeline.BlockSet
import ru.nsu.photoflow.core.pipeline.Connection
import ru.nsu.photoflow.core.signature.ParamSchema
import ru.nsu.photoflow.core.signature.TypeTag

@Serializable
data class FindPipelinesRequest(
    val inputType: ArtifactPattern,
    val outputType: ArtifactPattern,
    val outputTags: Set<TypeTag> = emptySet(),
)

@Serializable
data class BuildPipelineRequest(
    val planId: String,
    val inputPath: String? = null,
    val selectedOptionIds: List<Int> = emptyList(),
)

@Serializable
data class SolverOption(
    val id: Int,
    val description: String,
)

@Serializable
data class ChoiceResponse(
    val description: String,
    val options: List<SolverOption>,
)

@Serializable
data class PlanResponse(
    val planId: String,
    val choices: List<ChoiceResponse>,
    val truncated: Boolean,
    val status: String = "success",
)

@Serializable
data class NoPlanResponse(
    val status: String,
    val reason: String,
)

@Serializable
data class PipelineDraft(
    val parameters: ParamSchema,
    val blocks: BlockSet,
    val connections: Set<Connection>,
)
