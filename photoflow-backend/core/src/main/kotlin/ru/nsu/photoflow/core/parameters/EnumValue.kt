package ru.nsu.photoflow.core.parameters

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Enumeration parameter type, with a fixed set of possible values.
 * [labels] is a map from [EnumValue.value] values to human-readable variant labels.
 */
@Serializable
@SerialName("enum")
data class EnumType(val variants: Set<EnumValue>, val labels: Map<String, String>) : PrimitiveType {
    constructor(variants: Set<EnumValue>) : this(variants, variants.associate { Pair(it.value, it.value) })

    override fun isSuper(other: ParamType): Boolean {
        if (other !is EnumType) {
            return false
        }
        return other.variants.all { otherVariant -> variants.any { it.value == otherVariant.value } }
    }

    override fun match(value: ParamValue): Boolean {
        if (value !is EnumValue) {
            return false
        }
        return variants.any { it.value == value.value }
    }
}

/**
 * Enumeration variant parameter value. [value] is used as a unique key for the variant.
 */
@Serializable
@SerialName("variant")
data class EnumValue(val value: String) : PrimitiveValue