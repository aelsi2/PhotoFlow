package ru.nsu.photoflow.execution.model

import ru.nsu.photoflow.core.artifact_types.ArtifactType
import ru.nsu.photoflow.core.artifact_types.FileType
import ru.nsu.photoflow.core.artifact_types.ListType
import java.nio.file.Path

/**
 * An item passed as data between blocks during execution. Can either be a [File] or a [List].
 */
sealed interface Artifact {
    /**
     * The type of the item.
     */
    val type: ArtifactType

    /**
     * An item that represents a single file.
     */
    data class File(
        val file: Path, override val type: FileType
    ) : Artifact

    /**
     * An item that represents a list of files or other lists.
     */
    data class List(
        val children: kotlin.collections.List<Artifact>, override val type: ListType
    ) : Artifact
}
