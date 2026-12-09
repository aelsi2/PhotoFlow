package ru.nsu.photoflow.core.artifact_types

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A file format with a set of known file extensions.
 */
@Serializable
sealed interface FileType : ArtifactType {
    val suffixes: Set<String>

    fun match(name: String): Boolean = suffixes.any {
        name.uppercase().endsWith(".${it.uppercase()}")
    }

    override fun isSuper(type: ArtifactPattern): Boolean = when (type) {
        is FileType -> suffixes.containsAll(type.suffixes)
        else -> false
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
}