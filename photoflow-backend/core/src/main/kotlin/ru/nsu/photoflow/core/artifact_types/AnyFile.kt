package ru.nsu.photoflow.core.artifact_types

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Artifact pattern that accepts any single files.
 */
@Serializable
@SerialName("anyFile")
object AnyFile : ArtifactPattern {
    override fun sup(other: ArtifactPattern): Boolean = when (other) {
        is AnyFile -> true
        is FileType -> true
        is UnionType -> other.types.all { this sup it }
        else -> false
    }

    override fun or(other: ArtifactPattern): ArtifactPattern = when (other) {
        AnyType -> AnyType
        else -> AnyFile
    }
}

