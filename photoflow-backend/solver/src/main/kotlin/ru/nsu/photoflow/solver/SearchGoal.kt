package ru.nsu.photoflow.solver

import ru.nsu.photoflow.core.artifact_types.ArtifactPattern
import ru.nsu.photoflow.core.signature.TypeTag

data class SearchGoal(
    val outputType: ArtifactPattern,
    val outputTags: Set<TypeTag>,
) {
    fun isReached(state: State): Boolean = state.matchesGoal(outputType, outputTags)
}
