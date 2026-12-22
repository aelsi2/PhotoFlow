package ru.nsu.photoflow.solver

import ru.nsu.photoflow.core.KeyedList
import ru.nsu.photoflow.core.artifact_types.ArtifactPattern
import ru.nsu.photoflow.core.artifact_types.FileType
import ru.nsu.photoflow.core.block_types.BlockTypeId
import ru.nsu.photoflow.core.block_types.builtin.CastBlockType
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

data class SourceSelection(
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
    private val sources =
        catalog.filter { it.isSource }.sortedBy { it.id != BuiltinIds.IMPORT }

    fun resolveSource(
        pattern: ArtifactPattern,
        budget: SearchBudget,
    ): SourceSelection? {
        search@ for (type in sources) {
            for (params in EnumAssignments.all(type.signature().params)) {
                if (!budget.tryStep()) break@search
                sourceFor(type, pattern, params)?.let { return it }
            }
        }
        return null
    }

    private fun sourceFor(
        type: CatalogBlock,
        pattern: ArtifactPattern,
        params: Map<String, ParamValue>,
    ): SourceSelection? {
        val signature = type.signature(1u, paramValueSetOf(params), emptyMap())
        val eligible = signature.inputs.none { it.required } && signature.params.accepts(params)
        if (!eligible) return null
        val output =
            signature.outputs.firstOrNull {
                it.type.scope.depth == 0 && it.type.pattern.sup(pattern)
            }
        val paths = pathParams(signature.params, pattern)
        return if (output == null || paths == null) {
            null
        } else {
            val bindings = paths.associate { it.key to ParamBinding(it.key) }
            SourceSelection(type.id, output.key, params + bindings, paths, output.type.tags.toSet())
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
            if (!path.sup(input)) return null
            ParamDefinition(def.key, def.label, input, defaultValue = null, bindable = false)
        }
    }

    fun assemble(
        plan: SolverPlan,
        chain: MoveSequence,
    ): Pipeline {
        val source = plan.source
        val type = requireNotNull(sources.find { it.id == source.id }) { "Missing source: ${source.id}" }
        val params = source.params.filterValues { it !is ParamBinding }
        require(sourceFor(type, plan.start.pattern, params) == source) { "Source signature changed" }
        require(plan.start.depth == 0 && plan.start.tags.containsAll(source.tags)) { "Invalid start state" }
        val blocks = mutableListOf(blockAt(1u, source.id, source.params, 0))
        val connections = linkedSetOf<Connection>()
        var value = plan.start.toOutputType()
        var output = source.port
        val parameters = source.pipelineParams.toMutableList()

        fun append(
            typeId: BlockTypeId,
            values: Map<String, ParamValue>,
            port: String,
        ) {
            val previous = blocks.last().id
            blocks += blockAt(previous + 1u, typeId, values, blocks.size)
            connections += Connection(previous, previous + 1u, output, port)
        }

        val input = plan.start.pattern
        if (source.id == BuiltinIds.IMPORT && input is FileType.Builtin && chain.isNotEmpty()) {
            val choice =
                CastBlockType.ENUM_TO_TYPE.entries
                    .single { it.value == input.builtinId }
                    .key
            append(BuiltinIds.CAST, mapOf("type" to choice), "in")
            output = "out"
        }
        for (move in chain) {
            value = generator.replay(move, value, blocks.last().id + 1u)
            append(move.typeId, move.params, move.portTo)
            output = move.portFrom
        }
        require(plan.goal.isReached(State(value.pattern, value.tags, value.scope.depth))) { "Pipeline misses goal" }
        val target = plan.goal.outputType
        if (source.id == BuiltinIds.IMPORT && target is FileType) {
            val filter = FilePathType(listOf(target))
            parameters += ParamDefinition("outputPath", "Output path", filter, bindable = false)
            append(BuiltinIds.EXPORT, mapOf("path" to ParamBinding("outputPath")), "file")
        }
        return Pipeline(
            key = PipelineKey(0u, 0u),
            data =
                PipelineData(
                    name = "",
                    directory = null,
                    params = ParamSchema(parameters),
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
