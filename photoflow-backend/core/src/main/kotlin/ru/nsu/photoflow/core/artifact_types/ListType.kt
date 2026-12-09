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
    override fun isSuper(type: ArtifactPattern): Boolean = when (type) {
        is ListType -> element.isSuper(type.element)
        else -> false
    }
}