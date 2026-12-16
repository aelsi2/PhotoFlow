package ru.nsu.photoflow.core.pipeline

import kotlin.collections.set

/**
 * Sorts the blocks in the pipeline graph topologically.
 *
 * The sorted blocks are stored in [sorted]. Does not throw exceptions. Error objects are stored in [errors].
 */
class TopoSort(pipeline: PipelineData) {
    /**
     * The resulting list of [BlockState] items where the block with the lowest index has no dependencies,
     * and the block with the highest index has the greatest dependency depth.
     */
    val sorted: List<BlockState>
        field: MutableList<BlockState> = ArrayList()

    /**
     * The list of errors encountered during sorting.
     * If there are errors, [sorted] contains a best-effort result, with possibly missing nodes or dependencies.
     */
    val errors: List<Error>
        field: MutableList<Error> = ArrayList()

    private val blocks: BlockSet = pipeline.blocks
    private val resultByKey: MutableMap<UInt, BlockState> = HashMap()
    private val visitStates: MutableMap<UInt, VisitState?> = HashMap()
    private val connectionsByBlocks: Map<UInt, List<Connection>> = pipeline.connections.groupBy { it.toId }

    init {
        for (block in blocks) {
            visit(block.id)
        }
    }

    /**
     * Throws an [IllegalStateException] if [errors] is not empty.
     */
    fun resultOrThrow(): List<BlockState> {
        if (errors.isEmpty()) {
            return sorted
        }
        throw IllegalStateException("Pipeline has errors:\n${errors.joinToString(separator = "\n") { "- $it" }}")
    }

    private fun visit(blockId: UInt): Boolean {
        when (visitStates[blockId]) {
            VisitState.VISITING -> {
                errors.addLast(Error.CycleDetected(blockId))
                return false
            }

            VisitState.VISITED -> return true
            VisitState.FAILED -> return false
            null -> visitStates[blockId] = VisitState.VISITING
        }

        val block = blocks.byKey[blockId]
        if (block == null) {
            errors.addLast(Error.MissingBlock(blockId))
            visitStates[blockId] = VisitState.FAILED
            return false
        }

        var hasBrokenDeps = false

        val blockDeps = connectionsByBlocks[blockId] ?: listOf()
        for (dependency in blockDeps) {
            if (!visit(dependency.fromId)) {
                errors.addLast(Error.BrokenDependency(blockId, dependency.fromId))
                hasBrokenDeps = true
            }
        }

        val inputs = HashMap<String, BlockState.Output>()
        for ((fromId, _, fromPort, toPort) in blockDeps) {
            val other = resultByKey[fromId] ?: continue
            val output = BlockState.Output(other, fromPort)

            if (inputs.putIfAbsent(toPort, output) != null) {
                errors.add(Error.DuplicateInputs(blockId, toPort))
                hasBrokenDeps = true
            }
        }

        val blockState = BlockState(block, inputs)
        resultByKey[blockId] = blockState
        sorted.addLast(blockState)

        if (hasBrokenDeps) {
            visitStates[blockId] = VisitState.FAILED
            return false
        } else {
            visitStates[blockId] = VisitState.VISITED
            return true
        }
    }

    private enum class VisitState {
        VISITING,
        VISITED,
        FAILED,
    }

    sealed interface Error {
        val blockId: UInt

        data class CycleDetected(override val blockId: UInt) : Error {
            override fun toString(): String {
                return "Detected cycle at block $blockId"
            }
        }

        data class DuplicateInputs(override val blockId: UInt, val portKey: String) : Error {
            override fun toString(): String {
                return "Block $blockId has duplicate input connections at $portKey"
            }
        }

        data class MissingBlock(override val blockId: UInt) : Error {
            override fun toString(): String {
                return "Block $blockId is missing"
            }
        }

        data class BrokenDependency(override val blockId: UInt, val failedDepId: UInt) : Error {
            override fun toString(): String {
                return "Block $blockId has a broken dependency on block $failedDepId"
            }
        }
    }
}
