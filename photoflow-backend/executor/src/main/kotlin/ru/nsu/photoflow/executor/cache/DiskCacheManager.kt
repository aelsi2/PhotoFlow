package ru.nsu.photoflow.executor.cache

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import ru.nsu.photoflow.core.artifact_types.FileType
import ru.nsu.photoflow.executor.model.Artifact
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import kotlin.io.path.extension
import kotlin.io.path.isDirectory

class DiskCacheManager(cacheRoot: Path?) : CacheManager {
    private val normalizedRoot = (cacheRoot ?: Files.createTempDirectory("photoFlowTmp"))
        .toAbsolutePath().normalize()
    private val inProgress = HashMap<CacheKey, CompletableDeferred<Artifact.File>>()
    private val inProgressMutex = Mutex()

    init {
        Files.createDirectories(normalizedRoot)
    }

    override suspend fun getOrPutAll(
        outputs: Map<String, CacheKey>,
        onCacheHit: suspend () -> Unit,
        compute: suspend CacheManager.OutputBuilder.() -> Unit,
    ): Map<String, Artifact.File> {
        if (outputs.isEmpty()) {
            onCacheHit()
            return emptyMap()
        }

        require(outputs.values.distinct().size == outputs.size) {
            "Output cache keys must be distinct"
        }

        val toComplete = HashMap<String, OwnedOutput>()
        val toAwait = HashMap<String, Deferred<Artifact.File>>()

        while (true) {
            inProgressMutex.withLock {
                if (outputs.none { (_, cacheKey) -> inProgress.contains(cacheKey) }) {
                    // We have control over all output files
                    for ((portKey, cacheKey) in outputs) {
                        val newDeferred = CompletableDeferred<Artifact.File>()
                        toComplete[portKey] = OwnedOutput(cacheKey, newDeferred)
                        inProgress[cacheKey] = newDeferred
                    }
                    break
                }

                toAwait.clear()
                for ((portKey, cacheKey) in outputs) {
                    val existing = inProgress[cacheKey]
                    if (existing != null) {
                        toAwait[portKey] = existing
                    }
                }
            }
            if (toAwait.size == outputs.size) {
                // A block with identical data is already running, so just take its outputs
                onCacheHit()
                return toAwait.mapValues { (_, deferred) -> deferred.await() }
            }
            // Some input conflicts, yield to the other block
            for (deferred in toAwait.values) {
                deferred.await()
            }
        }

        try {
            val cached = withContext(Dispatchers.IO) {
                toComplete.entries.map { (portKey, ownedOutput) ->
                    val (cacheKey, _) = ownedOutput
                    portKey to findCached(cacheKey)
                }.filter { (_, artifact) -> artifact != null }
            }

            if (cached.size == toComplete.size) {
                // All outputs are cached, skip the calculation
                val cached = cached.associate { (key, value) -> key to value!! }
                inProgressMutex.withLock {
                    for ((portKey, ownedOutput) in toComplete) {
                        val (cacheKey, deferred) = ownedOutput
                        inProgress.remove(cacheKey, deferred)
                        deferred.complete(cached.getValue(portKey))
                    }
                }
                onCacheHit()
                return cached
            }

            withContext(Dispatchers.IO) {
                // Make sure that the block doesn't see any previous files
                for ((_, ownedOutput) in toComplete) {
                    removeCached(ownedOutput.cacheKey)
                }
            }

            // Do the actual calculation
            val builder = OutputBuilder(outputs)
            builder.compute()

            withContext(Dispatchers.IO) {
                for ((portKey, ownedOutput) in toComplete) {
                    val (cacheKey, deferred) = ownedOutput
                    val artifact = builder.outputFiles[portKey]
                        ?: error("Output '$portKey' did not declare a file")
                    check(Files.isRegularFile(artifact.file)) {
                        "Output '$portKey' did not produce a file"
                    }
                    inProgressMutex.withLock { inProgress.remove(cacheKey, deferred) }
                    deferred.complete(artifact)
                }
            }
            return builder.outputFiles
        } catch (t: Throwable) {
            withContext(NonCancellable + Dispatchers.IO) {
                for ((cacheKey, deferred) in toComplete.values) {
                    removeCached(cacheKey)
                    inProgressMutex.withLock { inProgress.remove(cacheKey, deferred) }
                    deferred.completeExceptionally(t)
                }
            }
            throw t
        }
    }

    private fun getEntryDirectory(key: CacheKey): Path {
        val hex = key.toHex()
        val prefix = hex.substring(0, 2)
        return normalizedRoot.resolve(prefix).resolve(hex)
    }

    private fun findCached(key: CacheKey): Artifact.File? {
        val directory = getEntryDirectory(key)
        if (!directory.isDirectory()) {
            return null
        }

        val file = Files.list(directory).use { stream ->
            stream.filter { Files.isRegularFile(it) }.findFirst().orElse(null)
        } ?: return null

        val type = FileType.fromExtension(file.extension)
        return Artifact.File(file, type, key)
    }

    private fun removeCached(key: CacheKey) {
        val directory = getEntryDirectory(key)
        if (!Files.exists(directory)) {
            return
        }
        runCatching {
            Files.walk(directory).use { walk ->
                walk.sorted(Comparator.reverseOrder()).forEach { Files.deleteIfExists(it) }
            }
        }
    }

    private data class OwnedOutput(
        val cacheKey: CacheKey,
        val deferred: CompletableDeferred<Artifact.File>
    )

    private inner class OutputBuilder(
        private val outputs: Map<String, CacheKey>,
    ) : CacheManager.OutputBuilder {
        val outputFiles: Map<String, Artifact.File>
            field = HashMap<String, Artifact.File>()

        override fun putNew(key: String, type: FileType): Path {
            val cacheKey = outputs.getValue(key)
            val directory = getEntryDirectory(cacheKey)
            Files.createDirectories(directory)
            val path = directory.resolve("artifact").let { type.replaceExtension(it) }
            outputFiles[key] = Artifact.File(path, type, cacheKey)
            return path
        }

        override fun putExisting(key: String, type: FileType, source: Path) {
            val targetPath = putNew(key, type)

            val normalizedSource = source.toAbsolutePath().normalize()
            if (normalizedSource.startsWith(normalizedRoot)) {
                try {
                    Files.createLink(targetPath, normalizedSource)
                    return
                } catch (_: UnsupportedOperationException) {
                } catch (_: FileSystemException) {
                }
            }
            // fall back to copy if file is outside the cache directory or if copying is not supported
            Files.copy(normalizedSource, targetPath, StandardCopyOption.REPLACE_EXISTING)
        }
    }
}