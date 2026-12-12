package ru.nsu.photoflow.core.parameters

import kotlinx.serialization.Serializable

/**
 * Represents a block/pipeline parameter type. The types are similar to JSON,
 * although not a strict subset or superset.
 */
@Serializable
sealed interface ParamType {
    /**
     * Checks if the current type is a supertype of the other type,
     * i.e. each value of that type is also a value of the current type.
     */
    fun isSuper(other: ParamType): Boolean

    /**
     * Checks if the value is of the current type.
     */
    fun match(value: ParamValue): Boolean
}

/**
 * Abstract parameter value.
 */
@Serializable
sealed interface ParamValue