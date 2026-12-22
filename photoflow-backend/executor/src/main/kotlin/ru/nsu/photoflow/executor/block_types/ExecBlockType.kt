package ru.nsu.photoflow.executor.block_types

import ru.nsu.photoflow.core.block_types.BlockType
import ru.nsu.photoflow.core.pipeline.BlockState

interface ExecBlockType : BlockType {
    fun getAction(blockState: BlockState): ExecAction
}