package ru.nsu.photoflow.core.parameters

import kotlinx.serialization.Serializable

/**
 * A set of parameter values.
 */
@Serializable
@JvmInline
value class ParamValueSet(private val map: HashMap<String, ParamValue>) : MutableMap<String, ParamValue> by map {
    constructor() : this(HashMap())
    constructor(vararg pairs: Pair<String, ParamValue>) : this(HashMap()) {
        map.putAll(pairs)
    }

    /**
     * Finds all parameters with [ParamBinding] values, and tries to
     * replace these values with the values from the [from] set
     * using the keys stored in [ParamBinding.paramName].
     */
    fun resolveBindings(from: ParamValueSet): Boolean {
        val newMap = this.mapValues { (key, value) ->
            if (from.containsKey(key)) {
                from[key] ?: value
            } else {
                value
            }
        }
        clear()
        putAll(newMap)
        return this.values.none { it is ParamBinding }
    }
}