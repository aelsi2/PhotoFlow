package ru.nsu.photoflow.core.parameters

import kotlinx.serialization.Serializable
import java.io.File
import java.nio.file.Path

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
    infix fun sup(other: ParamType): Boolean

    /**
     * Checks if the current type is a subtype of the other type,
     * i.e. each value of this type is also a value of the other type
     */
    infix fun sub(other: ParamType) = other sup this

    /**
     * Inverse of [sup].
     */
    infix fun notSup(other: ParamType) = !(this sup other)

    /**
     * Inverse of [sub].
     */
    infix fun notSub(other: ParamType) = !(this sub other)

    /**
     * Checks if the value is of the current type.
     */
    fun match(value: ParamValue): Boolean
}

/**
 * Abstract parameter value.
 */
@Serializable
sealed interface ParamValue {
    companion object {
        fun fromRaw(primitive: Any): ParamValue? = when (primitive) {
            is ULong -> NumberValue(primitive.toDouble())
            is UInt -> NumberValue(primitive.toDouble())
            is UShort -> NumberValue(primitive.toDouble())
            is UByte -> NumberValue(primitive.toDouble())
            is Number -> NumberValue(primitive.toDouble())
            is Boolean -> BoolValue(primitive)
            is CharSequence -> StringValue(primitive.toString())
            is Path -> FilePathValue(primitive.toString())
            is File -> FilePathValue(primitive.toString())
            is EnumValue -> primitive
            is ParamBinding -> primitive
            is List<*> -> ListValue(primitive.map {
                val element = it?.let(::fromRaw) as? PrimitiveValue
                requireNotNull(element) { "List element must be a primitive value" }
            })

            else -> error("Invalid parameter value")
        }

        fun ParamValue.toRaw(): Any = when (this) {
            is ListValue -> value.map { it.toRaw() }
            is ParamBinding -> this
            is BoolValue -> value
            is EnumValue -> this
            is FilePathValue -> value
            is NumberValue -> value
            is StringValue -> value
        }
    }
}