package ru.nsu.photoflow.executor.cache

import ru.nsu.photoflow.core.artifact_types.FileType
import ru.nsu.photoflow.core.artifact_types.ListType
import ru.nsu.photoflow.executor.model.Artifact
import java.nio.file.Path

/**
 * A service for saving files produced by [ru.nsu.photoflow.executor.block_types.ExecAction].
 */
interface CacheManager {
    suspend fun withTransaction(
        outputs: Map<String, CacheKey>,
        onCacheHit: suspend () -> Unit = {},
        noSkip: Boolean = false,
        compute: suspend TransactionBuilder.() -> Unit,
    ): Map<String, Artifact>

    suspend fun withTransaction(
        vararg outputs: Pair<String, CacheKey>,
        onCacheHit: suspend () -> Unit = {},
        noSkip: Boolean = false,
        compute: suspend TransactionBuilder.() -> Unit,
    ): Map<String, Artifact> =
        withTransaction(outputs.associate { (key, value) -> key to value }, onCacheHit, noSkip, compute)

    interface TransactionBuilder {
        fun putFile(key: String, type: FileType): Path
        fun putList(key: String, type: ListType, children: List<Artifact>)

        fun putExternal(key: String, artifact: Artifact): Artifact
        fun putExternalFile(key: String, type: FileType, source: Path) = putExternal(key, Artifact.File(source, type))
        fun putExternalList(key: String, type: ListType, artifacts: List<Artifact>) =
            putExternal(key, Artifact.List(artifacts, type))

        fun makeTempDir(): Path

    }
}