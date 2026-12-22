package ru.nsu.photoflow.core.artifact_types

import kotlinx.serialization.Serializable
import ru.nsu.photoflow.core.parameters.ParamType

/**
 * An abstract item type, which may include multiple concrete [ArtifactType]s. Use `is` and `as?` to downcast.
 */
@Serializable
sealed interface ArtifactPattern {
    /**
     * Creates a union of two artifact patterns.
     */
    infix fun or(other: ArtifactPattern): ArtifactPattern

    /**
     * Checks if the current type is a supertype of the other type or the same as the other type.
     */
    infix fun sup(other: ArtifactPattern): Boolean

    /**
     * Checks if the current type is a subtype of the other type or the same as the other type.
     */
    infix fun sub(other: ArtifactPattern): Boolean = other sup this

    /**
     * Inverse of [sup].
     */
    infix fun notSup(other: ArtifactPattern) = !(this sup other)

    /**
     * Inverse of [sub].
     */
    infix fun notSub(other: ArtifactPattern) = !(this sub other)
}