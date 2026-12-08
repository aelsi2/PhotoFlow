package ru.nsu.photoflow.core.artifact_types

import kotlinx.serialization.Serializable

/**
 * A concrete type an artifact may have. Use `is` and `as?` to downcast.
 */
@Serializable
sealed interface ArtifactType : ArtifactPattern {
    override fun or(other: ArtifactPattern): ArtifactPattern = when (other) {
        AnyFile -> AnyFile
        AnyType -> AnyType
        is ArtifactType -> UnionType(this, other)
        is UnionType -> UnionType(other.types + this)
    }
}