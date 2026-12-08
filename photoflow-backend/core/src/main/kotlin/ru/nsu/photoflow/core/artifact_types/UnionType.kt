package ru.nsu.photoflow.core.artifact_types

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A union of [ArtifactType]s (e.g. union image = PNG OR JPEG OR RAW).
 */
@Serializable
@SerialName("union")
data class UnionType(val types: Set<ArtifactType>) : ArtifactPattern {
    constructor(vararg types: ArtifactType) : this(types.toSet())

    override fun isSuper(type: ArtifactPattern): Boolean {
        if (types.any { it.isSuper(type) }) {
            return true
        }
        return type is UnionType && type.types.all { otherType -> types.any { it.isSuper(otherType) } }
    }

    override fun or(other: ArtifactPattern): ArtifactPattern = when (other) {
        AnyFile -> AnyFile
        AnyType -> AnyType
        is ArtifactType -> UnionType(types + other)
        is UnionType -> UnionType(types + other.types)
    }
}