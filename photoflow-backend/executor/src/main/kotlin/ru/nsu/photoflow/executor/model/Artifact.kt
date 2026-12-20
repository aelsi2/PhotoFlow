package ru.nsu.photoflow.executor.model

import ru.nsu.photoflow.core.artifact_types.ArtifactType
import ru.nsu.photoflow.core.artifact_types.FileType
import ru.nsu.photoflow.core.artifact_types.ListType
import ru.nsu.photoflow.executor.cache.CacheKey
import java.nio.file.Path

/**
 * An artifact passed as data between blocks during execution. Can either be a [File] or a [List].
 */
sealed interface Artifact {
    /**
     * The type of the artifact.
     */
    val type: ArtifactType

    val cacheKey: CacheKey

    /**
     * An artifact that represents a single file.
     */
    data class File(
        val file: Path,
        override val type: FileType,
        override val cacheKey: CacheKey = CacheKey.fromFile(file)
    ) : Artifact

    /**
     * An artifact that represents a list of files or lists.
     */
    data class List(
        val children: kotlin.collections.List<Artifact>,
        override val type: ListType,
        override val cacheKey: CacheKey = CacheKey.fromSequence(children)
    ) : Artifact
}
