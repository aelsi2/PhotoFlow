package ru.nsu.photoflow.application.service

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import ru.nsu.photoflow.application.exception.ConflictException
import ru.nsu.photoflow.application.exception.InvalidPipelineException
import ru.nsu.photoflow.application.model.BlockDefinition
import ru.nsu.photoflow.core.artifact_types.ArtifactPattern
import ru.nsu.photoflow.core.artifact_types.FileType
import ru.nsu.photoflow.core.block_types.BlockInputState
import ru.nsu.photoflow.core.block_types.BlockTypeId
import ru.nsu.photoflow.core.block_types.registry.BuiltInBlockTypeRegistry
import ru.nsu.photoflow.core.parameters.FilePathValue
import ru.nsu.photoflow.core.parameters.ParamValueSet
import ru.nsu.photoflow.core.pipeline.Block
import ru.nsu.photoflow.core.pipeline.BlockPosition
import ru.nsu.photoflow.core.pipeline.PipelineData
import ru.nsu.photoflow.core.signature.BlockSignature
import ru.nsu.photoflow.core.signature.ParamSchema
import ru.nsu.photoflow.core.signature.TypeTag
import ru.nsu.photoflow.solver.CatalogBlock
import ru.nsu.photoflow.solver.FindPipelinesResult
import ru.nsu.photoflow.solver.PipelineSolver
import ru.nsu.photoflow.solver.SolverPlan
import java.util.UUID
import java.util.concurrent.TimeUnit

private const val SEARCH_TIMEOUT_MS = 10000L
private const val MAX_PLANS = 64
private val lifetime = TimeUnit.MINUTES.toNanos(15)

class PlanNotFoundException : RuntimeException("Plan missing or expired. Repeat the search.")

private data class StoredPlan(
    val plan: SolverPlan,
    val versions: Map<BlockTypeId, Int>,
    val created: Long,
)

class SolverService(
    private val types: BlockTypeService,
    private val inference: ScriptInference,
    private val pipelines: PipelineService,
    private val nanoTime: () -> Long = System::nanoTime,
) {
    private val plans = linkedMapOf<String, StoredPlan>()

    suspend fun find(
        input: ArtifactPattern,
        output: ArtifactPattern,
        tags: Set<TypeTag>,
    ): Pair<String?, FindPipelinesResult> =
        withContext(Dispatchers.Default) {
            if (tags.any { it.name.isBlank() }) throw InvalidPipelineException("Empty output tag")
            if (input !is FileType.Builtin || output !is FileType) {
                return@withContext null to
                    FindPipelinesResult.Impossible(
                        "Import requires one built-in file type and Export requires one file.",
                    )
            }
            val catalog = types.getAll()
            val result =
                withTimeoutOrNull(SEARCH_TIMEOUT_MS) {
                    val solver = solver(catalog)
                    solver.findPipelines(input, output, tags) {
                        ensureActive()
                        false
                    }
                } ?: FindPipelinesResult.Truncated("Search timed out")
            val id =
                if (result is FindPipelinesResult.Success) {
                    remember(StoredPlan(result.plan, catalog.associate { it.id to it.version }, nanoTime()))
                } else {
                    null
                }
            id to result
        }

    @Synchronized
    private fun remember(plan: StoredPlan): String {
        if (plans.size >= MAX_PLANS) plans.remove(plans.keys.first())
        return UUID.randomUUID().toString().also { plans[it] = plan }
    }

    @Synchronized
    private fun lookup(id: String): StoredPlan {
        val stored = plans[id] ?: throw PlanNotFoundException()
        if (nanoTime() - stored.created >= lifetime) {
            plans.remove(id)
            throw PlanNotFoundException()
        }
        return stored
    }

    suspend fun build(
        id: String,
        options: List<Int>,
        inputPath: String?,
    ): PipelineData =
        withContext(Dispatchers.Default) {
            val stored = lookup(id)
            val catalog = types.getAll()
            if (stored.versions != catalog.associate { it.id to it.version }) {
                throw ConflictException("Block types changed. Repeat the search.")
            }
            val selected =
                options.map {
                    stored.plan.options[it]?.option ?: throw InvalidPipelineException("Unknown option")
                }
            val data =
                try {
                    solver(catalog).createPipeline(stored.plan, selected).data
                } catch (e: IllegalArgumentException) {
                    throw InvalidPipelineException(e.message ?: "Invalid selection", e)
                }
            val draft = if (inputPath == null) data else data.withInput(inputPath)
            pipelines.validateGraph(draft)
            draft
        }

    private fun PipelineData.withInput(path: String): PipelineData {
        val value = FilePathValue(path)
        val parameter = params.byKey.getValue("path")
        if ('\u0000' in path || !parameter.type.match(value)) {
            throw InvalidPipelineException("Input path does not match the selected type")
        }
        return copy(params = ParamSchema(params.map { if (it == parameter) it.copy(defaultValue = value) else it }))
    }

    private fun solver(catalog: List<BlockDefinition<BlockTypeId>>): PipelineSolver =
        PipelineSolver(catalog.map { SolverBlock(it, inference) })
}

private class SolverBlock(
    private val definition: BlockDefinition<BlockTypeId>,
    private val inference: ScriptInference,
) : CatalogBlock {
    override val id = definition.id

    override fun getSignature() = definition.signature

    private val initial = mutableMapOf<Pair<UInt, ParamValueSet>, BlockSignature>()

    override fun getSignature(
        blockId: UInt,
        params: ParamValueSet,
        inputs: BlockInputState,
    ): BlockSignature {
        val script = definition.script
        return when {
            script == null -> {
                val block = Block(blockId, BlockPosition(0.0, 0.0), id, params)
                BuiltInBlockTypeRegistry.resolve(block, params, inputs)
            }
            inputs.isEmpty() -> initial.getOrPut(blockId to params) { inference.evaluate(script, blockId, params) }
            else -> inference.evaluate(script, blockId, params, inputs)
        }
    }
}
