package ru.nsu.photoflow.executor

import org.apache.commons.cli.DefaultParser
import org.apache.commons.cli.Option
import org.apache.commons.cli.Options
import org.apache.commons.cli.help.HelpFormatter
import org.apache.commons.cli.help.TextHelpAppendable
import java.nio.file.Path
import kotlin.io.path.Path

class CommandLineArgs(args: Array<String>) {
    private val commandLine = parser.parse(options, args)

    init {
        validate()
    }

    val isHelp: Boolean
        get() = commandLine.hasOption("help")

    val isIpc: Boolean
        get() = commandLine.hasOption("ipc")

    val isRun: Boolean
        get() = !isHelp && !isIpc

    val pipeline: Path?
        get() {
            if (!isRun) return null
            return Path(commandLine.args[0])
        }

    val blocks: Map<UInt, Path>
        get() {
            if (!isRun) return mapOf()
            val values = commandLine.getOptionValues("block")?.toList()?.chunked(2) ?: listOf()
            return values.associate { (id, path) -> id.toUInt() to Path(path) }
        }

    val params: Path?
        get() = commandLine.getOptionValue("params")?.let(::Path)

    val nJobs: Int
        get() = commandLine.getOptionValue("jobs")?.toInt() ?: JOBS_DEFAULT

    private fun validate() {
        if (isIpc) {
            if (commandLine.args.isNotEmpty()) {
                throw CliException("Cannot use positional arguments or options with --ipc")
            }
            if (commandLine.hasOption("params")) {
                throw CliException("Cannot use --params with --ipc")
            }
        }
        if (isRun) {
            if (commandLine.args.isEmpty()) {
                throw CliException("Pipeline file path has to be specified in the first positional argument.")
            }
            val values = commandLine.getOptionValues("block")?.toList()?.chunked(2) ?: listOf()
            if (values.last().size != 2) {
                throw CliException("Missing file path or id for block.")
            }
            for ((id, _) in values) {
                if (id.toUIntOrNull() == null) {
                    throw CliException("Invalid block type id: $id")
                }
            }
        }
        if (commandLine.hasOption("jobs")) {
            val nJobs = commandLine.getOptionValue("jobs")
            if ((nJobs.toIntOrNull() ?: -1) < 1) {
                throw CliException("Number of jobs must be a nonnegative integer")
            }
        }
    }

    companion object {
        private const val SYNTAX = "executor [options] [pipeline]"
        private const val JOBS_DEFAULT: Int = 8
        private val options = Options().apply {
            addOption("p", "params", true, "pipeline parameter file for run mode")
            addOption(
                Option.builder("b")
                    .longOpt("block")
                    .numberOfArgs(2)
                    .argName("id> <file")
                    .desc("block type id and file for run mode")
                    .get()
            )
            addOption("i", "ipc", false, "run in IPC mode")
            addOption("j", "jobs", true, "max number of concurrent jobs ($JOBS_DEFAULT by default)")
            addOption("h", "help", false, "show this help message")
        }
        private val parser = DefaultParser()
        private val helpFormatter: HelpFormatter = HelpFormatter.builder()
            .setHelpAppendable(TextHelpAppendable(System.err)).get()

        fun printHelp() {
            helpFormatter.printHelp(SYNTAX, null, options, null, false)
        }
    }
}

class CliException(message: String) : RuntimeException(message)