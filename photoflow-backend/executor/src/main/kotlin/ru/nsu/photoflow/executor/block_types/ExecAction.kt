package ru.nsu.photoflow.executor.block_types

import ru.nsu.photoflow.core.signature.BlockSignature
import ru.nsu.photoflow.executor.BlockContext
import ru.nsu.photoflow.executor.model.ExecPort
import ru.nsu.photoflow.executor.model.SplitNode

/**
 * Represents the action performed by a single block in the execution model.
 */
interface ExecAction {
    /**
     * The signature of the block this action is for.
     */
    val signature: BlockSignature

    /**
     * Runs the action on the specified inputs, in the specified [BlockContext], producing a map of results,
     * where the key set must be the same as the key set of [BlockSignature.outputs].
     */
    suspend fun run(inputs: Map<String, ExecPort>, context: BlockContext): Map<String, SplitNode>
}