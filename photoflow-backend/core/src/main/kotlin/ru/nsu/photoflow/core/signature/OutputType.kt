package ru.nsu.photoflow.core.signature

import kotlinx.serialization.Serializable
import ru.nsu.photoflow.core.artifact_types.ArtifactPattern

/**
 * Object that describes the types of artifacts produced by an output port. Used for pipeline validation only.
 */
@Serializable
data class OutputType(
    val pattern: ArtifactPattern,
    val tags: Set<TypeTag> = setOf(),
    val scope: ValueScope = ValueScope.GLOBAL,
)