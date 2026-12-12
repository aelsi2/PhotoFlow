package ru.nsu.photoflow.core.serialization

import kotlinx.serialization.Serializable
import ru.nsu.photoflow.core.pipeline.PipelineData
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream

/**
 * Pipeline file data for storing on disk.
 */
@Serializable
data class PipelineFile(
    val fileVersion: UInt,
    val pipeline: PipelineData
) {
    constructor(pipeline: PipelineData) : this(1u, pipeline)

    /**
     * Writes the data to the stream.
     */
    fun save(stream: OutputStream) {
        val jsonString = ModelSerializer.FILE.encodeToString(this)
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
            return ModelSerializer.FILE.decodeFromString<PipelineFile>(jsonString)
        }

        /**
         * Reads the data from a file at the specified path.
         */
        fun load(filePath: String): PipelineFile {
            return FileInputStream(filePath).use { stream -> load(stream) }
        }
    }
}
