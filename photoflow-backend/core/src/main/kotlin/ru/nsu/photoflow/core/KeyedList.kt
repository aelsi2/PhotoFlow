package ru.nsu.photoflow.core

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

interface HasKey<out K> {
    val key: K
}

/**
 * List of elements with unique keys. Allows access by element keys as well as indices.
 */
@Serializable(with = KeyedList.Serializer::class)
@Suppress("JavaDefaultMethodsNotOverriddenByDelegation")
data class KeyedList<K, V : HasKey<K>>(private val items: List<V>) : List<V> by items {
    constructor(vararg elements: V) : this(elements.toList())
    constructor() : this(listOf())

    init {
        require(items.distinctBy { it.key }.size == items.size) {
            "Items in a KeyedList must have unique keys"
        }
    }

    /**
     * Gives access to the elements by their keys.
     */
    @Transient
    val byKey: Map<K, V> by lazy {
        items.associateBy { it.key }
    }

    /**
     * Custom serializer implementation for the collection.
     * Serializes the collection like a regular list.
     */
    class Serializer<K, V : HasKey<K>>(
        keySerializer: KSerializer<K>,
        valueSerializer: KSerializer<V>
    ) : KSerializer<KeyedList<K, V>> {
        private val listSerializer = ListSerializer(valueSerializer)

        override val descriptor: SerialDescriptor
            get() = listSerializer.descriptor

        override fun serialize(
            encoder: Encoder,
            value: KeyedList<K, V>
        ) = listSerializer.serialize(encoder, value)

        override fun deserialize(
            decoder: Decoder
        ): KeyedList<K, V> = KeyedList(listSerializer.deserialize(decoder))
    }
}