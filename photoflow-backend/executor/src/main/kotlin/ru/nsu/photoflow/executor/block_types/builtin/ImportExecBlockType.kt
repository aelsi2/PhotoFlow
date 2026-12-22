package ru.nsu.photoflow.executor.block_types.builtin

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.nsu.photoflow.core.artifact_types.FileType
import ru.nsu.photoflow.core.block_types.BlockType
import ru.nsu.photoflow.core.block_types.builtin.ImportBlockType
import ru.nsu.photoflow.core.parameters.FilePathValue
import ru.nsu.photoflow.core.pipeline.BlockState
import ru.nsu.photoflow.executor.BlockContext
import ru.nsu.photoflow.executor.block_types.ExecBlockType
import ru.nsu.photoflow.executor.block_types.SimpleAction
import ru.nsu.photoflow.executor.cache.CacheKey
import ru.nsu.photoflow.executor.model.Artifact
import java.nio.file.Files
import kotlin.io.path.Path
import kotlin.io.path.extension

object ImportExecBlockType : BlockType by ImportBlockType, ExecBlockType {
    override fun getAction(blockState: BlockState) = object : SimpleAction(requireNotNull(blockState.signature)) {
        override suspend fun runSingle(
            inputs: Map<String, Artifact>,
            context: BlockContext,
            instanceId: Int,
        ): Map<String, Artifact> {
            val block = blockState.block
            val pathParam = block.params["path"] as? FilePathValue
            check(pathParam != null) {
                "Missing value for parameter `path`"
            }
            val path = Path(pathParam.value)
            check(Files.isRegularFile(path)) {
                "The specified file does not exist: ${pathParam.value}"
            }
            val type = FileType.fromExtension(path.extension)
            val cacheKey = withContext(Dispatchers.IO) {
                CacheKey.fromFile(path)
            }
            return mapOf("file" to Artifact.File(path, type, cacheKey))
        }
    }
}