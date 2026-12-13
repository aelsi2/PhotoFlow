package ru.nsu.photoflow.application.service

import ru.nsu.photoflow.application.exception.PipelineNotFoundException
import ru.nsu.photoflow.domain.model.Pipeline
import ru.nsu.photoflow.domain.model.PipelineName
import ru.nsu.photoflow.domain.repository.PipelineRepository
import ru.nsu.photoflow.domain.repository.PipelineUpdateResult

class PipelineService(
    private val repository: PipelineRepository,
    private val validator: PipelineValidator,
) {
    fun getAll(): List<Pipeline> = repository.findAll()

    fun getById(id: Int): Pipeline = repository.findById(id) ?: throw PipelineNotFoundException(id)

    fun create(name: PipelineName): Pipeline = repository.create(name)

    fun save(pipeline: Pipeline): Pipeline {
        validator.validate(pipeline.data)
        return when (val result = repository.update(pipeline)) {
            is PipelineUpdateResult.Success -> pipeline.copy(version = pipeline.version + 1)
            is PipelineUpdateResult.NotFound -> throw PipelineNotFoundException(pipeline.id)
        }
    }

    fun delete(id: Int) {
        if (!repository.deleteById(id)) {
            throw PipelineNotFoundException(id)
        }
    }
}
