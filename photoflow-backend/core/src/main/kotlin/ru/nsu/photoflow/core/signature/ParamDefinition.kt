package ru.nsu.photoflow.core.signature

import kotlinx.serialization.Serializable
import ru.nsu.photoflow.core.HasKey
import ru.nsu.photoflow.core.KeyedList
import ru.nsu.photoflow.core.parameters.ParamType
import ru.nsu.photoflow.core.parameters.ParamValue

/**
 * Represents a block or a pipeline parameter.
 * - [key] The unique key of the parameter amongst other parameters of the block or the pipeline.
 * - [label] The human-friendly name of the parameter displayed in the editor.
 * - [type] The type of the parameter. Filters the values that can be assigned to it.
 * - [defaultValue] The default value of the parameter when the block is created or pipeline is run.
 *                  When `null`, the parameter is left empty, forcing the user to set a value.
 * - [bindable] Whether this parameter can be bound to a pipeline parameter (ignored in pipeline parameters themselves).
 */
@Serializable
data class ParamDefinition(
    override val key: String,
    val label: String,
    val type: ParamType,
    val defaultValue: ParamValue? = null,
    val bindable: Boolean = true,
) : HasKey<String>

/**
 * A list of parameters with unique keys.
 */
typealias ParamSchema = KeyedList<String, ParamDefinition>