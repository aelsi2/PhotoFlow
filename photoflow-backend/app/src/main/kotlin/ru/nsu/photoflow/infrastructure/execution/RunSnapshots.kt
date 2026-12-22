package ru.nsu.photoflow.infrastructure.execution

import org.slf4j.LoggerFactory
import ru.nsu.photoflow.application.model.RunTask
import ru.nsu.photoflow.core.serialization.PipelineFile
import ru.nsu.photoflow.scheduler.commands.ScheduleCommand
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.util.concurrent.ConcurrentHashMap
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.deleteRecursively

class RunSnapshots(
    private val root: Path,
) {
    private val logger = LoggerFactory.getLogger(javaClass)
    private val directories = ConcurrentHashMap<UInt, Path>()

    init {
        if (Files.isDirectory(root, NOFOLLOW_LINKS)) {
            Files.newDirectoryStream(root, "run-*").use { entries ->
                entries
                    .filter {
                        Files.isDirectory(it, NOFOLLOW_LINKS) &&
                            Files.isRegularFile(it.resolve(".snapshot"), NOFOLLOW_LINKS)
                    }.forEach(::delete)
            }
        }
    }

    fun prepare(task: RunTask): ScheduleCommand {
        val id = task.run.summary.id
        Files.createDirectories(root)
        check(!Files.isSymbolicLink(root)) { "Invalid snapshot directory" }
        val directory = Files.createTempDirectory(root, "run-$id-")
        directories[id] = directory
        Files.createFile(directory.resolve(".snapshot"))
        val file = directory.resolve("pipeline.json")
        val data = task.run.pipeline.data
        PipelineFile(data.copy(directory = data.directory ?: directory.toString())).save(file.toString())
        val paths =
            task.scripts.mapValues { (key, source) ->
                Files.writeString(directory.resolve("$key.groovy"), source).toString()
            }
        return ScheduleCommand(id, task.run.parameters, file.toString(), paths)
    }

    fun activeIds() = directories.keys.toList()

    fun remove(id: UInt) {
        directories.remove(id)?.let(::delete)
    }

    @OptIn(ExperimentalPathApi::class)
    private fun delete(directory: Path) {
        try {
            directory.deleteRecursively()
        } catch (e: IOException) {
            logger.warn("Could not remove run snapshot {}", directory, e)
        }
    }
}
