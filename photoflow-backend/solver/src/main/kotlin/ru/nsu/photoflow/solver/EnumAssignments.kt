package ru.nsu.photoflow.solver

import ru.nsu.photoflow.core.parameters.EnumType
import ru.nsu.photoflow.core.parameters.ParamValue
import ru.nsu.photoflow.core.signature.ParamSchema

internal object EnumAssignments {
    fun all(params: ParamSchema): Sequence<Map<String, ParamValue>> {
        val fields =
            params.mapNotNull { def ->
                val type = def.type as? EnumType ?: return@mapNotNull null
                require(type.variants.isNotEmpty()) { "Empty enum: ${def.key}" }
                def.key to type.variants.sortedBy { it.key }.map { it.toValue() }
            }
        if (fields.isEmpty()) return sequenceOf(emptyMap())

        return sequence {
            val indices = IntArray(fields.size)
            while (true) {
                yield(fields.indices.associate { i -> fields[i].first to fields[i].second[indices[i]] })
                var i = fields.lastIndex
                while (i >= 0 && ++indices[i] == fields[i].second.size) {
                    indices[i] = 0
                    i--
                }
                if (i < 0) break
            }
        }
    }
}
