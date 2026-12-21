package ru.nsu.photoflow.core.artifact_types

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.nio.file.Path
import kotlin.io.path.Path
import kotlin.io.path.extension
import kotlin.io.path.nameWithoutExtension

/**
 * A file format with a set of known file extensions.
 */
@Serializable
sealed interface FileType : ArtifactType {
    val suffixes: Set<String>

    fun match(name: String): Boolean {
        val extension = Path(name).extension.uppercase()
        return suffixes.isEmpty() && extension.isEmpty() || suffixes.any { it == extension }
    }

    override fun sup(other: ArtifactPattern): Boolean = when (other) {
        is FileType if other.suffixes.isEmpty() -> suffixes.isEmpty()
        is FileType -> suffixes.containsAll(other.suffixes)
        else -> false
    }

    /**
     * File without extension
     */
    @Serializable
    @SerialName("unknown")
    object Unknown : FileType {
        override val suffixes: Set<String> = setOf()
    }

    /**
     * Built-in file extension.
     */
    @Serializable
    @SerialName("builtin")
    data class Builtin(
        val builtinId: BuiltinType
    ) : FileType {
        override val suffixes: Set<String>
            get() = builtinId.suffixes
    }

    /**
     * User-defined file extension.
     */
    @Serializable
    @SerialName("user")
    data class User(
        override val suffixes: Set<String>
    ) : FileType

    companion object {
        /**
         * Gets the corresponding [FileType] for a file extension.
         */
        fun fromExtension(extension: String): FileType {
            if (extension.isEmpty()) {
                return Unknown
            }
            for (entry in BuiltinType.entries) {
                if (entry.suffixes.contains(extension.uppercase())) {
                    return Builtin(entry)
                }
            }
            return User(setOf(extension))
        }

        /**
         * Gets the canonical file extension for the [FileType].
         */
        fun FileType.toExtension(): String {
            if (suffixes.isEmpty()) {
                return ""
            }
            return suffixes.first()
        }

        /**
         * Gets the path with one of the extensions that correspond to this file type.
         */
        fun FileType.replaceExtension(path: Path): Path {
            val name = path.nameWithoutExtension
            val ext = toExtension()
            return path.resolveSibling(name + if (ext.isNotEmpty()) ".$ext" else "")
        }
    }
}