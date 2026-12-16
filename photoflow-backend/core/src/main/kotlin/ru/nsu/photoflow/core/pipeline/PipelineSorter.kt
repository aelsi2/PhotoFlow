package ru.nsu.photoflow.core.pipeline

/**
 * Helper class for sorting a pipeline topologically.
 */
class PipelineSorter(private val pipeline: PipelineData) {
    private val blocks = ArrayList<BlockState>()
    private val errors = ArrayList<Error>()
    private val allBlocks: BlockSet = pipeline.blocks
    private val resultByKey: MutableMap<UInt, BlockState> = HashMap()
    private val visitStates: MutableMap<UInt, VisitState?> = HashMap()
    private val connectionsByBlocks: Map<UInt, List<Connection>> = pipeline.connections.groupBy { it.toId }

    private val result by lazy {
        for (block in allBlocks) {
            visit(block.id)
        }
        Result(pipeline, blocks, errors)
    }

    /**
     * Sorts the pipeline. Does not throw exceptions. The errors are stored in the returned result.
     */
    fun sort(): Result = result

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

        val block = allBlocks.byKey[blockId]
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
        blocks.addLast(blockState)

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

    /**
     * The result of a topological sort.
     */
    class Result internal constructor(
        /**
         * The original pipeline.
         */
        val pipeline: PipelineData,

        /**
         * The list of [BlockState] items where the block with the lowest index has no dependencies,
         * and the block with the highest index has the greatest dependency depth.
         */
        val blocks: List<BlockState>,

        /**
         * The list of errors encountered during sorting.
         * If there are errors, [blocks] contains a best-effort result, with possibly missing nodes or dependencies.
         */
        val errors: List<Error>
    ) {

        /**
         * Throws an [IllegalStateException] if [errors] is not empty.
         */
        fun blocksOrThrow(): List<BlockState> {
            if (errors.isEmpty()) {
                return blocks
            }
            throw IllegalStateException("Pipeline sorting errors:\n${errors.joinToString(separator = "\n") { "- $it" }}")
        }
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
