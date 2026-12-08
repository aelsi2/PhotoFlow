package ru.nsu.photoflow.core.artifact_types

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Pattern that allows any type.
 */
@Serializable
@SerialName("any")
data object AnyType : ArtifactPattern {
    override fun isSuper(type: ArtifactPattern): Boolean = true
    override fun or(other: ArtifactPattern): ArtifactPattern = AnyType
}