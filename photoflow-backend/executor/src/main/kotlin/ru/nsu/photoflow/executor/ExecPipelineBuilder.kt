package ru.nsu.photoflow.executor

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import ru.nsu.photoflow.core.block_types.registry.BlockTypeRegistry
import ru.nsu.photoflow.core.parameters.ParamValueSet
import ru.nsu.photoflow.core.pipeline.BlockState
import ru.nsu.photoflow.core.pipeline.PipelineData
import ru.nsu.photoflow.core.pipeline.PipelineSorter
import ru.nsu.photoflow.core.runs.RunEventReporter
import ru.nsu.photoflow.core.signature.PipelineBindingResolver
import ru.nsu.photoflow.core.signature.PipelineResolver
import ru.nsu.photoflow.core.signature.PipelineValidator
import ru.nsu.photoflow.executor.block_types.registry.BuiltInExecBlockTypeRegistry
import ru.nsu.photoflow.executor.block_types.registry.CompositeExecBlockTypeRegistry
import ru.nsu.photoflow.executor.block_types.registry.ExecBlockTypeRegistry
import ru.nsu.photoflow.executor.cache.DiskCacheManager
import ru.nsu.photoflow.executor.model.ExecBlock
import ru.nsu.photoflow.executor.model.ExecPipeline
import kotlin.io.path.Path

class ExecPipelineBuilder(
    private val eventReporter: RunEventReporter,
    private val processDispatcher: CoroutineDispatcher,
) {

    fun build(
        pipeline: PipelineData,
        params: ParamValueSet,
        userTypeRegistry: ExecBlockTypeRegistry,
        runId: UInt
    ): ExecPipeline {
        val typeRegistry = CompositeExecBlockTypeRegistry(
            BuiltInExecBlockTypeRegistry,
            userTypeRegistry
        )
        val blocks = pipeline.normalize(typeRegistry, params)

        val cacheDirectory = pipeline.directory?.let(::Path)?.resolve(".photoFlow")
        val cacheManager = DiskCacheManager(cacheDirectory)
        val pipelineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val pipelineContext = PipelineContext(
            runId = runId,
            cacheManager = cacheManager,
            coroutineScope = pipelineScope,
            processDispatcher = processDispatcher,
            eventReporter = eventReporter
        )

        val execBlocks = HashMap<UInt, ExecBlock>()
        val rootBlocks = ArrayList<ExecBlock>()
        for (blockState in blocks) {
            val blockContext = pipelineContext.makeBlockContext(blockState.block.id)
            val execAction = typeRegistry.getAction(blockState)
            val inputs = blockState.inputs.mapValues { (_, output) ->
                execBlocks.getValue(output.block.block.id).outputs.getValue(output.blockOutputKey)
            }
            val execBlock = ExecBlock(
                action = execAction,
                inputs = inputs,
                context = blockContext
            )
            execBlocks[blockState.block.id] = execBlock
            if (blockState.signature!!.isRoot) {
                rootBlocks.addLast(execBlock)
            }
        }

        return ExecPipeline(
            rootBlocks = rootBlocks,
            pipelineContext = pipelineContext
        )
    }

    private fun PipelineData.normalize(
        typeRegistry: BlockTypeRegistry,
        pipelineParams: ParamValueSet
    ): List<BlockState> {
        val result = this
            .let(::PipelineSorter)
            .let(PipelineSorter::sort)
            .let(PipelineSorter.Result::throwIfError)
            .let { PipelineResolver(it, typeRegistry) }
            .let(PipelineResolver::resolve)
            .let(PipelineResolver.Result::throwIfError)
            .let { PipelineValidator(it) }
            .let(PipelineValidator::validate)
            .let(PipelineValidator.Result::throwIfError)
            .let { PipelineBindingResolver(it, pipelineParams) }
            .let(PipelineBindingResolver::resolveBindings)
            .let(PipelineBindingResolver.Result::throwIfError)
        // clojure (-> ) moment
        return result.blocks
    }

}