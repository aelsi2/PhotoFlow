package ru.nsu.photoflow.core.signature

import kotlinx.serialization.Serializable
import ru.nsu.photoflow.core.HasKey
import ru.nsu.photoflow.core.KeyedList

/**
 * A block's output port definition.
 * - [key] Unique key that identifies the output port in the block type.
 * - [label] Human-friendly name displayed in the editor.
 * - [type] The type of the artifacts produced by this port.
 */
@Serializable
data class OutputPortDefinition(
    override val key: String,
    val label: String,
    val type: OutputType,
) : HasKey<String>

/**
 * A list of output ports with unique keys.
 */
typealias OutputPortSet = KeyedList<String, OutputPortDefinition>
