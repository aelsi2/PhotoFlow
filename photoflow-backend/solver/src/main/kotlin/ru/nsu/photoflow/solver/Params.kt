package ru.nsu.photoflow.solver

import ru.nsu.photoflow.core.parameters.ParamValue
import ru.nsu.photoflow.core.parameters.ParamValueSet
import ru.nsu.photoflow.core.signature.ParamSchema

internal fun paramValueSetOf(params: Map<String, ParamValue>): ParamValueSet = ParamValueSet().apply { putAll(params) }

internal fun ParamSchema.accepts(params: Map<String, ParamValue>): Boolean =
    params.all { (key, value) -> byKey[key]?.type?.match(value) == true }
