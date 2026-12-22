package ru.nsu.photoflow.executor

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.supervisorScope
import org.apache.commons.cli.ParseException
import ru.nsu.photoflow.core.block_types.BlockTypeId
import ru.nsu.photoflow.core.block_types.groovy.BlockScriptHost
import ru.nsu.photoflow.core.parameters.ParamValueSet
import ru.nsu.photoflow.core.runs.events.LogSeverity
import ru.nsu.photoflow.core.runs.events.RunStatus
import ru.nsu.photoflow.core.runs.events.RunStatusUpdate
import ru.nsu.photoflow.core.serialization.ModelSerializer
import ru.nsu.photoflow.core.serialization.PipelineFile
import ru.nsu.photoflow.executor.block_types.ExecBlockType
import ru.nsu.photoflow.executor.block_types.GroovyExecBlockType
import ru.nsu.photoflow.executor.block_types.registry.MapExecBlockTypeRegistry
import ru.nsu.photoflow.executor.events.PrintStreamEventReporter
import ru.nsu.photoflow.executor.events.RunEventExecLogger
import ru.nsu.photoflow.executor.model.ExecPipeline
import ru.nsu.photoflow.scheduler.ipc.ExecutorServer
import kotlin.io.path.readText
import kotlin.system.exitProcess

suspend fun main(args: Array<String>) {
    try {
        val args = CommandLineArgs(args)
        if (args.isHelp) {
            CommandLineArgs.printHelp()
            exitProcess(0)
        }
        if (args.isIpc) {
            val exitCode = runIpc(args)
            exitProcess(exitCode)
        } else {
            val exitCode = runSingle(args)
            exitProcess(exitCode)
        }
    } catch (parseError: ParseException) {
        System.err.println(parseError.message)
        CommandLineArgs.printHelp()
        exitProcess(1)
    } catch (cliError: CliException) {
        System.err.println(cliError.message)
        CommandLineArgs.printHelp()
        exitProcess(1)
    } catch (error: Throwable) {
        System.err.println("Fatal error:\n${error.message}")
        exitProcess(1)
    }
}

private suspend fun runIpc(args: CommandLineArgs): Int {
    val inStream = System.`in`
    val outStream = System.out
    System.setOut(System.err)

    val processDispatcher = Dispatchers.IO.limitedParallelism(args.nJobs)

    try {
        supervisorScope {
            try {
                val runManager = RunManager(this@supervisorScope, processDispatcher)
                ExecutorServer(inStream, outStream, runManager).use {
                    it.run()
                }
            }
            finally {
                coroutineContext.cancelChildren()
            }
        }
    } catch (_: CancellationException) {
        return 0
    } catch (error: Exception) {
        System.err.println("Error:\n${error.message}")
        return 1
    }
    return 0
}

private suspend fun runSingle(args: CommandLineArgs): Int {
    val runId = 0u
    val eventReporter = PrintStreamEventReporter(System.out)
    val pipelineLogger = RunEventExecLogger(eventReporter, runId)
    val execPipeline: ExecPipeline = try {
        val blocks = args.blocks.entries.associate { (id, path) ->
            val sourceCode = path.readText(Charsets.UTF_8)
            val script = BlockScriptHost.compile(sourceCode)
            BlockTypeId.User(id) as BlockTypeId to GroovyExecBlockType(script) as ExecBlockType
        }
        val params = args.params
            ?.readText(Charsets.UTF_8)
            ?.let { ModelSerializer.FILE.decodeFromString<ParamValueSet>(it) }
            ?: ParamValueSet()
        val pipeline = args.pipeline!!
            .readText(Charsets.UTF_8)
            .let { ModelSerializer.FILE.decodeFromString<PipelineFile>(it) }
        val userTypeRegistry = MapExecBlockTypeRegistry(blocks)
        val processDispatcher = Dispatchers.IO.limitedParallelism(args.nJobs)
        val builder = ExecPipelineBuilder(eventReporter, processDispatcher)
        builder.build(pipeline.pipeline, params, userTypeRegistry, runId)
    } catch (error: Exception) {
        pipelineLogger.log(LogSeverity.ERROR, "Could not start pipeline: ${error.message}")
        eventReporter.report(RunStatusUpdate(runId, RunStatus.INVALID))
        return 1
    }
    try {
        execPipeline.run()
    } catch (_: CancellationException) {
        return 0
    } catch (_: Exception) {
        // Error should already be logged by the pipeline
        return 1
    }
    return 0
}
