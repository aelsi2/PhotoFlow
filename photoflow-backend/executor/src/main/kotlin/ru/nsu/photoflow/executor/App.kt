package ru.nsu.photoflow.executor

import kotlinx.coroutines.Dispatchers
import org.apache.commons.cli.ParseException
import ru.nsu.photoflow.core.block_types.BlockTypeId
import ru.nsu.photoflow.core.block_types.groovy.BlockScriptHost
import ru.nsu.photoflow.core.parameters.ParamValueSet
import ru.nsu.photoflow.core.serialization.ModelSerializer
import ru.nsu.photoflow.core.serialization.PipelineFile
import ru.nsu.photoflow.executor.block_types.ExecBlockType
import ru.nsu.photoflow.executor.block_types.GroovyExecBlockType
import ru.nsu.photoflow.executor.block_types.registry.MapExecBlockTypeRegistry
import ru.nsu.photoflow.executor.events.PrintStreamEventReporter
import java.io.IOException
import kotlin.io.path.readText
import kotlin.let
import kotlin.system.exitProcess

suspend fun main(args: Array<String>) {
    try {
        val args = CommandLineArgs(args)
        if (args.isHelp) {
            CommandLineArgs.printHelp()
            exitProcess(0)
        }
        if (args.isIpc) {
            runIpc(args)
        } else {
            runSingle(args)
        }
    } catch (parseError: ParseException) {
        System.err.println(parseError.message)
        CommandLineArgs.printHelp()
        exitProcess(1)
    } catch (cliError: CliException) {
        System.err.println(cliError.message)
        CommandLineArgs.printHelp()
        exitProcess(1)
    } catch (ioError: IOException) {
        System.err.println("Error while reading file:\n${ioError.message}")
        exitProcess(1)
    } catch (error: Throwable) {
        System.err.println("Error:\n${error.message}")
        exitProcess(1)
    }
}

private fun runIpc(args: CommandLineArgs) {
    TODO()
}

private suspend fun runSingle(args: CommandLineArgs) {
    val params = args.params
        ?.readText(Charsets.UTF_8)
        ?.let { ModelSerializer.FILE.decodeFromString<ParamValueSet>(it) }
        ?: ParamValueSet()
    val pipeline = args.pipeline!!
        .readText(Charsets.UTF_8)
        .let { ModelSerializer.FILE.decodeFromString<PipelineFile>(it) }
    val blocks = args.blocks.entries.associate { (id, path) ->
        val sourceCode = path.readText(Charsets.UTF_8)
        val script = BlockScriptHost.compile(sourceCode)
        BlockTypeId.User(id) as BlockTypeId to GroovyExecBlockType(script) as ExecBlockType
    }
    val userTypeRegistry = MapExecBlockTypeRegistry(blocks)
    val eventReporter = PrintStreamEventReporter(System.out)
    val processDispatcher = Dispatchers.IO.limitedParallelism(args.nJobs)
    val builder = ExecPipelineBuilder(eventReporter, processDispatcher)
    val execPipeline = builder.build(pipeline.pipeline, params, userTypeRegistry, 0u)
    execPipeline.run()
}
