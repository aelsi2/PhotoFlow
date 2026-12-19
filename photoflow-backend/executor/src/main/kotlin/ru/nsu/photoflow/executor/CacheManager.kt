package ru.nsu.photoflow.executor

import ru.nsu.photoflow.core.artifact_types.FileType
import ru.nsu.photoflow.core.artifact_types.ListType
import ru.nsu.photoflow.executor.model.Artifact
import ru.nsu.photoflow.executor.model.CacheKey

/**
 * A service responsible for saving files produced by [ru.nsu.photoflow.executor.model.ExecutionNode]s
 * between pipeline runs.
 */
interface CacheManager {
    /**
     * Creates or updates an existing file identified by the specified [cacheKey].
     * The type of the returned [ru.nsu.photoflow.executor.model.Artifact.File] is specified by [type].
     */
    fun updateFile(cacheKey: CacheKey, type: FileType): Artifact.File

    /**
     * Creates or updates an existing list identified by the specified [cacheKey].
     * The type of the returned [ru.nsu.photoflow.executor.model.Artifact.List] is specified by [type].
     */
    fun updateList(cacheKey: CacheKey, type: ListType): Artifact.List

    /**
     * Checks if the cache manager has an item associated with the specified [cacheKey].
     */
    fun isCached(cacheKey: CacheKey)

    /**
     * Gets a cached item with the specified [cacheKey]. Returns `null` if the key is not associated with an item.
     */
    fun getCached(cacheKey: CacheKey): Artifact?
}