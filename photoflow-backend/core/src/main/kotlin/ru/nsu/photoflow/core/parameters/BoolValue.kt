package ru.nsu.photoflow.core.parameters

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Boolean parameter type.
 */
@Serializable
@SerialName("bool")
object BoolType : PrimitiveType {
    override fun isSuper(other: ParamType): Boolean = BoolType == other
    override fun match(value: ParamValue): Boolean = value is BoolValue
}

/**
 * Boolean parameter value.
 */
@Serializable
@SerialName("bool")
data class BoolValue(val value: Boolean) : PrimitiveValue {
}