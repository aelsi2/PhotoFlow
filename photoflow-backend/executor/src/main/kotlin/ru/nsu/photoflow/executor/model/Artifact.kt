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

    /**
     * Cache key of the artifact.
     */
    val cacheKey: CacheKey

    /**
     * Path to the artifact saved on disk.
     * For a list it's the metadata file in the cache directory.
     */
    val file: Path?

    /**
     * Enumerates the artifact tree, returning leaf nodes first,
     * then their parents, then the parents of the parents, etc.
     */
    fun enumerateLeafToRoot(): Sequence<Artifact>

    /**
     * Returns a copy of the artifact with its file path replaced.
     */
    fun withFile(file: Path): Artifact

    /**
     * An artifact that represents a single file.
     */
    data class File(
        override val file: Path,
        override val type: FileType,
        override val cacheKey: CacheKey = CacheKey.fromFile(file)
    ) : Artifact {
        override fun enumerateLeafToRoot() = sequenceOf(this)
        override fun withFile(file: Path): Artifact = copy(file = file)
    }

    /**
     * An artifact that represents a list of files or lists.
     */
    data class List(
        val children: kotlin.collections.List<Artifact>,
        override val type: ListType,
        override val cacheKey: CacheKey = CacheKey.fromSequence(children),
        override val file: Path? = null,
    ) : Artifact {
        override fun enumerateLeafToRoot() = sequence {
            for (child in children) {
                yieldAll(child.enumerateLeafToRoot())
            }
            yield(this@List)
        }

        override fun withFile(file: Path): Artifact = copy(file = file)
    }
}
