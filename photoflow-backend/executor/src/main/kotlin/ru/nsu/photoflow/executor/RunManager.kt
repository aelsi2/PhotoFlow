package ru.nsu.photoflow.executor

import kotlinx.coroutines.*
import ru.nsu.photoflow.core.block_types.BlockTypeId
import ru.nsu.photoflow.core.block_types.groovy.BlockScriptHost
import ru.nsu.photoflow.core.runs.RunEventReporter
import ru.nsu.photoflow.core.runs.events.LogSeverity
import ru.nsu.photoflow.core.runs.events.RunStatus
import ru.nsu.photoflow.core.runs.events.RunStatusUpdate
import ru.nsu.photoflow.core.serialization.ModelSerializer
import ru.nsu.photoflow.core.serialization.PipelineFile
import ru.nsu.photoflow.executor.block_types.ExecBlockType
import ru.nsu.photoflow.executor.block_types.GroovyExecBlockType
import ru.nsu.photoflow.executor.block_types.registry.MapExecBlockTypeRegistry
import ru.nsu.photoflow.executor.events.ExecutorServerEventReporter
import ru.nsu.photoflow.executor.events.RunEventExecLogger
import ru.nsu.photoflow.executor.model.ExecPipeline
import ru.nsu.photoflow.scheduler.ipc.ExecutorCommandHandler
import ru.nsu.photoflow.scheduler.ipc.ExecutorServer
import ru.nsu.photoflow.scheduler.commands.CancelCommand
import ru.nsu.photoflow.scheduler.commands.ExecutorCommand
import ru.nsu.photoflow.scheduler.commands.ScheduleCommand
import ru.nsu.photoflow.scheduler.events.ExecutorErrorKind
import kotlin.io.path.Path
import kotlin.io.path.readText

class RunManager(
    private val coroutineScope: CoroutineScope,
    private val processDispatcher: CoroutineDispatcher,
) : ExecutorCommandHandler {
    private val runningJobs = HashMap<UInt, Job>()

    override fun onCommand(
        server: ExecutorServer,
        command: ExecutorCommand
    ) {
        try {
            when (command) {
                is ScheduleCommand -> {
                    val runId = command.runId
                    val success = tryScheduleRun(server, command)
                    if (!success) {
                        server.sendError(
                            ExecutorErrorKind.DUPLICATE_RUNS,
                            "Attempted to start another pipeline run with id $runId"
                        )
                    }
                }

                is CancelCommand -> {
                    synchronized(runningJobs) {
                        runningJobs[command.runId]?.cancel()
                    }
                }
            }
        } catch (error: Exception) {
            server.sendError(ExecutorErrorKind.INTERNAL_ERROR, error.message ?: error.toString())
            throw error
        }
    }

    private fun tryScheduleRun(server: ExecutorServer, command: ScheduleCommand): Boolean {
        val runId = command.runId
        synchronized(runningJobs) {
            if (runId !in runningJobs) {
                val eventReporter = ExecutorServerEventReporter(server)
                val job = coroutineScope.scheduleRun(eventReporter, command, processDispatcher)
                runningJobs[runId] = job
                job.invokeOnCompletion {
                    synchronized(runningJobs) {
                        runningJobs.remove(command.runId)
                    }
                }
                return true
            }
        }
        return false
    }

    private fun CoroutineScope.scheduleRun(
        eventReporter: RunEventReporter,
        command: ScheduleCommand,
        processDispatcher: CoroutineDispatcher
    ) = launch {
        val runId = command.runId
        val pipelineLogger = RunEventExecLogger(eventReporter, runId)
        val execPipeline: ExecPipeline = try {
            val pipeline = withContext(Dispatchers.IO) {
                Path(command.pipeline)
                    .readText(Charsets.UTF_8)
                    .let { ModelSerializer.FILE.decodeFromString<PipelineFile>(it) }
            }
            val blocks = withContext(Dispatchers.IO) {
                command.blocks.entries.associate { (id, path) ->
                    val sourceCode = Path(path).readText(Charsets.UTF_8)
                    val script = BlockScriptHost.compile(sourceCode)
                    BlockTypeId.User(id) as BlockTypeId to GroovyExecBlockType(script) as ExecBlockType
                }
            }
            val userTypeRegistry = MapExecBlockTypeRegistry(blocks)
            val builder = ExecPipelineBuilder(eventReporter, processDispatcher)
            val params = command.params
            builder.build(pipeline.pipeline, params, userTypeRegistry, runId)
        } catch (_: CancellationException) {
            eventReporter.report(RunStatusUpdate(runId, RunStatus.CANCELLED))
            return@launch
        } catch (error: Exception) {
            pipelineLogger.log(LogSeverity.ERROR, "Could not start pipeline: ${error.message}")
            eventReporter.report(RunStatusUpdate(runId, RunStatus.INVALID))
            return@launch
        }
        try {
            execPipeline.run()
        } catch (_: CancellationException) {
            // Cancellation already reported pipeline
        } catch (_: Exception) {
            // Error already logged by pipeline
        }
    }
}
