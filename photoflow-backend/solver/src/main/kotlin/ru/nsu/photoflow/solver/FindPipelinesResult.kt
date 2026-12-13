package ru.nsu.photoflow.solver

sealed class FindPipelinesResult {
    data class Success(
        val choices: List<SolverChoice>,
        val plan: SolverPlan,
        val truncated: Boolean = false,
    ) : FindPipelinesResult()

    data class Impossible(
        val reason: String,
    ) : FindPipelinesResult()

    data class Truncated(
        val reason: String,
    ) : FindPipelinesResult()
}
