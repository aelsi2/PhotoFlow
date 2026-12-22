package ru.nsu.photoflow.solver

internal data class ChoicesBuild(
    val choices: List<SolverChoice>,
    val optionIndex: Map<Int, OptionRef>,
)

internal object ChainAnalyzer {
    fun segments(
        chains: List<Chain>,
        start: State,
    ): List<SegmentAlternatives> {
        if (chains.size == 1) return chains.single().map { listOf(listOf(it.move)) }
        return factorize(chains, start) ?: listOf(chains.map { chain -> chain.map(Transition::move) })
    }

    private fun factorize(
        chains: List<Chain>,
        start: State,
    ): List<SegmentAlternatives>? {
        val stateSequences = chains.map { chain -> listOf(start) + chain.map(Transition::state) }
        val commonOrder = commonStateOrder(stateSequences) ?: return null
        val segments =
            commonOrder.zipWithNext { from, to ->
                alternativesBetween(chains, stateSequences, from, to)
            }
        var combinations = 1L
        for (segment in segments) {
            combinations *= segment.size
            if (combinations > chains.size) break
        }
        return segments.takeIf { combinations == chains.size.toLong() }
    }

    private fun commonStateOrder(stateSequences: List<List<State>>): List<State>? {
        if (stateSequences.map { it.last() }.distinct().size > 1) return null
        val commonStates = stateSequences.map { it.toSet() }.reduce(Set<State>::intersect)
        val commonOrder = stateSequences.first().filter { it in commonStates }
        val orderConsistent =
            stateSequences.all { sequence ->
                sequence.filter { it in commonStates } == commonOrder
            }
        return commonOrder.takeIf { orderConsistent }
    }

    private fun alternativesBetween(
        chains: List<Chain>,
        stateSequences: List<List<State>>,
        from: State,
        to: State,
    ): SegmentAlternatives =
        chains
            .zip(stateSequences)
            .map { (chain, sequence) ->
                chain.subList(sequence.indexOf(from), sequence.indexOf(to)).map(Transition::move)
            }.distinct()

    fun buildChoices(segments: List<SegmentAlternatives>): ChoicesBuild {
        val index = mutableMapOf<Int, OptionRef>()
        val choices =
            segments.mapIndexedNotNull { step, alternatives ->
                if (alternatives.size < 2) return@mapIndexedNotNull null
                val labels = alternatives.map(TypeFormatting::describeSegment)
                val counts = labels.groupingBy { it }.eachCount()
                val options =
                    alternatives.mapIndexed { number, moves ->
                        val id = index.size + 1
                        val label = labels[number]
                        val description =
                            if (counts[label] == 1) {
                                label
                            } else {
                                val ports = moves.joinToString(" -> ") { "${it.typeId}.${it.portTo}/${it.portFrom}" }
                                "$label [$ports]"
                            }
                        val option = ChoiceOption(id, description)
                        index[id] = OptionRef(step, number, option)
                        option
                    }
                SolverChoice("Step ${step + 1}", options)
            }
        return ChoicesBuild(choices, index)
    }
}
