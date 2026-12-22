package ru.nsu.photoflow.application.service

import ru.nsu.photoflow.application.exception.ConflictException
import ru.nsu.photoflow.application.exception.InvalidPipelineException
import ru.nsu.photoflow.application.model.RunSummary
import ru.nsu.photoflow.application.model.RunTask
import ru.nsu.photoflow.application.repository.BlockTypeRepository
import ru.nsu.photoflow.application.repository.RunDispatcher
import ru.nsu.photoflow.application.repository.RunRepository
import ru.nsu.photoflow.application.repository.TransactionRunner
import ru.nsu.photoflow.core.block_types.BlockTypeId
import ru.nsu.photoflow.core.parameters.ParamValueSet
import ru.nsu.photoflow.core.pipeline.Pipeline
import ru.nsu.photoflow.core.runs.events.Log

class RunNotFoundException(
    id: UInt,
) : RuntimeException("Run with id=$id not found")

class RunService(
    private val runs: RunRepository,
    private val pipelines: PipelineService,
    private val types: BlockTypeRepository,
    private val transactions: TransactionRunner,
    private val dispatcher: RunDispatcher,
) {
    @Synchronized
    fun create(
        pipelineId: UInt,
        parameters: ParamValueSet,
    ) = transactions
        .run {
            val pipeline = pipelines.getById(pipelineId)
            val values = pipeline.resolve(parameters)
            val scripts =
                pipeline.data.collectBlockTypes().filterIsInstance<BlockTypeId.User>().associate {
                    val script =
                        types.findById(it)?.script
                            ?: throw InvalidPipelineException("Unknown block type ${it.id}")
                    it.id to script
                }
            RunTask(runs.create(pipeline, values), scripts)
        }.also(dispatcher::schedule)
        .run.summary

    private fun Pipeline.resolve(parameters: ParamValueSet): ParamValueSet {
        val values = parameters.withDefaults(data.params)
        if (values.keys != data.params.byKey.keys) throw InvalidPipelineException("Missing or unknown run parameters")
        for (param in data.params) {
            if (!param.type.match(values.getValue(param.key))) {
                throw InvalidPipelineException("Invalid value for ${param.key}")
            }
        }
        return values
    }

    fun getAll(active: Boolean? = null) = runs.getAll(null, active)

    fun getAllFor(pipelineId: UInt): List<RunSummary> {
        pipelines.getById(pipelineId)
        return runs.getAll(pipelineId)
    }

    fun getById(id: UInt) = runs.find(id) ?: throw RunNotFoundException(id)

    @Synchronized
    fun cancel(id: UInt) {
        if (getById(id).summary.finishedAt != null) throw ConflictException("Run already finished")
        dispatcher.cancel(id)
    }

    fun logs(
        id: UInt,
        blockId: UInt?,
    ): List<Log> {
        getById(id)
        return runs.logs(id, blockId)
    }

    fun events(
        id: UInt,
        after: Long,
    ) = runs.events(id, after)
}
