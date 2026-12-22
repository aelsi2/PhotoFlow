package ru.nsu.photoflow.core.signature

import ru.nsu.photoflow.core.block_types.BlockInputState
import ru.nsu.photoflow.core.parameters.ParamBinding
import ru.nsu.photoflow.core.pipeline.BlockState
import ru.nsu.photoflow.core.pipeline.PipelineData

/**
 * Helper class for performing pipeline validation.
 */
class PipelineValidator(private val resolved: PipelineResolver.Result) {
    private val errors = ArrayList<Error>()
    private val visitedIds = HashSet<UInt>()

    private val result by lazy {
        for (block in resolved.blocks) {
            checkInputs(block, getInputState(block))
            checkParams(block)
        }
        val roots = resolved.blocks.filter { it.signature?.isRoot ?: false }
        for (root in roots) {
            visitRequired(root)
        }
        Result(resolved.pipeline, resolved.blocks, errors)
    }

    /**
     * Validates the pipeline. Returns a result object with a list of errors.
     */
    fun validate(): Result = result

    private fun visitRequired(blockState: BlockState) {
        if (visitedIds.contains(blockState.block.id)) {
            return
        }
        visitedIds.add(blockState.block.id)

        val block = blockState.block
        val signature = blockState.signature
        if (signature != null) {
            for ((key, _, _, required) in signature.inputs) {
                if (required && blockState.inputs[key] == null) {
                    errors.addLast(Error.MissingInput(block.id, key))
                }
            }
        }
        for (input in blockState.inputs) {
            visitRequired(input.value.block)
        }
    }

    private fun checkParams(blockState: BlockState) {
        val signature = blockState.signature ?: return
        val block = blockState.block
        val paramSet = blockState.block.params
        for ((paramKey, _, paramType, defaultValue, bindable) in signature.params) {
            val paramValue = paramSet[paramKey] ?: defaultValue
            if (paramValue == null) {
                errors.addLast(Error.MissingParameter(block.id, paramKey))
                continue
            }
            if (paramValue is ParamBinding) {
                if (!bindable) {
                    errors.addLast(Error.UnbindableParameterBound(block.id, paramKey))
                    continue
                }
                val pipelineParam = resolved.pipeline.params.byKey[paramValue.targetKey]
                if (pipelineParam == null) {
                    errors.addLast(Error.InvalidBinding(block.id, paramKey))
                } else if (paramType notSup pipelineParam.type) {
                    errors.addLast(Error.InvalidBinding(block.id, paramKey))
                }
            } else {
                if (!paramType.match(paramValue)) {
                    errors.addLast(Error.ParameterTypeMismatch(block.id, paramKey))
                }
            }
        }
        for (extraParam in paramSet.keys - signature.params.byKey.keys) {
            errors.addLast(Error.ExtraneousParameter(block.id, extraParam))
        }
    }

    private fun checkInputs(blockState: BlockState, inputState: BlockInputState) {
        val signature = blockState.signature ?: return
        val block = blockState.block
        for (extraKey in blockState.inputs.keys - signature.inputs.byKey.keys) {
            errors.addLast(Error.ExtraneousConnection(block.id, extraKey))
        }
        for ((key, _, constraint, _) in signature.inputs) {
            val connectedType = inputState[key]
            if (connectedType != null && !constraint.accepts(connectedType)) {
                errors.addLast(Error.InputTypeMismatch(block.id, key))
            }
        }
    }

    private fun getInputState(blockState: BlockState): BlockInputState {
        val block = blockState.block
        val inputState = HashMap<String, OutputType>()
        for ((key, other) in blockState.inputs.entries) {
            val otherBlockId = other.block.block.id
            val otherPortKey = other.blockOutputKey
            val otherSignature = other.block.signature
            val outputType = otherSignature?.outputs?.byKey?.get(otherPortKey)?.type
            if (outputType != null) {
                inputState[key] = outputType
            } else {
                errors.addLast(Error.BrokenDependency(block.id, otherBlockId, otherPortKey))
            }
        }
        return inputState
    }

    /**
     * The result of a pipeline validation pass.
     */
    class Result internal constructor(
        /**
         * The original pipeline.
         */
        val pipeline: PipelineData,

        /**
         * The resulting list of [BlockState] items with resolved signatures,
         * same as [PipelineResolver.Result].
         */
        val blocks: List<BlockState>,

        /**
         * The list of errors encountered validation.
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
            throw IllegalStateException("Pipeline validation errors:\n${errors.joinToString(separator = "\n") { "- $it" }}")
        }
    }


    sealed interface Error {
        val blockId: UInt

        data class ExtraneousConnection(override val blockId: UInt, val portKey: String) : Error {
            override fun toString(): String {
                return "Block $blockId has an extraneous connection on input port $portKey"
            }
        }

        data class InputTypeMismatch(override val blockId: UInt, val portKey: String) : Error {
            override fun toString(): String {
                return "Block $blockId has a mismatching type on input port $portKey"
            }
        }

        data class MissingInput(override val blockId: UInt, val portKey: String) : Error {
            override fun toString(): String {
                return "Block $blockId has a missing required input $portKey"
            }
        }

        data class ExtraneousParameter(override val blockId: UInt, val key: String) : Error {
            override fun toString(): String {
                return "Block $blockId has an extraneous parameter $key"
            }
        }

        data class ParameterTypeMismatch(override val blockId: UInt, val key: String) : Error {
            override fun toString(): String {
                return "Block $blockId has a mismatching value type in parameter $key"
            }
        }

        data class MissingParameter(override val blockId: UInt, val key: String) : Error {
            override fun toString(): String {
                return "Block $blockId has a missing parameter $key"
            }
        }

        data class InvalidBinding(override val blockId: UInt, val key: String) : Error {
            override fun toString(): String {
                return "Block $blockId has an invalid binding in parameter $key"
            }
        }

        data class UnbindableParameterBound(override val blockId: UInt, val key: String) : Error {
            override fun toString(): String {
                return "Block $blockId has an unbindable parameter bound: $key"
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