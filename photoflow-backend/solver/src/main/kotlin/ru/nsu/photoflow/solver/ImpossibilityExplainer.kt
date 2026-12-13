package ru.nsu.photoflow.solver

internal object ImpossibilityExplainer {
    fun explain(
        start: State,
        goal: SearchGoal,
        reachable: Set<State>,
    ): String {
        val (outputType, outputTags) = goal
        val producedTags = reachable.flatMapTo(mutableSetOf()) { it.tags }
        val missingTags = outputTags - producedTags

        val typeReached = reachable.any { outputType == it.pattern && it.depth == 0 }
        val typeName = TypeFormatting.formatPattern(outputType)

        val inputDesc = TypeFormatting.formatState(start)
        val outputDesc = TypeFormatting.formatGoal(outputType, outputTags)

        return when {
            missingTags.isNotEmpty() -> {
                "Cannot obtain $outputDesc from $inputDesc: no known block produces tag(s) " +
                    missingTags.joinToString(", ", transform = TypeFormatting::formatTag) + "."
            }

            !typeReached -> {
                "Cannot obtain type $typeName from $inputDesc with known blocks."
            }

            else -> {
                "Type $typeName is reachable from $inputDesc, but not with the required tags " +
                    outputTags.joinToString(", ", transform = TypeFormatting::formatTag) + "."
            }
        }
    }
}
