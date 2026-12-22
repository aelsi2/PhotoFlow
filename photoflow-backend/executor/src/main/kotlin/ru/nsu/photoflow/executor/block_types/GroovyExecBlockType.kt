package ru.nsu.photoflow.executor.block_types

import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import ru.nsu.photoflow.core.block_types.BlockType
import ru.nsu.photoflow.core.block_types.GroovyBlockType
import ru.nsu.photoflow.core.block_types.groovy.BlockScriptHost
import ru.nsu.photoflow.core.block_types.groovy.EmptyClosure
import ru.nsu.photoflow.core.pipeline.BlockState
import ru.nsu.photoflow.core.runs.events.LogSeverity
import ru.nsu.photoflow.executor.BlockContext
import ru.nsu.photoflow.executor.block_types.groovy.BlockRunBuilder
import ru.nsu.photoflow.executor.cache.CacheKey
import ru.nsu.photoflow.executor.cache.CacheKey.Companion.sha256
import ru.nsu.photoflow.executor.events.ExecLoggerWriter
import ru.nsu.photoflow.executor.model.Artifact

class GroovyExecBlockType(private val compiledScript: BlockScriptHost.CompiledScript) :
    BlockType by GroovyBlockType(compiledScript), ExecBlockType {
    private val blockHash = compiledScript.sha256()

    override fun getAction(blockState: BlockState): ExecAction = GroovyExecAction(blockState)

    private inner class GroovyExecAction(
        private val blockState: BlockState,
    ) : SimpleAction(requireNotNull(blockState.signature)) {
        override suspend fun runSingle(
            inputs: Map<String, Artifact>, context: BlockContext, instanceId: Int
        ): Map<String, Artifact> {
            val outputKeys = signature.outputs.byKey.mapValues { (key, _) ->
                CacheKey.forOutput(
                    key,
                    blockHash,
                    context.blockId,
                    blockState.block.params,
                    inputs.mapValues { (_, value) -> value.cacheKey }
                )
            }

            return context.cacheManager.withTransaction(
                outputs = outputKeys,
                onCacheHit = {
                    context.statusTracker.onCacheHit()
                },
                noSkip = signature.isRoot
            ) {
                context.statusTracker.onQueued()
                withContext(context.processDispatcher) {
                    context.statusTracker.onStarted()
                    val runBuilder = BlockRunBuilder(
                        context = context,
                        blockState = blockState,
                        inputs = inputs,
                        cacheTransactionBuilder = this@withTransaction
                    )
                    ExecLoggerWriter(context.logger, LogSeverity.INFO).use { outWriter ->
                        ExecLoggerWriter(context.logger, LogSeverity.WARN).use { errWriter ->
                            runInterruptible {
                                val scriptHost = compiledScript.run(
                                    outWriter = outWriter,
                                    errWriter = errWriter
                                )
                                runBuilder.apply(scriptHost.runClosure ?: EmptyClosure)
                            }
                        }
                    }
                    context.statusTracker.onFinished()
                }
            }
        }
    }
}