package ru.nsu.photoflow.core.signature

import kotlinx.serialization.Serializable
import ru.nsu.photoflow.core.HasKey
import ru.nsu.photoflow.core.KeyedList

/**
 * A block's input port definition.
 * - [key] is a unique key that identifies the input port in the block type.
 * - [label] is a human-friendly name displayed in the editor.
 * - [required] means that the block requires the input to be connected to execute and produce an output.
 */
@Serializable
data class InputPortDefinition(
    override val key: String,
    val label: String,
    val constraint: InputConstraint,
    val required: Boolean,
) : HasKey<String>

/**
 * A list of input ports with unique keys.
 */
typealias InputPortSet = KeyedList<String, InputPortDefinition>