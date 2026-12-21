package ru.nsu.photoflow.executor.model

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import ru.nsu.photoflow.core.runs.events.LogSeverity
import ru.nsu.photoflow.executor.BlockContext
import ru.nsu.photoflow.executor.block_types.ExecAction
import java.io.PrintWriter
import java.io.StringWriter


/**
 * A single block in the execution model.
 */
class ExecBlock(
    private val action: ExecAction,
    private val inputs: Map<String, ExecPort>,
    private val context: BlockContext,
) {
    private val runResult: Deferred<Map<String, SplitNode>> =
        context.coroutineScope.async(start = CoroutineStart.LAZY) {
            runGuarded {
                action.run(inputs, context)
            }
        }

    /**
     * The output ports of the block that can have their values awaited.
     *
     * Awaiting the value of any port causes the block action to run. The action is not run more than once.
     */
    val outputs: Map<String, ExecPort> = action.signature.outputs.byKey.mapValues { (key, _) ->
        ExecPort(context.coroutineScope.async(start = CoroutineStart.LAZY) {
            runResult.await().getValue(key).guard()
        })
    }

    /**
     * Runs the block action, if it has not run yet.
     */
    suspend fun runToCompletion(): Map<String, SplitNode> = runResult.await().apply {
        values.map { context.coroutineScope.async { it.awaitAll() } }.awaitAll()
    }

    private fun SplitNode.guard(): SplitNode = when (this) {
        is SplitNode.Leaf -> SplitNode.Leaf(
            context.coroutineScope.async(start = CoroutineStart.LAZY) {
                runGuarded { artifact.await() }
            }
        )

        is SplitNode.Branch -> SplitNode.Branch(
            context.coroutineScope.async(start = CoroutineStart.LAZY) {
                runGuarded { children.await().map { it.guard() } }
            }
        )
    }

    private inline fun <T> runGuarded(block: () -> T): T {
        try {
            return block()
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (depError: DependencyException) {
            throw depError
        } catch (error: Throwable) {
            val writer = StringWriter()
            PrintWriter(writer).use { pw ->
                error.printStackTrace(pw)
            }
            for (line in writer.toString().lineSequence()) {
                context.logger.log(LogSeverity.ERROR, line)
            }
            context.statusTracker.onError()
            throw DependencyException(context.blockId, error)
        }
    }

    private suspend fun SplitNode.awaitAll(): Unit = when (this) {
        is SplitNode.Leaf -> {
            artifact.await()
            Unit
        }

        is SplitNode.Branch -> coroutineScope {
            children.await().map { child -> async { child.awaitAll() } }.awaitAll()
            Unit
        }
    }
}