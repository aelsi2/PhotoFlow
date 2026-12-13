package ru.nsu.photoflow.application.service

import ru.nsu.photoflow.application.exception.InvalidPipelineException
import ru.nsu.photoflow.core.pipeline.Connection
import ru.nsu.photoflow.core.pipeline.PipelineData
import ru.nsu.photoflow.core.signature.BlockSignature
import ru.nsu.photoflow.core.signature.OutputType

class PipelineValidator(
    private val types: BlockTypeService,
) {
    fun validate(data: PipelineData) {
        val incoming = data.connections.groupBy { it.toId }
        val outgoing = data.connections.groupBy { it.fromId }
        val remaining = data.blocks.associate { it.id to incoming[it.id].orEmpty().size }.toMutableMap()
        val ready = ArrayDeque(remaining.filterValues { it == 0 }.keys)
        val signatures = mutableMapOf<UInt, BlockSignature>()
        while (ready.isNotEmpty()) {
            val id = ready.removeFirst()
            val block = data.blocks.byKey.getValue(id)
            val inputs = resolveInputs(incoming[id].orEmpty(), signatures)
            val signature = types.infer(block.typeId, id, block.params, inputs)
            validateInputs(id, signature, inputs)
            signatures[id] = signature
            for (edge in outgoing[id].orEmpty()) {
                val count = remaining[edge.toId] ?: throw InvalidPipelineException("Unknown block ${edge.toId}")
                remaining[edge.toId] = count - 1
                if (count == 1) ready.addLast(edge.toId)
            }
        }
        if (signatures.size != data.blocks.size || incoming.keys.any { it !in remaining }) {
            throw InvalidPipelineException("Cycle or missing block in pipeline")
        }
    }

    private fun resolveInputs(
        edges: List<Connection>,
        signatures: Map<UInt, BlockSignature>,
    ): Map<String, OutputType> {
        val inputs = mutableMapOf<String, OutputType>()
        for (edge in edges) {
            val output =
                signatures.getValue(edge.fromId).outputs.byKey[edge.fromPort]
                    ?: throw InvalidPipelineException("Unknown output ${edge.fromId}.${edge.fromPort}")
            if (inputs.put(edge.toPort, output.type) != null) {
                throw InvalidPipelineException("Multiple connections to ${edge.toId}.${edge.toPort}")
            }
        }
        return inputs
    }

    private fun validateInputs(
        id: UInt,
        signature: BlockSignature,
        inputs: Map<String, OutputType>,
    ) {
        val scope = inputs.values.maxByOrNull { it.scope.depth }?.scope
        for ((port, type) in inputs) {
            val constraint =
                signature.inputs.byKey[port]?.constraint
                    ?: throw InvalidPipelineException("Unknown input $id.$port")
            val validScope = type.scope.contains(scope) && type.scope.contains(constraint.scope)
            if (!constraint.accepts(type) || !validScope) {
                throw InvalidPipelineException("Incompatible connection to $id.$port")
            }
        }
    }
}
