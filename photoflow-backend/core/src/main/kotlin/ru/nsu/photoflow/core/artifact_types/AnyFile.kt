package ru.nsu.photoflow.core.artifact_types

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Artifact pattern that accepts any single files.
 */
@Serializable
@SerialName("anyFile")
object AnyFile : ArtifactPattern {
    override fun isSuper(type: ArtifactPattern): Boolean {
        return type is FileType || type is AnyFile || type is UnionType && type.types.all { isSuper(it) }
    }

    override fun or(other: ArtifactPattern): ArtifactPattern = when (other) {
        AnyType -> AnyType
        else -> AnyFile
    }
}

