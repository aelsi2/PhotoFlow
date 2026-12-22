package ru.nsu.photoflow.executor.block_types.groovy

import ru.nsu.photoflow.core.artifact_types.ArtifactPattern
import ru.nsu.photoflow.core.artifact_types.ArtifactType
import ru.nsu.photoflow.core.artifact_types.ListType
import ru.nsu.photoflow.executor.model.Artifact
import java.nio.file.Path

data class RunInputArtifact(
    val declType: ArtifactPattern,
    private val artifact: Artifact,
) {
    val type: ArtifactType
        get() = artifact.type
    val children: List<RunInputArtifact>
        get() = when (artifact) {
            is Artifact.File -> listOf()
            is Artifact.List -> artifact.children.map {
                RunInputArtifact((declType as? ListType)?.element ?: it.type, it)
            }
        }
    val path: Path
        get() {
            check(artifact is Artifact.File) { "Cannot access path on lists" }
            return artifact.file
        }
}