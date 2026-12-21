package ru.nsu.photoflow.executor.block_types.groovy

import groovy.lang.Closure
import groovy.lang.Script
import ru.nsu.photoflow.core.parameters.ParamValue.Companion.toRaw
import ru.nsu.photoflow.core.pipeline.BlockState
import ru.nsu.photoflow.core.runs.events.LogSeverity
import ru.nsu.photoflow.executor.BlockContext
import ru.nsu.photoflow.executor.cache.CacheManager
import ru.nsu.photoflow.executor.model.Artifact
import java.io.File
import java.io.InputStream
import java.io.Writer
import java.nio.file.Path
import kotlin.concurrent.thread

class BlockRunBuilder(
    private val context: BlockContext,
    private val blockState: BlockState,
    private val inputs: Map<String, Artifact>,
    private val cacheOutputBuilder: CacheManager.OutputBuilder
) {
    private val inputArtifacts = blockState.signature!!.inputs.byKey.mapNotNull { (key, input) ->
        inputs[key]?.let { artifact -> key to RunInputArtifact(input.constraint.pattern, artifact) }
    }.toMap()
    private val outputArtifacts = blockState.signature!!.outputs.byKey.mapValues { (key, output) ->
        RunOutputArtifact(key, output.type.pattern, cacheOutputBuilder)
    }
    private val blockParameters = blockState.block.params.mapValues { (_, value) -> value.toRaw() }

    inner class Dsl {
        val inputs: Map<String, RunInputArtifact>
            get() = inputArtifacts
        val outputs: Map<String, RunOutputArtifact>
            get() = outputArtifacts
        val params: Map<String, Any>
            get() = blockParameters

        @JvmOverloads
        fun sh(
            options: Map<String, Any?> = emptyMap(),
            vararg args: Any,
        ) {
            val unknownOptions = options.keys - SH_OPTIONS
            require(args.isNotEmpty()) { "sh requires at least one argument" }
            require(unknownOptions.isEmpty()) { "Unknown sh options: $unknownOptions" }

            val command = args.map { it.toString() }
            val processBuilder = ProcessBuilder(command)

            val stdInFile = options["stdIn"]?.toFile()
            val stdOutFile = options["stdOut"]?.toFile()
            val stdErrFile = options["stdErr"]?.toFile()
            val workingDir = options["workingDir"]?.toFile()
            val allowNonZero = options["allowNonZeroExit"] as? Boolean ?: false

            if (stdInFile != null) processBuilder.redirectInput(stdInFile)
            if (stdOutFile != null) processBuilder.redirectOutput(stdOutFile)
            if (stdErrFile != null) processBuilder.redirectError(stdErrFile)
            if (workingDir != null) processBuilder.directory(workingDir)

            var outStreamer: Thread? = null
            var errStreamer: Thread? = null

            val process = processBuilder.start()

            try {
                outStreamer = if (stdOutFile == null) {
                    streamToLogs(process.inputStream, LogSeverity.INFO)
                } else null
                errStreamer = if (stdErrFile == null) {
                    streamToLogs(process.errorStream, LogSeverity.WARN)
                } else null

                val exitCode = process.waitFor()
                outStreamer?.join()
                errStreamer?.join()

                if (exitCode != 0 && !allowNonZero) {
                    val joinedCommand = command.joinToString(" ")
                    throw RuntimeException("Command failed with exit code $exitCode: $joinedCommand")
                }
            } finally {
                if (process.isAlive) {
                    process.destroyForcibly()
                }
                outStreamer?.join(500)
                errStreamer?.join(500)
            }
        }
    }

    private fun streamToLogs(stream: InputStream, severity: LogSeverity) =
        thread(isDaemon = true, name = "sh-log-streamer") {
            stream.bufferedReader(Charsets.UTF_8).useLines { lines ->
                for (line in lines) {
                    context.logger.log(severity, line)
                }
            }
        }

    fun apply(closure: Closure<*>) = apply {
        closure.delegate = Dsl()
        closure.resolveStrategy = Closure.DELEGATE_FIRST
        closure.call()
    }

    companion object {
        private val SH_OPTIONS = setOf("stdIn", "stdOut", "stdErr", "workingDir", "allowNonZeroExit")

        private fun Any.toFile(): File = when (this) {
            is File -> this
            is Path -> this.toFile()
            else -> File(this.toString())
        }
    }
}