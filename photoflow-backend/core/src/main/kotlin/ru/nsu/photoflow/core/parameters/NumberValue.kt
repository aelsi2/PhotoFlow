package ru.nsu.photoflow.core.parameters

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Number parameter type, with optional min/max values and step.
 * The step is not used for value validation. It is used in the editor only.
 */
@Serializable
@SerialName("number")
data class NumberType(
    val minValue: Double? = null,
    val maxValue: Double? = null,
    val step: Double? = null,
) : PrimitiveType {
    override fun isSuper(other: ParamType): Boolean {
        if (other is NumberType) {
            val minValue = minValue ?: Double.NEGATIVE_INFINITY
            val maxValue = maxValue ?: Double.POSITIVE_INFINITY
            val otherMinValue = other.minValue ?: Double.NEGATIVE_INFINITY
            val otherMaxValue = other.maxValue ?: Double.POSITIVE_INFINITY
            return minValue <= otherMinValue && maxValue >= otherMaxValue
        }
        return false
    }

    override fun match(value: ParamValue): Boolean {
        if (value !is NumberValue) {
            return false
        }
        val minValue = minValue ?: Double.NEGATIVE_INFINITY
        val maxValue = maxValue ?: Double.POSITIVE_INFINITY
        return value.value in minValue..maxValue
    }

    companion object {
        /**
         * The most generic number type with no lower or upper limits.
         */
        val DEFAULT = NumberType()
    }
}

/**
 * Number parameter value.
 */
@Serializable
@SerialName("number")
data class NumberValue(val value: Double) : PrimitiveValue