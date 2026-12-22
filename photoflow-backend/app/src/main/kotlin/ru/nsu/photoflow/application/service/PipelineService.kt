package ru.nsu.photoflow.application.service

import ru.nsu.photoflow.application.exception.ConflictException
import ru.nsu.photoflow.application.exception.InvalidPipelineException
import ru.nsu.photoflow.application.exception.PipelineNotFoundException
import ru.nsu.photoflow.application.repository.PipelineRepository
import ru.nsu.photoflow.application.repository.PipelineUpdateResult
import ru.nsu.photoflow.core.block_types.registry.BlockTypeRegistry
import ru.nsu.photoflow.core.pipeline.Pipeline
import ru.nsu.photoflow.core.pipeline.PipelineData
import ru.nsu.photoflow.core.signature.PipelineResolver
import ru.nsu.photoflow.core.signature.PipelineValidator

class PipelineService(
    private val repository: PipelineRepository,
    private val types: BlockTypeRegistry,
) {
    fun getAll() = repository.findAll()

    fun getById(id: UInt): Pipeline = repository.findById(id) ?: throw PipelineNotFoundException(id)

    fun create(data: PipelineData): Pipeline {
        validate(data)
        return repository.create(data)
    }

    private fun validate(data: PipelineData) {
        if (data.name.isBlank()) throw InvalidPipelineException("Pipeline name must not be blank")
        data.connections.firstOrNull { it.toId !in data.blocks.byKey }?.let {
            throw InvalidPipelineException("Unknown destination block ${it.toId}")
        }
        val sorted = data.topoSort()
        rejectErrors(sorted.errors)
        val resolved = PipelineResolver(sorted, types).resolve()
        rejectErrors(resolved.errors)
        rejectErrors(PipelineValidator(resolved).validate().errors)
    }

    private fun rejectErrors(errors: List<*>) {
        if (errors.isNotEmpty()) {
            val message =
                errors.joinToString("\n") { error ->
                    when (error) {
                        is PipelineResolver.Error.TypeResolveError -> "Unresolved block ${error.blockId}"
                        else -> error.toString()
                    }
                }
            throw InvalidPipelineException(message)
        }
    }

    fun save(pipeline: Pipeline): Pipeline {
        validate(pipeline.data)
        return when (val result = repository.update(pipeline)) {
            is PipelineUpdateResult.Saved -> result.pipeline
            PipelineUpdateResult.VersionConflict -> throw ConflictException("Pipeline changed. Reload before saving.")
            PipelineUpdateResult.NotFound -> throw PipelineNotFoundException(pipeline.key.id)
        }
    }

    fun delete(id: UInt) {
        if (!repository.deleteById(id)) {
            throw PipelineNotFoundException(id)
        }
    }
}
