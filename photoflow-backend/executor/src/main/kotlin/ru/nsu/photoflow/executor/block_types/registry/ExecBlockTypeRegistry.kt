package ru.nsu.photoflow.executor.block_types.registry

import ru.nsu.photoflow.core.block_types.registry.BlockTypeRegistry
import ru.nsu.photoflow.core.pipeline.BlockState
import ru.nsu.photoflow.executor.block_types.ExecAction

/**
 *  Interface for a registry construction actions for fully resolved blocks.
 */
interface ExecBlockTypeRegistry : BlockTypeRegistry {
    /**
     * Gets the action for a block based on the resolved state.
     */
    fun getAction(blockState: BlockState): ExecAction
}