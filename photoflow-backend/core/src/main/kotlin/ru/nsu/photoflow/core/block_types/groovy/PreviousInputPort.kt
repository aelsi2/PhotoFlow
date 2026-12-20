package ru.nsu.photoflow.core.block_types.groovy

import ru.nsu.photoflow.core.artifact_types.ArtifactPattern
import ru.nsu.photoflow.core.signature.InputPortDefinition
import ru.nsu.photoflow.core.signature.OutputType

data class PreviousInputPort(
    val type: ArtifactPattern,
    val tags: Set<String>,
    val isConnected: Boolean,
) {
    companion object {
        fun fromOutputType(outputType: OutputType) = PreviousInputPort(
            type = outputType.pattern,
            tags = outputType.tags.map { it.name }.toSet(),
            isConnected = true
        )

        fun fromDefinition(definition: InputPortDefinition) = PreviousInputPort(
            type = definition.constraint.pattern,
            tags = setOf(),
            isConnected = false
        )
    }
}

