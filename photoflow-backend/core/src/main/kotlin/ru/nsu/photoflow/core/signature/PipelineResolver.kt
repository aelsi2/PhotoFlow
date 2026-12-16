package ru.nsu.photoflow.core.signature

import ru.nsu.photoflow.core.block_types.BlockInputState
import ru.nsu.photoflow.core.block_types.BlockTypeId
import ru.nsu.photoflow.core.block_types.registry.BlockTypeRegistry
import ru.nsu.photoflow.core.parameters.ParamValueSet
import ru.nsu.photoflow.core.pipeline.BlockState
import ru.nsu.photoflow.core.pipeline.PipelineData
import ru.nsu.photoflow.core.pipeline.PipelineSorter

/**
 * Helper class for resolving all block signatures in a pipeline.
 */
class PipelineResolver(private val sorted: PipelineSorter.Result, private val typeRegistry: BlockTypeRegistry) {
    private val blocks = ArrayList<BlockState>()
    private val errors = ArrayList<Error>()
    private val resolvedStates = HashMap<UInt, BlockState>()

    private val result by lazy {
        for (oldBlockState in sorted.blocks) {
            val newBlockState = oldBlockState
                .let(::checkTypeKnown)
                .let(::updateInputs)
                .let(::tryResolveSignature)
                .let(::useDefaultParams)
                .let {
                    // Re-calculate signature with default parameter values
                    // This should not be necessary, but it protects against buggy blocks.
                    if (it.signature != null) tryResolveSignature(it) else it
                }
            resolvedStates[newBlockState.block.id] = newBlockState
            blocks.addLast(newBlockState)
        }
        Result(sorted.pipeline, blocks, errors)
    }

    /**
     * Resolves the block signatures in the pipeline. Does not throw exceptions.
     * The errors are stored in the returned result.
     */
    fun resolve(): Result = result

    private fun updateInputs(blockState: BlockState): BlockState {
        val updatedInputs = blockState.inputs.mapValues { (_, output) ->
            val resolvedUpstream = resolvedStates[output.block.block.id] ?: output.block
            output.copy(block = resolvedUpstream)
        }
        return blockState.copy(inputs = updatedInputs)
    }

    private fun checkTypeKnown(blockState: BlockState): BlockState {
        val block = blockState.block
        if (!typeRegistry.isKnown(block.typeId)) {
            errors.addLast(Error.UnknownType(block.id, block.typeId))
        }
        return blockState
    }

    private fun useDefaultParams(blockState: BlockState): BlockState {
        val block = blockState.block
        val signature = blockState.signature ?: return blockState
        val defaultValues = ParamValueSet()
        for ((key, _, _, defaultValue) in signature.params) {
            if (key !in blockState.block.params && defaultValue != null) {
                defaultValues[key] = defaultValue
            }
        }
        return blockState.copy(
            block = block.copy(params = block.params + defaultValues)
        )
    }

    private fun tryResolveSignature(blockState: BlockState): BlockState {
        val block = blockState.block
        if (!typeRegistry.isKnown(block.typeId)) {
            return blockState
        }
        val inputState = getInputState(blockState)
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
        val inputState = HashMap<String, OutputType>()
        for ((key, other) in blockState.inputs.entries) {
            val otherBlockId = other.block.block.id
            val otherPortKey = other.blockOutputKey
            val otherSignature = resolvedStates[otherBlockId]?.signature
            val outputType = otherSignature?.outputs?.byKey?.get(otherPortKey)?.type
            if (outputType != null) {
                inputState[key] = outputType
            }
        }
        return inputState
    }

    /**
     * The result of a block signature resolution.
     */
    class Result internal constructor(
        /**
         * The original pipeline.
         */
        val pipeline: PipelineData,

        /**
         * The resulting list of [BlockState] items with resolved signatures,
         * in the same order as in [PipelineSorter.Result].
         *
         * If there are no errors, all items have an associated [BlockSignature].
         */
        val blocks: List<BlockState>,

        /**
         * The list of errors encountered during signature resolution.
         * If there are errors, [blocks] contains a best-effort result, with possibly missing block signatures.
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
            throw IllegalStateException("Pipeline resolution errors:\n${errors.joinToString(separator = "\n") { "- $it" }}")
        }
    }

    sealed interface Error {
        val blockId: UInt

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
    }
}