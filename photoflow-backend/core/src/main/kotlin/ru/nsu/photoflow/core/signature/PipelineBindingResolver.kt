package ru.nsu.photoflow.core.signature

import ru.nsu.photoflow.core.parameters.ParamBinding
import ru.nsu.photoflow.core.parameters.ParamValueSet
import ru.nsu.photoflow.core.pipeline.BlockState
import ru.nsu.photoflow.core.pipeline.PipelineData

/**
 * Resolves the bindings in all blocks of the pipeline with the specified pipeline parameter set.
 */
class PipelineBindingResolver(private val validated: PipelineValidator.Result, private val paramSet: ParamValueSet) {
    private val paramSetWithDefaults = validated.pipeline.params.byKey
        .mapValues { (key, value) -> paramSet[key] ?: value.defaultValue }
        .filterValues { it != null }
        .mapValues { (_, value) -> value!! }
        .let(::HashMap)
        .let(::ParamValueSet)

    private val blocks = ArrayList<BlockState>()
    private val errors = ArrayList<Error>()
    private val resolvedStates = HashMap<UInt, BlockState>()

    private val result by lazy {
        checkPipelineParams()
        for (oldBlockState in validated.blocks) {
            val newBlockState = oldBlockState
                .let(::updateInputs)
                .let(::updateBlockParams)
            resolvedStates[newBlockState.block.id] = newBlockState
            blocks.addLast(newBlockState)
        }
        Result(validated.pipeline, blocks, errors)
    }

    /**
     * Resolves the bindings in a pipeline. Returns a result object with a list of resolved blocks and a list of errors.
     */
    fun resolveBindings(): Result = result

    private fun checkPipelineParams() {
        for ((paramKey, _, paramType, _, bindable) in validated.pipeline.params) {
            if (bindable) {
                errors.addLast(Error.BindablePipelineParameter(paramKey))
                continue
            }
            val paramValue = paramSetWithDefaults[paramKey]
            if (paramValue == null) {
                errors.addLast(Error.MissingParameter(paramKey))
                continue
            }
            if (paramValue is ParamBinding) {
                errors.addLast(Error.BoundPipelineParameter(paramKey))
                continue
            }
            if (!paramType.match(paramValue)) {
                errors.addLast(Error.ParameterTypeMismatch(paramKey))
            }
        }
        for (extraParam in paramSet.keys - validated.pipeline.params.byKey.keys) {
            errors.addLast(Error.ExtraneousParameter(extraParam))
        }
    }

    private fun updateInputs(blockState: BlockState): BlockState {
        val updatedInputs = blockState.inputs.mapValues { (_, output) ->
            val resolvedUpstream = resolvedStates[output.block.block.id] ?: output.block
            output.copy(block = resolvedUpstream)
        }
        return blockState.copy(inputs = updatedInputs)
    }

    private fun updateBlockParams(blockState: BlockState): BlockState {
        val block = blockState.block
        val params = block.params.resolveBindings(paramSetWithDefaults)
        return blockState.copy(
            block = block.copy(params = params)
        )
    }

    /**
     * The result of a pipeline binding resolution pass.
     */
    class Result internal constructor(
        /**
         * The original pipeline.
         */
        val pipeline: PipelineData,

        /**
         * The resulting list of [BlockState] items with resolved signatures,
         * same as [PipelineResolver.Result], with pipeline bindings resolved.
         */
        val blocks: List<BlockState>,

        /**
         * The list of errors encountered during binding resolution.
         */
        val errors: List<Error>
    ) {

        /**
         * Throws an [IllegalStateException] if [errors] is not empty.
         */
        fun throwIfError(): Result {
            if (errors.isEmpty()) {
                return this
            }
            throw IllegalStateException("Binding resolution errors:\n${errors.joinToString(separator = "\n") { "- $it" }}")
        }
    }

    sealed interface Error {
        data class MissingParameter(val key: String) : Error {
            override fun toString(): String {
                return "Missing value for pipeline parameter $key"
            }
        }

        data class ParameterTypeMismatch(val key: String) : Error {
            override fun toString(): String {
                return "Type mismatch in pipeline parameter $key"
            }
        }

        data class BoundPipelineParameter(val key: String) : Error {
            override fun toString(): String {
                return "Pipeline parameters cannot be bound: $key"
            }
        }

        data class BindablePipelineParameter(val key: String) : Error {
            override fun toString(): String {
                return "Pipeline parameters cannot be bindable: $key"
            }
        }

        data class ExtraneousParameter(val key: String) : Error {
            override fun toString(): String {
                return "Extraneous pipeline parameter: $key"
            }
        }
    }
}