package ru.nsu.photoflow.executor.block_types.groovy

import ru.nsu.photoflow.core.artifact_types.ArtifactPattern
import ru.nsu.photoflow.core.artifact_types.FileType
import ru.nsu.photoflow.executor.cache.CacheManager
import java.nio.file.Path

data class RunOutputArtifact(
    private val key: String,
    val declType: ArtifactPattern,
    private val cacheTransactionBuilder: CacheManager.TransactionBuilder
) {
    val path: Path
        get() {
            check(declType is FileType) {
                "Cannot access path of output $key because declType is not a file type; use getPath(...) with a concrete file type"
            }
            return getPath(declType)
        }

    fun getPath(fileType: FileType): Path {
        check(declType sup fileType) {
            "Requested file type $fileType is not compatible with declared output type $declType"
        }
        return cacheTransactionBuilder.putFile(key, fileType)
    }
}