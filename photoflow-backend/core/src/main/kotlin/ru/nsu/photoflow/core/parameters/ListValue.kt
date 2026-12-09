package ru.nsu.photoflow.core.parameters

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * List parameter type, with a fixed element type.
 */
@Serializable
@SerialName("list")
data class ListType(val elementType: PrimitiveType) : ParamType {
    override fun isSuper(other: ParamType): Boolean {
        if (other !is ListType) {
            return false
        }
        return elementType.isSuper(other.elementType)
    }

    override fun match(value: ParamValue): Boolean {
        if (value !is ListValue) {
            return false
        }
        for (element in value.value) {
            if (!elementType.match(element)) {
                return false
            }
        }
        return true
    }
}

/**
 * List parameter value. Allows multiple elements of types that implement the [PrimitiveType] marker interface.
 */
@Serializable
@SerialName("list")
data class ListValue(val value: List<PrimitiveValue>) : ParamValue {
    constructor(vararg values: PrimitiveValue) : this(values.toList())
    constructor() : this(listOf())
}