package ru.nsu.photoflow.core.signature

import kotlinx.serialization.Serializable
import ru.nsu.photoflow.core.artifact_types.ArtifactPattern

/**
 * Object that describes the types of artifacts accepted by an input port. Used for pipeline validation only.
 */
@Serializable
data class InputConstraint(
    val pattern: ArtifactPattern,
    val requiredTags: Set<TypeTag> = setOf(),
    val prohibitedTags: Set<TypeTag> = setOf(),
    val scope: ValueScope? = ValueScope.ANY,
) {
    /**
     * Checks if the constraint allows the specified [OutputType].
     */
    fun accepts(outputType: OutputType): Boolean {
        return pattern.isSuper(outputType.pattern) &&
                outputType.tags.containsAll(requiredTags) &&
                outputType.tags.none { prohibitedTags.contains(it) } &&
                outputType.scope.contains(scope)
    }
}
