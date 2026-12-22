package ru.nsu.photoflow.solver

data class OptionRef(
    val segmentIndex: Int,
    val alternativeIndex: Int,
    val option: ChoiceOption,
)

data class SolverPlan(
    val start: State,
    val segments: List<SegmentAlternatives>,
    val options: Map<Int, OptionRef>,
    val goal: SearchGoal,
    val source: SourceSelection,
)

internal fun SolverPlan.resolveMoves(selected: List<ChoiceOption>): MoveSequence {
    val chosenBySegment =
        selected.associate { option ->
            val ref = requireNotNull(options[option.id]) { "Unknown pipeline option" }
            require(ref.option === option) { "Option belongs to another plan" }
            ref.segmentIndex to ref.alternativeIndex
        }
    val requiredSegments = segments.indices.filterTo(mutableSetOf()) { segments[it].size > 1 }
    require(chosenBySegment.size == selected.size && chosenBySegment.keys == requiredSegments) {
        "Select exactly one option for each pipeline choice"
    }
    return segments.flatMapIndexed { segmentIndex, alternatives ->
        alternatives[chosenBySegment[segmentIndex] ?: 0]
    }
}
