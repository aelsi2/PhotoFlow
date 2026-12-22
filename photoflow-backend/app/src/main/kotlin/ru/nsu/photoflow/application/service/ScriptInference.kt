package ru.nsu.photoflow.application.service

import org.codehaus.groovy.control.MultipleCompilationErrorsException
import org.codehaus.groovy.control.messages.SyntaxErrorMessage
import ru.nsu.photoflow.application.exception.InferenceUnavailableException
import ru.nsu.photoflow.application.exception.InvalidBlockTypeException
import ru.nsu.photoflow.core.block_types.BlockInputState
import ru.nsu.photoflow.core.block_types.GroovyBlockType
import ru.nsu.photoflow.core.block_types.groovy.BlockScriptHost
import ru.nsu.photoflow.core.parameters.ParamValueSet
import ru.nsu.photoflow.core.signature.BlockSignature
import java.util.concurrent.ExecutionException
import java.util.concurrent.Future
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.SynchronousQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

private const val MAX_THREADS = 4
private const val TIMEOUT_SECONDS = 5L

class ScriptInference : AutoCloseable {
    private val workers =
        ThreadPoolExecutor(
            MAX_THREADS,
            MAX_THREADS,
            0L,
            TimeUnit.MILLISECONDS,
            SynchronousQueue(),
            Thread
                .ofPlatform()
                .daemon()
                .name("script-inference-", 0)
                .factory(),
        )

    fun evaluate(
        script: String,
        blockId: UInt = 0u,
        params: ParamValueSet = ParamValueSet(),
        inputs: BlockInputState = emptyMap(),
        requireRun: Boolean = false,
    ): BlockSignature {
        val task =
            try {
                workers.submit<BlockSignature> {
                    val compiled = BlockScriptHost.compile(script)
                    if (requireRun && compiled.run().runClosure == null) {
                        throw InvalidBlockTypeException("Missing run section")
                    }
                    GroovyBlockType(compiled).getSignature(blockId, params, inputs).also { it.validateDefinition() }
                }
            } catch (_: RejectedExecutionException) {
                throw InferenceUnavailableException("All inference threads are busy")
            }
        return awaitSignature(task)
    }

    private fun awaitSignature(task: Future<BlockSignature>): BlockSignature =
        try {
            task.get(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        } catch (_: TimeoutException) {
            task.cancel(true)
            throw InferenceUnavailableException("Block signature evaluation timed out")
        } catch (e: InterruptedException) {
            task.cancel(true)
            Thread.currentThread().interrupt()
            throw e
        } catch (e: ExecutionException) {
            throw scriptError(e)
        }

    private fun scriptError(failure: ExecutionException): InvalidBlockTypeException {
        val cause = failure.cause
        if (cause is InvalidBlockTypeException) return cause
        val error =
            (cause as? MultipleCompilationErrorsException)
                ?.errorCollector
                ?.errors
                ?.filterIsInstance<SyntaxErrorMessage>()
                ?.firstOrNull()
                ?.cause
        val message = error?.let { "Line ${it.line}, column ${it.startColumn}: ${it.originalMessage}" }
        return InvalidBlockTypeException(message ?: "Invalid Groovy block script")
    }

    override fun close() {
        workers.shutdownNow()
    }
}
