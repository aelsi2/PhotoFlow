package ru.nsu.photoflow.executor.cache

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import ru.nsu.photoflow.core.artifact_types.ArtifactType
import ru.nsu.photoflow.core.artifact_types.FileType
import ru.nsu.photoflow.core.artifact_types.FileType.Companion.replaceExtension
import ru.nsu.photoflow.core.artifact_types.ListType
import ru.nsu.photoflow.executor.model.Artifact
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.security.SecureRandom
import kotlin.io.path.*

class DiskCacheManager(cacheRoot: Path?) : CacheManager {
    private val normalizedRoot = (cacheRoot ?: Files.createTempDirectory("photoFlowTmp"))
        .toAbsolutePath().normalize()
    private val random = SecureRandom()

    init {
        Files.createDirectories(normalizedRoot)
    }

    override suspend fun withTransaction(
        outputs: Map<String, CacheKey>,
        onCacheHit: suspend () -> Unit,
        noSkip: Boolean,
        compute: suspend CacheManager.TransactionBuilder.() -> Unit,
    ): Map<String, Artifact> {
        if (!noSkip) {
            if (outputs.isEmpty()) {
                onCacheHit()
                return emptyMap()
            }

            val cached = withContext(Dispatchers.IO) {
                outputs.map { (portKey, cacheKey) ->
                    portKey to findCached(cacheKey)
                }.filter { (_, artifact) -> artifact != null }
            }

            if (cached.size == outputs.size) {
                // All outputs are cached, skip the calculation
                val cached = cached.associate { (key, value) -> key to value!! }
                onCacheHit()
                return cached
            }
        }

        val tempDirs = ArrayList<Path>()
        try {
            // Do the actual calculation
            val builder = TransactionBuilder(outputs, tempDirs)
            builder.compute()

            // Validate and commit transaction
            return withContext(Dispatchers.IO) {
                val artifactsToCommit = builder.outputArtifacts
                for (portKey in outputs.keys) {
                    artifactsToCommit[portKey] ?: error("Output '$portKey' did not declare a an artifact")
                }
                for (artifact in artifactsToCommit.values.flatMap { it.enumerateLeafToRoot() }) {
                    val sourcePath = artifact.file ?: continue
                    check(Files.isRegularFile(sourcePath)) {
                        "Cannot commit file because it is missing"
                    }
                }

                val committed = HashMap<CacheKey, Artifact>()
                fun commit(artifact: Artifact): Artifact {
                    committed[artifact.cacheKey]?.let { return it }

                    val withCommittedChildren = when (artifact) {
                        is Artifact.File -> artifact
                        is Artifact.List -> artifact.copy(children = artifact.children.map(::commit))
                    }

                    val sourcePath = withCommittedChildren.file ?: return withCommittedChildren
                    val directory = getEntryDirectory(withCommittedChildren.cacheKey)
                    val targetPath = getArtifactPath(directory, withCommittedChildren.type)
                    Files.createDirectories(directory)

                    try {
                        Files.move(
                            sourcePath,
                            targetPath,
                            StandardCopyOption.REPLACE_EXISTING,
                            StandardCopyOption.ATOMIC_MOVE
                        )
                    } catch (error: java.nio.file.AccessDeniedException) {
                        // Move may fail on Windows if the file is already open by someone else
                        // If the file is open by someone else, then it already is cached, so we can skip it
                        if (!Files.isRegularFile(targetPath)) {
                            throw error
                        }
                        Files.deleteIfExists(sourcePath)
                    }
                    // If we get an error here, then we'll have a partial commit, but this is fine
                    // because the successfully committed files should still be valid

                    return withCommittedChildren.withFile(targetPath).also {
                        committed[artifact.cacheKey] = it
                    }
                }

                artifactsToCommit.mapValues { (_, value) -> commit(value) }
            }
        } finally {
            withContext(Dispatchers.IO + NonCancellable) {
                for (tempDir in tempDirs) {
                    removeDirectory(tempDir)
                }
            }
        }
    }

    private fun makeTempDirectory(): Path {
        val path = normalizedRoot.resolve("tmp_${random.nextLong().toULong()}")
        Files.createDirectories(path)
        return path
    }

    private fun getEntryDirectory(key: CacheKey, root: Path = normalizedRoot): Path {
        val hex = key.toHex()
        val prefix = hex.substring(0, 2)
        return root.resolve(prefix).resolve(hex)
    }

    private fun getArtifactPath(entryDirectory: Path, type: ArtifactType): Path = when (type) {
        is FileType -> entryDirectory.resolve("file").let { type.replaceExtension(it) }
        is ListType -> entryDirectory.resolve("list.json")
    }

    private fun findCached(key: CacheKey): Artifact? {
        val directory = getEntryDirectory(key)
        if (!directory.isDirectory()) {
            return null
        }

        val file = Files.list(directory).use { stream ->
            stream.filter { Files.isRegularFile(it) }.findFirst().orElse(null)
        } ?: return null

        return when (file.nameWithoutExtension) {
            "file" -> {
                val type = FileType.fromExtension(file.extension)
                Artifact.File(file, type, key)
            }

            "list" if file.extension == "json" -> {
                val cachedList = CachedList.read(file)
                val children = cachedList.children.map { findCached(it) }
                if (children.any { it == null }) {
                    return null
                }
                @Suppress("UNCHECKED_CAST")
                Artifact.List(children as List<Artifact>, cachedList.type, key)
            }

            else -> error("Invalid cache entry")
        }
    }

    private fun removeDirectory(directory: Path) {
        if (!Files.exists(directory)) {
            return
        }
        try {
            Files.walk(directory).use { walk ->
                walk.sorted(Comparator.reverseOrder()).forEach { Files.deleteIfExists(it) }
            }
        } catch (_: Exception) {
        }
    }

    private fun copyOrLink(source: Path, target: Path) {
        val normalizedSource = source.toAbsolutePath().normalize()
        if (normalizedSource.startsWith(normalizedRoot)) {
            try {
                Files.createLink(target, normalizedSource)
                return
            } catch (_: UnsupportedOperationException) {
            } catch (_: FileSystemException) {
            }
        }
        Files.copy(
            normalizedSource,
            target,
            StandardCopyOption.REPLACE_EXISTING
        )
    }

    @Serializable
    private data class CachedList(
        val type: ListType,
        val children: List<CacheKey>
    ) {
        companion object {
            private val JSON = Json {}

            fun read(path: Path): CachedList {
                val text = path.readText(Charsets.UTF_8)
                return JSON.decodeFromString<CachedList>(text)
            }

        }

        fun write(path: Path) {
            val text = JSON.encodeToString(this)
            path.writeText(text)
        }
    }

    private inner class TransactionBuilder(
        private val outputs: Map<String, CacheKey>,
        private val tempDirs: MutableList<Path>,
    ) : CacheManager.TransactionBuilder {
        private val tempDir: Path = makeTempDir()

        val outputArtifacts: Map<String, Artifact>
            field = HashMap<String, Artifact>()

        override fun putFile(key: String, type: FileType): Path {
            val cacheKey = outputs.getValue(key)
            val directory = getEntryDirectory(cacheKey, tempDir)
            val path = getArtifactPath(directory, type)
            Files.createDirectories(directory)
            outputArtifacts[key] = Artifact.File(path, type, cacheKey)
            return path
        }

        override fun putList(key: String, type: ListType, children: List<Artifact>) {
            putExternal(key, Artifact.List(children, type, outputs.getValue(key)))
        }

        override fun putExternal(key: String, artifact: Artifact): Artifact =
            putExternal(artifact).also { outputArtifacts[key] = it }

        private fun putExternal(artifact: Artifact): Artifact = when (artifact) {
            is Artifact.List -> {
                val children = artifact.children.map { putExternal(it) }
                val directory = getEntryDirectory(artifact.cacheKey, tempDir)
                val path = getArtifactPath(directory, artifact.type)
                Files.createDirectories(directory)
                CachedList(artifact.type, children.map { it.cacheKey }).write(path)
                artifact.copy(children = children, file = path)
            }

            is Artifact.File -> {
                val directory = getEntryDirectory(artifact.cacheKey, tempDir)
                val path = getArtifactPath(directory, artifact.type)
                Files.createDirectories(directory)
                copyOrLink(artifact.file, path)
                artifact.copy(file = path)
            }
        }

        override fun makeTempDir(): Path = this@DiskCacheManager.makeTempDirectory().also { tempDirs.addLast(it) }
    }
}