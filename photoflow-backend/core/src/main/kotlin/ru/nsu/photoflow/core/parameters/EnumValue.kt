package ru.nsu.photoflow.core.parameters

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Enumeration parameter type, with a fixed set of possible values.
 * [labels] is a map from [EnumValue.key] values to human-readable variant labels.
 */
@Serializable
@SerialName("enum")
data class EnumType(val variants: Set<EnumValue>, val labels: Map<String, String>) : PrimitiveType {
    constructor(variants: Set<EnumValue>) : this(variants, variants.associate { Pair(it.key, it.key) })

    override fun isSuper(other: ParamType): Boolean {
        if (other !is EnumType) {
            return false
        }
        return other.variants.all { otherVariant -> variants.any { it.key == otherVariant.key } }
    }

    override fun match(value: ParamValue): Boolean {
        if (value !is EnumValue) {
            return false
        }
        return variants.any { it.key == value.key }
    }
}

/**
 * Enumeration variant parameter value. [key] is used as a unique key for the variant.
 */
@Serializable
@SerialName("variant")
data class EnumValue(val key: String) : PrimitiveValue