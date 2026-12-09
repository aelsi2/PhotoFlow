package ru.nsu.photoflow.core.serialization

import ru.nsu.photoflow.core.pipeline.Pipeline
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream

/**
 * The data stored in a pipeline file on disk.
 */
data class PipelineFile(
    val pipeline: Pipeline
) {
    /**
     * Writes the data to the stream.
     */
    fun save(stream: OutputStream) {
        val jsonString = ModelSerializer.FILE.encodeToString(pipeline)
        stream.write(jsonString.toByteArray(Charsets.UTF_8))
    }

    /**
     * Saves the data to a file at the specified path.
     */
    fun save(filePath: String) {
        FileOutputStream(filePath).use { stream -> save(stream) }
    }

    companion object {
        /**
         * Reads the data from the stream.
         */
        fun load(stream: InputStream): PipelineFile {
            val jsonString = String(stream.readBytes(), Charsets.UTF_8)
            val pipeline = ModelSerializer.FILE.decodeFromString<Pipeline>(jsonString)
            return PipelineFile(pipeline)
        }

        /**
         * Reads the data from a file on disk at the specified path.
         */
        fun load(filePath: String) {
            return FileInputStream(filePath).use { stream -> load(stream) }
        }
    }
}
