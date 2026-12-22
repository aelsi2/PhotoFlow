package ru.nsu.photoflow.core.artifact_types

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A type describing a list of items, which themselves are composed of multiple items.
 *
 * @property element The element type, which every child item must match.
 */
@Serializable
@SerialName("list")
data class ListType(val element: ArtifactPattern) : ArtifactType {
    override fun sup(other: ArtifactPattern): Boolean = when (other) {
        is ListType -> element sup other.element
        else -> false
    }
}