package ru.nsu.photoflow.core.block_types

import ru.nsu.photoflow.core.parameters.ParamValueSet
import ru.nsu.photoflow.core.signature.BlockSignature
import ru.nsu.photoflow.core.signature.InputPortSet
import ru.nsu.photoflow.core.signature.OutputType
import ru.nsu.photoflow.core.signature.ValueScope

/**
 * Describes the properties of a block in the editor.
 */
interface BlockType {
    /**
     * Gets the initial signature of the block used before it has been connected to anything.
     */
    fun getSignature(): BlockSignature = getSignature(0u, ParamValueSet(), mapOf())

    /**
     * Gets the signature of the block depending on its current parameter values and connected inputs.
     * Inputs should have a predictable dependency order without cycles to prevent bugs in the editor.
     */
    fun getSignature(blockId: UInt, params: ParamValueSet, inputs: BlockInputState): BlockSignature
}

/**
 * Describes the input connections of block.
 */
typealias BlockInputState = Map<String, OutputType>

/**
 * Finds the most nested scope in the input state.
 */
fun BlockInputState.mostNestedScope(): ValueScope? {
    return values.map { it.scope }.maxByOrNull { it.depth }
}

/**
 * Finds the most nested scope in the input state.
 */
fun InputPortSet.mostNestedScope(): ValueScope? {
    return byKey.values.mapNotNull { it.constraint.scope }.maxByOrNull { it.depth }
}
