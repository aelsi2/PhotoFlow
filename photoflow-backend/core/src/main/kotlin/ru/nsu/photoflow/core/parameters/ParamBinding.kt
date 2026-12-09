package ru.nsu.photoflow.core.parameters

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A special parameter value that represents a reference to
 * the value of the pipeline parameter with the name [paramName].
 *
 * Replaced with actual values in [ParamValueSet.resolveBindings].
 */
@Serializable
@SerialName("binding")
data class ParamBinding(val paramName: String) : ParamValue