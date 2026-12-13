package ru.nsu.photoflow.solver

import ru.nsu.photoflow.core.KeyedList
import ru.nsu.photoflow.core.artifact_types.ArtifactPattern
import ru.nsu.photoflow.core.artifact_types.FileType
import ru.nsu.photoflow.core.block_types.BlockTypeId
import ru.nsu.photoflow.core.parameters.FilePathType
import ru.nsu.photoflow.core.parameters.ParamBinding
import ru.nsu.photoflow.core.parameters.ParamValue
import ru.nsu.photoflow.core.pipeline.Block
import ru.nsu.photoflow.core.pipeline.BlockPosition
import ru.nsu.photoflow.core.pipeline.Connection
import ru.nsu.photoflow.core.pipeline.Pipeline
import ru.nsu.photoflow.core.pipeline.PipelineData
import ru.nsu.photoflow.core.pipeline.PipelineKey
import ru.nsu.photoflow.core.signature.ParamDefinition
import ru.nsu.photoflow.core.signature.ParamSchema
import ru.nsu.photoflow.core.signature.TypeTag

data class RootSelection(
    val id: BlockTypeId,
    val port: String,
    val params: Map<String, ParamValue>,
    val pipelineParams: List<ParamDefinition>,
    val tags: Set<TypeTag>,
)

internal class PipelineAssembler(
    catalog: List<CatalogBlock>,
    private val generator: MoveGenerator,
) {
    private val roots = catalog.filter { it.signature().isRoot }.sortedBy { it.id != BuiltinIds.IMPORT }

    fun resolveRoot(
        pattern: ArtifactPattern,
        budget: SearchBudget,
    ): RootSelection? {
        search@ for (type in roots) {
            for (params in EnumAssignments.all(type.signature().params)) {
                if (!budget.tryStep()) break@search
                rootFor(type, pattern, params)?.let { return it }
            }
        }
        return null
    }

    private fun rootFor(
        type: CatalogBlock,
        pattern: ArtifactPattern,
        params: Map<String, ParamValue>,
    ): RootSelection? {
        val signature = type.signature(1u, paramValueSetOf(params), emptyMap())
        val eligible = signature.isRoot && signature.inputs.none { it.required } && signature.params.accepts(params)
        if (!eligible) return null
        val output =
            signature.outputs.firstOrNull {
                it.type.scope.depth == 0 && it.type.pattern.isSuper(pattern)
            }
        val paths = pathParams(signature.params, pattern)
        return if (output == null || paths == null) {
            null
        } else {
            val bindings = paths.associate { it.key to ParamBinding(it.key) }
            RootSelection(type.id, output.key, params + bindings, paths, output.type.tags.toSet())
        }
    }

    private fun pathParams(
        schema: ParamSchema,
        pattern: ArtifactPattern,
    ): List<ParamDefinition>? {
        return schema.mapNotNull { def ->
            val path = def.type as? FilePathType ?: return@mapNotNull null
            if (!def.bindable) return@mapNotNull null
            val input = if (pattern is FileType) FilePathType(listOf(pattern)) else path
            if (!path.isSuper(input)) return null
            ParamDefinition(def.key, def.label, input, defaultValue = null, bindable = false)
        }
    }

    fun assemble(
        plan: SolverPlan,
        chain: MoveSequence,
    ): Pipeline {
        val root = plan.root
        val type = requireNotNull(roots.find { it.id == root.id }) { "Missing root: ${root.id}" }
        val params = root.params.filterValues { it !is ParamBinding }
        require(rootFor(type, plan.start.pattern, params) == root) { "Root signature changed" }
        require(plan.start.depth == 0 && plan.start.tags.containsAll(root.tags)) { "Invalid start state" }
        val blocks = mutableListOf(blockAt(1u, root.id, root.params, 0))
        val connections = linkedSetOf<Connection>()
        var value = plan.start.toOutputType()
        var output = root.port
        for (move in chain) {
            val previous = blocks.last().id
            val id = previous + 1u
            value = generator.replay(move, value, id)
            blocks += blockAt(id, move.typeId, move.params, blocks.size)
            connections += Connection(previous, id, output, move.portTo)
            output = move.portFrom
        }
        require(plan.goal.isReached(State(value.pattern, value.tags, value.scope.depth))) { "Pipeline misses goal" }
        return Pipeline(
            key = PipelineKey(0u, 0u),
            data =
                PipelineData(
                    name = "",
                    directory = null,
                    params = ParamSchema(root.pipelineParams),
                    blocks = KeyedList(blocks),
                    connections = connections,
                ),
        )
    }

    private fun blockAt(
        id: UInt,
        typeId: BlockTypeId,
        params: Map<String, ParamValue>,
        column: Int,
    ): Block =
        Block(
            id = id,
            position = BlockPosition(column * AUTO_LAYOUT_STEP_X, 0.0),
            typeId = typeId,
            params = paramValueSetOf(params),
        )

    private companion object {
        const val AUTO_LAYOUT_STEP_X = 220.0
    }
}
