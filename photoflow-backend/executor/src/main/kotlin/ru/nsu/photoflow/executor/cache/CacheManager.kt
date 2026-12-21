package ru.nsu.photoflow.executor.cache

import ru.nsu.photoflow.core.artifact_types.FileType
import ru.nsu.photoflow.executor.model.Artifact
import java.nio.file.Path

/**
 * A service for saving files produced by [ru.nsu.photoflow.executor.block_types.ExecAction].
 */
interface CacheManager {
    suspend fun getOrPutAll(
        outputs: Map<String, CacheKey>,
        onCacheHit: suspend () -> Unit = {},
        compute: suspend OutputBuilder.() -> Unit,
    ): Map<String, Artifact.File>

    suspend fun getOrPutAll(
        vararg outputs: Pair<String, CacheKey>,
        onCacheHit: suspend () -> Unit = {},
        compute: suspend OutputBuilder.() -> Unit,
    ): Map<String, Artifact.File> = getOrPutAll(outputs.associate { (key, value) -> key to value }, onCacheHit, compute)

    interface OutputBuilder {
        fun putNew(key: String, type: FileType): Path
        fun putExisting(key: String, type: FileType, source: Path)
    }
}