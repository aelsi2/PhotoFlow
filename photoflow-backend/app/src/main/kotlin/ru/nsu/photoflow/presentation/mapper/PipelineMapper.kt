package ru.nsu.photoflow.presentation.mapper

import ru.nsu.photoflow.application.exception.InvalidPipelineException
import ru.nsu.photoflow.core.pipeline.Pipeline
import ru.nsu.photoflow.core.pipeline.PipelineData
import ru.nsu.photoflow.core.pipeline.PipelineKey
import ru.nsu.photoflow.presentation.dto.CreatePipelineRequest
import ru.nsu.photoflow.presentation.dto.PipelineResponse
import ru.nsu.photoflow.presentation.dto.SavePipelineRequest

fun CreatePipelineRequest.toPipelineData(): PipelineData {
    if (parameters.any { it.bindable }) throw InvalidPipelineException("Pipeline parameters require bindable=false")
    return PipelineData(name, directory, parameters, blocks, connections)
}

fun SavePipelineRequest.toPipeline(id: UInt): Pipeline {
    if (version < 1) throw InvalidPipelineException("Pipeline version must be positive")
    if (parameters.any { it.bindable }) throw InvalidPipelineException("Pipeline parameters require bindable=false")
    return Pipeline(
        key = PipelineKey(id, version.toUInt()),
        data = PipelineData(name, directory, parameters, blocks, connections),
    )
}

fun Pipeline.toResponse() =
    PipelineResponse(
        id = key.id.toInt(),
        name = data.name,
        version = key.version.toInt(),
        directory = data.directory,
        parameters = data.params,
        blocks = data.blocks,
        connections = data.connections,
    )
