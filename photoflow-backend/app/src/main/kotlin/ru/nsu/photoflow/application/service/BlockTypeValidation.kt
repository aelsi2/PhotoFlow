package ru.nsu.photoflow.application.service

import ru.nsu.photoflow.application.exception.InvalidBlockTypeException
import ru.nsu.photoflow.core.artifact_types.ArtifactPattern
import ru.nsu.photoflow.core.artifact_types.ListType
import ru.nsu.photoflow.core.artifact_types.UnionType
import ru.nsu.photoflow.core.parameters.EnumType
import ru.nsu.photoflow.core.signature.BlockSignature

private fun validateKeys(keys: List<String>) {
    if (keys.any(String::isBlank) || keys.distinct().size != keys.size) {
        throw InvalidBlockTypeException("Keys must be nonblank and unique")
    }
}

private fun validatePattern(pattern: ArtifactPattern) {
    when (pattern) {
        is ListType -> validatePattern(pattern.element)
        is UnionType -> {
            if (pattern.types.isEmpty()) throw InvalidBlockTypeException("Empty type union")
            pattern.types.forEach(::validatePattern)
        }
        else -> Unit
    }
}

internal fun BlockSignature.validateDefinition() {
    validateKeys(inputs.map { it.key } + outputs.map { it.key })
    validateKeys(params.map { it.key })
    for (input in inputs) {
        val filter = input.constraint
        validatePattern(filter.pattern)
        if (filter.requiredTags.any { it in filter.prohibitedTags }) {
            throw InvalidBlockTypeException("Contradictory tags for ${input.key}")
        }
    }
    outputs.forEach { validatePattern(it.type.pattern) }
    validateParameters()
}

private fun BlockSignature.validateParameters() {
    for (param in params) {
        val type = param.type
        if (type is EnumType) {
            if (type.variants.isEmpty()) throw InvalidBlockTypeException("No variants for ${param.key}")
            validateKeys(type.variants.map { it.key })
        }
        if (param.defaultValue?.let { !type.match(it) } == true) {
            throw InvalidBlockTypeException("Invalid default for ${param.key}")
        }
    }
}
