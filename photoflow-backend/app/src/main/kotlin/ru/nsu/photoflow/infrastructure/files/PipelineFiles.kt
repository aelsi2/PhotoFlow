package ru.nsu.photoflow.infrastructure.files

import org.slf4j.LoggerFactory
import ru.nsu.photoflow.core.pipeline.Pipeline
import ru.nsu.photoflow.core.pipeline.PipelineKey
import ru.nsu.photoflow.core.serialization.PipelineFile
import java.io.IOException
import java.nio.channels.Channels
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardOpenOption.WRITE

class PipelineFiles(
    private val directory: Path,
) {
    private val logger = LoggerFactory.getLogger(PipelineFiles::class.java)

    private fun path(key: PipelineKey) = directory.resolve("${key.id}-${key.version}.json")

    fun load(key: PipelineKey): Pipeline {
        val file =
            try {
                Files.newInputStream(path(key)).use { PipelineFile.load(it) }
            } catch (e: IllegalArgumentException) {
                throw IOException("Invalid pipeline file for $key", e)
            }
        if (file.fileVersion != 1u) throw IOException("Unsupported pipeline file version ${file.fileVersion}")
        return Pipeline(key, file.pipeline)
    }

    fun save(pipeline: Pipeline) {
        Files.createDirectories(directory)
        val temp = Files.createTempFile(directory, "pipeline-", ".tmp")
        val target = path(pipeline.key)
        try {
            FileChannel.open(temp, WRITE).use { channel ->
                PipelineFile(pipeline.data).save(Channels.newOutputStream(channel))
                channel.force(true)
            }
            Files.move(temp, target, ATOMIC_MOVE)
        } finally {
            remove(temp)
        }
    }

    fun remove(key: PipelineKey) = remove(path(key))

    private fun remove(file: Path) {
        try {
            Files.deleteIfExists(file)
        } catch (e: IOException) {
            logger.warn("Could not remove unused pipeline file {}", file, e)
        }
    }
}
