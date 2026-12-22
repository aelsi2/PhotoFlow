package ru.nsu.photoflow.executor.block_types.builtin

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.nsu.photoflow.core.artifact_types.FileType
import ru.nsu.photoflow.core.block_types.BlockType
import ru.nsu.photoflow.core.block_types.BuiltinBlockTypeId
import ru.nsu.photoflow.core.block_types.builtin.CastBlockType
import ru.nsu.photoflow.core.parameters.EnumValue
import ru.nsu.photoflow.core.pipeline.BlockState
import ru.nsu.photoflow.executor.BlockContext
import ru.nsu.photoflow.executor.block_types.ExecBlockType
import ru.nsu.photoflow.executor.block_types.SimpleAction
import ru.nsu.photoflow.executor.cache.CacheKey
import ru.nsu.photoflow.executor.cache.CacheKey.Companion.sha256
import ru.nsu.photoflow.executor.model.Artifact

object CastExecBlockType : BlockType by CastBlockType, ExecBlockType {
    private val blockHash = BuiltinBlockTypeId.CAST.sha256()

    override fun getAction(blockState: BlockState) = object : SimpleAction(requireNotNull(blockState.signature)) {
        override suspend fun runSingle(
            inputs: Map<String, Artifact>,
            context: BlockContext,
            instanceId: Int,
        ): Map<String, Artifact> {
            val block = blockState.block
            val inFile = inputs.getValue("in") as Artifact.File
            val typeParam = block.params.getValue("type") as EnumValue
            val outType = CastBlockType.ENUM_TO_TYPE.getValue(typeParam).let(FileType::Builtin)
            val outKey = CacheKey.forOutput(
                outputKey = "out",
                blockId = block.id,
                blockHash = blockHash,
                params = block.params,
                inputs = mapOf("in" to inFile.cacheKey)
            )
            return context.cacheManager.withTransaction("out" to outKey) {
                withContext(Dispatchers.IO){
                    putExternalFile("out", outType, inFile.file)
                }
            }
        }
    }
}