package ru.nsu.photoflow.domain.model

import ru.nsu.photoflow.core.pipeline.BlockSet
import ru.nsu.photoflow.core.pipeline.PipelineData
import ru.nsu.photoflow.core.signature.ParamSchema

data class Pipeline(
    val id: Int,
    val name: PipelineName,
    val version: Int = 1,
    val data: PipelineData = PipelineData(name.value, null, ParamSchema(), BlockSet(), emptySet()),
)
