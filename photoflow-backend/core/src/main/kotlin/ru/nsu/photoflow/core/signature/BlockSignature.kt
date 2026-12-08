package ru.nsu.photoflow.core.signature

import kotlinx.serialization.Serializable

/**
 * The set of block properties calculated by its inputs and parameter values.
 */
@Serializable
data class BlockSignature(
    val name: String,
    val isRoot: Boolean = false,
    val inputs: InputPortSet = InputPortSet(),
    val outputs: OutputPortSet = OutputPortSet(),
    val params: ParamSchema = ParamSchema(),
)