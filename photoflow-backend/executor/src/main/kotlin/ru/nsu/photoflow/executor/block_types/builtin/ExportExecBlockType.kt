package ru.nsu.photoflow.executor.block_types.builtin

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.nsu.photoflow.core.block_types.BlockType
import ru.nsu.photoflow.core.block_types.builtin.ExportBlockType
import ru.nsu.photoflow.core.parameters.FilePathValue
import ru.nsu.photoflow.core.pipeline.BlockState
import ru.nsu.photoflow.executor.BlockContext
import ru.nsu.photoflow.executor.block_types.ExecBlockType
import ru.nsu.photoflow.executor.block_types.SimpleAction
import ru.nsu.photoflow.executor.model.Artifact
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlin.io.path.Path

object ExportExecBlockType : BlockType by ExportBlockType, ExecBlockType {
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
            val sourceFile = inputs["file"] as? Artifact.File ?: return mapOf()

            val sourcePath = sourceFile.file
            val targetPath = Path(pathParam.value)

            withContext(Dispatchers.IO) {
                check(Files.isRegularFile(sourcePath)) {
                    "Cached file no longer exists: $sourcePath"
                }
                targetPath.parent?.let(Files::createDirectories)
                Files.copy(sourcePath, targetPath, StandardCopyOption.REPLACE_EXISTING)
            }
            return mapOf()
        }
    }
}