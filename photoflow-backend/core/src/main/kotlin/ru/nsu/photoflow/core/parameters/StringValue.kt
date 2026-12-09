package ru.nsu.photoflow.core.parameters

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * String parameter type.
 */
@Serializable
@SerialName("string")
data class StringType(val allowEmpty: Boolean) : PrimitiveType {
    override fun isSuper(other: ParamType): Boolean = other is StringType && (allowEmpty || !other.allowEmpty)
    override fun match(value: ParamValue): Boolean = value is StringValue && (allowEmpty || value.value.isNotEmpty())

    companion object {
        /**
         * String type that allows empty strings.
         */
        val DEFAULT = StringType(true)

        /**
         * String type that doesn't allow empty strings.
         */
        val NO_EMPTY = StringType(false)
    }
}

/**
 * String parameter value.
 */
@Serializable
@SerialName("string")
data class StringValue(val value: String) : PrimitiveValue