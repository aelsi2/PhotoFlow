package ru.nsu.photoflow.solver

data class Transition(
    val move: Move,
    val state: State,
)

typealias Chain = List<Transition>

typealias MoveSequence = List<Move>

typealias SegmentAlternatives = List<MoveSequence>
