package ru.nsu.photoflow.core.artifact_types

import kotlinx.serialization.Serializable

/**
 * An abstract item type, which may include multiple concrete [ArtifactType]s. Use `is` and `as?` to downcast.
 */
@Serializable
sealed interface ArtifactPattern {
    /**
     * Checks if the current [ArtifactPattern] is a supertype of the specified [ArtifactPattern].
     */
    fun isSuper(type: ArtifactPattern): Boolean

    /**
     * Creates a union of two artifact patterns.
     */
    infix fun or(other: ArtifactPattern): ArtifactPattern
}