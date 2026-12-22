package ru.nsu.photoflow.core.parameters

import kotlinx.serialization.Serializable
import ru.nsu.photoflow.core.signature.ParamSchema

/**
 * A set of parameter values.
 */
@Serializable
@JvmInline
value class ParamValueSet(private val map: MutableMap<String, ParamValue>) : MutableMap<String, ParamValue> by map {
    constructor(vararg pairs: Pair<String, ParamValue>) : this(HashMap<String, ParamValue>().apply {
        putAll(pairs)
    })

    constructor() : this(HashMap())

    operator fun plus(map: Map<String, ParamValue>) = ParamValueSet(HashMap(this.map + map))

    fun clone() = ParamValueSet(HashMap(map))

    /**
     * Finds all parameters with [ParamBinding] values, and tries to
     * replace these values with the values from the [from] set
     * using the keys stored in [ParamBinding.targetKey].
     */
    fun resolveBindings(from: ParamValueSet): ParamValueSet {
        val thisResolved = clone()
        for ((key, value) in this.entries) {
            if (value is ParamBinding) {
                val bindingValue = from[value.targetKey]
                if (bindingValue != null) {
                    thisResolved[key] = bindingValue
                }
            }
        }
        return thisResolved
    }

    /**
     * Replaces missing values with default values, if they are present.
     */
    fun withDefaults(schema: ParamSchema): ParamValueSet {
        val thisWithDefaults = clone()
        for ((key, _, _, defaultValue) in schema) {
            if (thisWithDefaults[key] == null && defaultValue != null) {
                thisWithDefaults[key] = defaultValue
            }
        }
        return thisWithDefaults
    }
}