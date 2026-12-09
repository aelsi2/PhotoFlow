package ru.nsu.photoflow.core.artifact_types

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Artifact pattern that accepts any single files.
 */
@Serializable
@SerialName("anyFile")
object AnyFile : ArtifactPattern {
    override fun isSuper(type: ArtifactPattern): Boolean = when (type) {
        is AnyFile -> true
        is FileType -> true
        is UnionType -> type.types.all { isSuper(it) }
        else -> false
    }

    override fun or(other: ArtifactPattern): ArtifactPattern = when (other) {
        AnyType -> AnyType
        else -> AnyFile
    }
}

