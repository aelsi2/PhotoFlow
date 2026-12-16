package ru.nsu.photoflow.core.parameters

import kotlinx.serialization.Serializable

/**
 * A set of parameter values.
 */
@Serializable
@JvmInline
value class ParamValueSet(private val map: MutableMap<String, ParamValue>) : MutableMap<String, ParamValue> by map {
    constructor(map: Map<String, ParamValue>) : this(HashMap<String, ParamValue>(map))
    constructor(vararg pairs: Pair<String, ParamValue>) : this(HashMap<String, ParamValue>().apply {
        putAll(pairs)
    })

    constructor() : this(HashMap())

    operator fun plus(map: Map<String, ParamValue>) = ParamValueSet(this.map + map)

    /**
     * Finds all parameters with [ParamBinding] values, and tries to
     * replace these values with the values from the [from] set
     * using the keys stored in [ParamBinding.targetKey].
     */
    fun resolveBindings(from: ParamValueSet): Boolean {
        val newMap = this.mapValues { (_, value) ->
            when (value) {
                is ParamBinding if from[value.targetKey] != null -> from[value.targetKey]!!
                else -> value
            }
        }
        clear()
        putAll(newMap)
        return this.values.none { it is ParamBinding }
    }
}