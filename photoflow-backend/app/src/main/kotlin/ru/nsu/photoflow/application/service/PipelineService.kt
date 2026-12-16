package ru.nsu.photoflow.application.service

import ru.nsu.photoflow.application.exception.ConflictException
import ru.nsu.photoflow.application.exception.InvalidPipelineException
import ru.nsu.photoflow.application.exception.PipelineNotFoundException
import ru.nsu.photoflow.application.repository.PipelineRepository
import ru.nsu.photoflow.application.repository.PipelineUpdateResult
import ru.nsu.photoflow.application.repository.TransactionRunner
import ru.nsu.photoflow.core.pipeline.Pipeline

class PipelineService(
    private val repository: PipelineRepository,
    private val validator: PipelineValidator,
    private val transactions: TransactionRunner,
) {
    fun getAll(): List<Pipeline> = repository.findAll()

    fun getById(id: UInt): Pipeline = repository.findById(id) ?: throw PipelineNotFoundException(id)

    private fun validateName(name: String) {
        if (name.isBlank()) throw InvalidPipelineException("Pipeline name must not be blank")
    }

    fun create(name: String): Pipeline {
        validateName(name)
        return repository.create(name)
    }

    fun save(pipeline: Pipeline): Pipeline =
        transactions.run {
            validateName(pipeline.data.name)
            validator.validate(pipeline.data)
            when (val result = repository.update(pipeline)) {
                is PipelineUpdateResult.Saved -> result.pipeline
                PipelineUpdateResult.VersionConflict ->
                    throw ConflictException("Pipeline changed. Reload its current version before saving.")
                PipelineUpdateResult.NotFound -> throw PipelineNotFoundException(pipeline.key.id)
            }
        }

    fun delete(id: UInt) {
        if (!repository.deleteById(id)) {
            throw PipelineNotFoundException(id)
        }
    }
}
