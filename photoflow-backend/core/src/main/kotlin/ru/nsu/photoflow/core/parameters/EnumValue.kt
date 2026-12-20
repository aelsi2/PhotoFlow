package ru.nsu.photoflow.core.parameters

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import ru.nsu.photoflow.core.HasKey
import ru.nsu.photoflow.core.KeyedList

/**
 * Enumeration parameter type, with a fixed set of possible values.
 */
@Serializable
@SerialName("enum")
data class EnumType(val variants: KeyedList<String, EnumVariantInfo>) : PrimitiveType {
    constructor(variants: List<EnumVariantInfo>) : this(KeyedList(variants))
    constructor(vararg variants: EnumVariantInfo) : this(variants.toList())
    constructor() : this(KeyedList<String, EnumVariantInfo>())

    fun get(key: CharSequence): EnumValue? = if (key in variants.byKey) EnumValue(key.toString()) else null

    override fun sup(other: ParamType): Boolean = when (other) {
        is EnumType -> other.variants.all { otherVariant -> variants.byKey.containsKey(otherVariant.key) }
        else -> false
    }

    override fun match(value: ParamValue): Boolean = when (value) {
        is EnumValue -> variants.byKey.containsKey(value.value)
        else -> false
    }
}

/**
 * Information about an enum variant stored in a [EnumType].
 */
@Serializable
data class EnumVariantInfo(override val key: String, val label: String) : HasKey<String> {
    constructor(key: String) : this(key, key)

    /**
     * Converts the [EnumVariantInfo] object to an enum value.
     */
    fun toValue() = EnumValue(key)

    companion object {
        /**
         * Creates a [EnumVariantInfo] object from a [EnumValue] with the name equal to the key.
         */
        fun from(enumValue: EnumValue) = EnumVariantInfo(enumValue.value, enumValue.value)
    }
}

/**
 * Enumeration variant parameter value. [value] is used as a unique key for the variant.
 */
@Serializable
@SerialName("variant")
data class EnumValue(val value: String) : PrimitiveValue