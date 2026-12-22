package ru.nsu.photoflow.solver

import ru.nsu.photoflow.core.artifact_types.ArtifactPattern
import ru.nsu.photoflow.core.block_types.BlockTypeId
import ru.nsu.photoflow.core.pipeline.Pipeline
import ru.nsu.photoflow.core.signature.TypeTag

class PipelineSolver(
    catalog: List<CatalogBlock>,
    groupSplitId: BlockTypeId = BuiltinIds.SPLIT,
    groupCollectId: BlockTypeId = BuiltinIds.COLLECT,
    maxDepth: Int = DEFAULT_MAX_DEPTH,
    maxStates: Int = DEFAULT_MAX_STATES,
    maxLen: Int = DEFAULT_MAX_LEN,
    maxChains: Int = DEFAULT_MAX_CHAINS,
    maxExpansions: Int = SearchLimits.DEFAULT_MAX_EXPANSIONS,
    maxChecks: Int = SearchLimits.DEFAULT_MAX_CHECKS,
) {
    companion object {
        const val DEFAULT_MAX_DEPTH = SearchLimits.DEFAULT_MAX_DEPTH
        const val DEFAULT_MAX_STATES = SearchLimits.DEFAULT_MAX_STATES
        const val DEFAULT_MAX_LEN = SearchLimits.DEFAULT_MAX_LEN
        const val DEFAULT_MAX_CHAINS = SearchLimits.DEFAULT_MAX_CHAINS
    }

    init {
        require(groupSplitId != groupCollectId) { "Split and Collect must have different IDs" }
    }

    private val blocks =
        catalog.sortedWith(
            compareBy<CatalogBlock> { it.id is BlockTypeId.User }
                .thenBy { (it.id as? BlockTypeId.Builtin)?.builtinId?.name }
                .thenBy { (it.id as? BlockTypeId.User)?.id },
        )
    private val limits =
        SearchLimits(
            maxDepth = maxDepth,
            maxStates = maxStates,
            maxLen = maxLen,
            maxChains = maxChains,
            maxExpansions = maxExpansions,
            maxChecks = maxChecks,
        )
    private val generator = MoveGenerator(blocks, groupSplitId, groupCollectId)
    private val assembler = PipelineAssembler(blocks, generator)
    private val explorer = GraphExplorer(generator, limits)

    fun findPipelines(
        inputType: ArtifactPattern,
        outputType: ArtifactPattern,
        outputTags: Set<TypeTag>,
        inputTags: Set<TypeTag> = emptySet(),
        isCancelled: () -> Boolean = { false },
    ): FindPipelinesResult {
        val budget = SearchBudget(limits.maxChecks, isCancelled)
        budget.checkCancellation()
        val goal = SearchGoal(outputType, outputTags.toSet())
        val source = assembler.resolveSource(inputType, budget)
        if (source == null) {
            val input = State(inputType, inputTags, depth = 0)
            return if (budget.exhausted) {
                FindPipelinesResult.Truncated("Source search exceeded maxChecks")
            } else {
                FindPipelinesResult.Impossible(missingSourceReason(input, outputType, outputTags))
            }
        }
        val start = State(inputType, inputTags + source.tags, depth = 0)
        val result = explorer.search(start, goal, budget)
        budget.checkCancellation()
        val response =
            when {
                result.chains.isNotEmpty() -> success(start, goal, source, result)
                result.truncated -> FindPipelinesResult.Truncated("Search limit reached before finding a pipeline.")
                else -> FindPipelinesResult.Impossible(ImpossibilityExplainer.explain(start, goal, result.states))
            }
        budget.checkCancellation()
        return response
    }

    private fun success(
        start: State,
        goal: SearchGoal,
        source: SourceSelection,
        result: SearchResult,
    ): FindPipelinesResult.Success {
        val segments = ChainAnalyzer.segments(result.chains, start)
        val built = ChainAnalyzer.buildChoices(segments)
        return FindPipelinesResult.Success(
            choices = built.choices,
            plan = SolverPlan(start, segments, built.optionIndex, goal, source),
            truncated = result.truncated,
        )
    }

    fun createPipeline(
        plan: SolverPlan,
        selected: List<ChoiceOption>,
    ): Pipeline = assembler.assemble(plan, plan.resolveMoves(selected))

    private fun missingSourceReason(
        start: State,
        outputType: ArtifactPattern,
        outputTags: Set<TypeTag>,
    ): String =
        "Cannot transform ${TypeFormatting.formatState(start)} into " +
            "${TypeFormatting.formatGoal(outputType, outputTags)}: no compatible source in catalog."
}
