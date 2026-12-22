package ru.nsu.photoflow.executor.model

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import ru.nsu.photoflow.core.runs.events.RunStatus
import ru.nsu.photoflow.core.runs.events.RunStatusUpdate
import ru.nsu.photoflow.executor.PipelineContext

/**
 * A runnable representation of a [ru.nsu.photoflow.core.pipeline.Pipeline].
 */
class ExecPipeline(
    private val rootBlocks: List<ExecBlock>,
    private val pipelineContext: PipelineContext
) {
    /**
     * Runs the pipeline.
     */
    suspend fun run() {
        pipelineContext.run {
            eventReporter.report(RunStatusUpdate(runId, RunStatus.RUNNING))
        }
        try {
            rootBlocks.map { root -> pipelineContext.coroutineScope.async { root.runToCompletion() } }.awaitAll()
            pipelineContext.run {
                eventReporter.report(RunStatusUpdate(runId, RunStatus.FINISHED))
            }
        } catch (cancel: CancellationException) {
            pipelineContext.run {
                eventReporter.report(RunStatusUpdate(runId, RunStatus.CANCELLED))
            }
            throw cancel
        } catch (_: Exception) {
            pipelineContext.run {
                eventReporter.report(RunStatusUpdate(runId, RunStatus.ERROR))
            }
        } finally {
            pipelineContext.coroutineScope.cancel()
        }
    }

    /**
     * Cancels the execution of the pipeline.
     */
    fun cancel() {
        pipelineContext.coroutineScope.cancel()
    }


}