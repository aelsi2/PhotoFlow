package ru.nsu.photoflow.solver

data class ChoiceOption(
    val id: Int,
    val description: String,
)

data class SolverChoice(
    val description: String,
    val options: List<ChoiceOption>,
)
