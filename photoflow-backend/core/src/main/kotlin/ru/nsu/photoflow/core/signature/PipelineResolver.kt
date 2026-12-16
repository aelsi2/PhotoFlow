package ru.nsu.photoflow.core.signature

import ru.nsu.photoflow.core.block_types.BlockInputState
import ru.nsu.photoflow.core.block_types.BlockTypeId
import ru.nsu.photoflow.core.pipeline.BlockState
import ru.nsu.photoflow.core.pipeline.PipelineData
import ru.nsu.photoflow.core.pipeline.TopoSort

/**
 * Sorts the pipeline graph topologically and resolves all block signatures.
 *
 * The sorted blocks with signatures are stored in [blockStates].
 * Does not throw exceptions. Error objects are stored in [errors].
 */
class PipelineResolver(pipeline: PipelineData, private val typeRegistry: BlockTypeRegistry) {
    /**
     * The resulting list of [BlockState] items where the block with the lowest index has no dependencies,
     * and the block with the highest index has the greatest dependency depth.
     *
     * If there were no errors, all items have an associated [BlockSignature].
     */
    val blockStates: List<BlockState>
        field: MutableList<BlockState> = ArrayList()

    /**
     * The list of errors encountered during sorting and signature resolution.
     * If there are errors, [blockStates] contains a best-effort result,
     * with possibly missing nodes, dependencies or block signatures.
     */
    val errors: List<Error>
        field: MutableList<Error> = ArrayList()

    private val resolvedStates = HashMap<UInt, BlockState>()

    init {
        val topoSort = TopoSort(pipeline)
        errors.addAll(topoSort.errors.map { Error.SortError(it.blockId, it) })

        for (blockState in topoSort.result) {
            val block = blockState.block
            val blockState = if (typeRegistry.isKnown(block.typeId)) {
                blockState.let(::updateInputs).let {
                    val inputState = getInputState(blockState)
                    tryResolveSignature(it, inputState)
                }
            } else {
                errors.addLast(Error.UnknownType(block.id, block.typeId))
                updateInputs(blockState)
            }
            resolvedStates[block.id] = blockState
            blockStates.addLast(blockState)
        }
    }

    private fun updateInputs(blockState: BlockState): BlockState {
        val updatedInputs = blockState.inputs.mapValues { (_, output) ->
            val resolvedUpstream = resolvedStates[output.block.block.id] ?: output.block
            output.copy(block = resolvedUpstream)
        }
        return blockState.copy(inputs = updatedInputs)
    }

    private fun tryResolveSignature(blockState: BlockState, inputState: BlockInputState): BlockState {
        val block = blockState.block
        try {
            val signature = typeRegistry.resolve(block, block.params, inputState)
            val blockState = blockState.copy(signature = signature)
            return blockState
        } catch (error: Exception) {
            errors.addLast(Error.TypeResolveError(blockState.block.id, error))
            return blockState
        }
    }

    private fun getInputState(blockState: BlockState): BlockInputState {
        val block = blockState.block
        val inputState = HashMap<String, OutputType>()
        for ((key, other) in blockState.inputs.entries) {
            val otherBlockId = other.block.block.id
            val otherPortKey = other.blockOutputKey
            val otherSignature = resolvedStates[otherBlockId]?.signature
            val outputType = otherSignature?.outputs?.byKey?.get(otherPortKey)?.type
            if (outputType != null) {
                inputState[key] = outputType
            } else {
                errors.addLast(Error.BrokenDependency(block.id, otherBlockId, otherPortKey))
            }
        }
        return inputState
    }

    sealed interface Error {
        val blockId: UInt

        data class SortError(override val blockId: UInt, val sortError: TopoSort.Error) : Error {
            override fun toString(): String {
                return sortError.toString()
            }
        }

        data class UnknownType(override val blockId: UInt, val typeId: BlockTypeId) : Error {
            override fun toString(): String {
                return "Block $blockId has unknown type: $typeId"
            }
        }

        data class TypeResolveError(override val blockId: UInt, val error: Exception) : Error {
            override fun toString(): String {
                return "Error while resolving block signature for $blockId: $error"
            }
        }

        data class BrokenDependency(override val blockId: UInt, val otherBlockId: UInt, val otherPortKey: String) :
            Error {
            override fun toString(): String {
                return "Block $blockId has a broken dependency on block $otherBlockId port $otherPortKey"
            }
        }
    }
}