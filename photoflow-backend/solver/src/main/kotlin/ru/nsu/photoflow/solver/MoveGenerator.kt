package ru.nsu.photoflow.solver

import ru.nsu.photoflow.core.artifact_types.ListType
import ru.nsu.photoflow.core.block_types.BlockTypeId
import ru.nsu.photoflow.core.parameters.ParamValue
import ru.nsu.photoflow.core.signature.BlockSignature
import ru.nsu.photoflow.core.signature.OutputType

internal class MoveGenerator(
    catalog: List<CatalogBlock>,
    private val groupSplitId: BlockTypeId,
    private val groupCollectId: BlockTypeId,
) {
    private val byId = catalog.associateBy { it.id }

    init {
        require(byId.size == catalog.size) { "Duplicate block type ID" }
    }

    private val candidates =
        catalog.mapNotNull { type ->
            val signature = type.signature()
            if (type.isSource || signature.isRoot) return@mapNotNull null
            type to EnumAssignments.all(signature.params)
        }

    fun transitionsFrom(
        state: State,
        budget: SearchBudget,
    ): Sequence<Transition> =
        sequence {
            val input = state.toOutputType()
            val id = (state.depth + 1).toUInt()
            for ((type, assignments) in candidates) {
                if (!canApply(type.id, input)) continue
                for (params in assignments) {
                    if (!budget.tryStep()) return@sequence
                    for ((move, output) in outputsFor(type, params, input, id)) {
                        if (!budget.tryStep()) return@sequence
                        val next = State(output.pattern, output.tags.toSet(), output.scope.depth)
                        if (state != next) yield(Transition(move, next))
                    }
                }
            }
        }

    fun replay(
        move: Move,
        input: OutputType,
        id: UInt,
    ): OutputType {
        val type = requireNotNull(byId[move.typeId]) { "Unknown block type: ${move.typeId}" }
        require(canApply(move.typeId, input)) { "Invalid group operation at block $id" }
        val output = outputsFor(type, move.params, input, id).firstOrNull { it.first == move }
        return requireNotNull(output?.second) {
            "Incompatible block or port at block $id: ${move.describe()}"
        }
    }

    private fun canApply(
        id: BlockTypeId,
        input: OutputType,
    ): Boolean =
        when (id) {
            BuiltinIds.CAST -> false
            groupSplitId -> input.pattern is ListType
            groupCollectId -> input.scope.depth > 0
            else -> true
        }

    private fun BlockSignature.inputPort(
        input: OutputType,
        values: Map<String, ParamValue>,
    ): String? {
        val port = inputs.singleOrNull { it.required } ?: return null
        return port.key.takeIf {
            !isRoot &&
                params.accepts(values) &&
                params.all { it.defaultValue != null || it.key in values } &&
                port.constraint.accepts(input)
        }
    }

    private fun validOutput(
        kind: MoveKind,
        input: OutputType,
        output: OutputType,
        id: UInt,
    ): Boolean =
        when (kind) {
            MoveKind.SPLIT -> {
                val group = input.pattern as? ListType
                group != null && output == OutputType(group.element, input.tags, input.scope.push(id))
            }
            MoveKind.COLLECT ->
                input.scope.depth > 0 && output == OutputType(ListType(input.pattern), input.tags, input.scope.pop())
            MoveKind.BLOCK -> output.scope == input.scope
        }

    private fun CatalogBlock.resolvedSignature(
        id: UInt,
        params: Map<String, ParamValue>,
        inputs: Map<String, OutputType>,
    ): BlockSignature {
        val values = paramValueSetOf(params)
        val initial = signature(id, values, inputs)
        val effective = values.withDefaults(initial.params)
        return if (effective == values) initial else signature(id, effective, inputs)
    }

    private fun outputsFor(
        type: CatalogBlock,
        params: Map<String, ParamValue>,
        input: OutputType,
        id: UInt,
    ): Sequence<Pair<Move, OutputType>> {
        val kind =
            when (type.id) {
                groupSplitId -> MoveKind.SPLIT
                groupCollectId -> MoveKind.COLLECT
                else -> MoveKind.BLOCK
            }
        val initial = type.resolvedSignature(id, params, emptyMap())
        val port = initial.inputPort(input, params) ?: return emptySequence()
        val applied = type.resolvedSignature(id, params, mapOf(port to input))
        return if (applied.inputPort(input, params) != port) {
            emptySequence()
        } else {
            applied.outputs
                .asSequence()
                .filter { validOutput(kind, input, it.type, id) }
                .map { output -> Move(kind, type.id, applied.name, params, output.key, port) to output.type }
        }
    }
}
