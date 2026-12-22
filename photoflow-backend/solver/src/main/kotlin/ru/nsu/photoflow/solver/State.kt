package ru.nsu.photoflow.solver

import ru.nsu.photoflow.core.artifact_types.ArtifactPattern
import ru.nsu.photoflow.core.signature.OutputType
import ru.nsu.photoflow.core.signature.TypeTag
import ru.nsu.photoflow.core.signature.ValueScope

data class State(
    val pattern: ArtifactPattern,
    val tags: Set<TypeTag>,
    val depth: Int,
) {
    fun toOutputType(): OutputType = OutputType(pattern = pattern, tags = tags, scope = placeholderScope(depth))

    fun matchesGoal(
        outputType: ArtifactPattern,
        outputTags: Set<TypeTag>,
    ): Boolean =
        outputType == pattern &&
            tags.containsAll(outputTags) &&
            depth == 0

    private fun placeholderScope(depth: Int): ValueScope = ValueScope((1..depth).map(Int::toUInt))
}
