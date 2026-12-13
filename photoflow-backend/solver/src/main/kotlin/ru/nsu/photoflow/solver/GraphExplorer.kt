package ru.nsu.photoflow.solver

internal data class SearchResult(
    val states: Set<State>,
    val chains: List<Chain>,
    val truncated: Boolean,
)

internal class GraphExplorer(
    private val generator: MoveGenerator,
    private val limits: SearchLimits,
) {
    private data class Parent(
        val state: State,
        val edge: Transition,
    )

    private class Graph(
        val start: State,
    ) {
        val distance = mutableMapOf(start to 0)
        val parents = mutableMapOf<State, MutableList<Parent>>()
        val goals = mutableListOf<State>()
        var truncated = false
    }

    fun search(
        start: State,
        goal: SearchGoal,
        budget: SearchBudget,
    ): SearchResult {
        val graph = Graph(start)
        val queue = ArrayDeque(listOf(start))
        while (queue.isNotEmpty()) {
            budget.checkCancellation()
            val state = queue.removeFirst()
            if (goal.isReached(state)) {
                graph.goals += state
            } else if (!budget.exhausted) {
                expand(state, graph, queue, budget)
            }
        }
        val paths = ReverseSearch(graph, limits, budget)
        val chains = paths.enumerate()
        return SearchResult(graph.distance.keys, chains, graph.truncated || budget.exhausted)
    }

    private fun expand(
        state: State,
        graph: Graph,
        queue: ArrayDeque<State>,
        budget: SearchBudget,
    ) {
        val length = graph.distance.getValue(state)
        for (edge in generator.transitionsFrom(state, budget)) {
            val next = edge.state
            if (next !in graph.distance) {
                val full = graph.distance.size >= limits.maxStates
                if (next.depth > limits.maxDepth || length >= limits.maxLen || full) {
                    graph.truncated = true
                    continue
                }
                graph.distance[next] = length + 1
                queue += next
            }
            graph.parents.getOrPut(next) { mutableListOf() } += Parent(state, edge)
        }
    }

    private class ReverseSearch(
        private val graph: Graph,
        private val limits: SearchLimits,
        private val budget: SearchBudget,
    ) {
        private val chains = mutableListOf<Chain>()
        private val path = ArrayDeque<Transition>()
        private val visiting = mutableSetOf<State>()
        private val stack = ArrayDeque<Pair<State, Iterator<Parent>>>()
        private var remaining = limits.maxExpansions
        private var needsMoreSteps = false

        fun enumerate(): List<Chain> {
            val shortest = graph.goals.minOfOrNull { graph.distance.getValue(it) } ?: return emptyList()
            val longest = minOf(limits.maxLen, graph.distance.size - 1)
            for (length in shortest..longest) {
                needsMoreSteps = false
                val complete = graph.goals.all { trace(it, length) }
                if (!complete) graph.truncated = true
                if (!complete || !needsMoreSteps) break
            }
            if (needsMoreSteps && longest < graph.distance.size - 1) graph.truncated = true
            return chains
        }

        private fun visit(
            state: State,
            steps: Int,
            edge: Transition? = null,
        ) {
            if (graph.distance.getValue(state) > steps) {
                needsMoreSteps = true
            } else if (visiting.add(state)) {
                if (edge != null) path.addFirst(edge)
                stack.addLast(state to graph.parents[state].orEmpty().iterator())
            }
        }

        private fun trace(
            end: State,
            length: Int,
        ): Boolean {
            visit(end, length)
            if (stack.isNotEmpty()) remaining--
            while (stack.isNotEmpty() && remaining >= 0) {
                budget.checkCancellation()
                val (state, parents) = stack.last()
                if (state == graph.start || !parents.hasNext()) {
                    if (state == graph.start && path.size == length && !recordPath()) return false
                    stack.removeLast()
                    visiting -= state
                    if (path.isNotEmpty()) path.removeFirst()
                } else {
                    remaining--
                    val parent = parents.next()
                    if (parent.state !in visiting) visit(parent.state, length - path.size - 1, parent.edge)
                }
            }
            return remaining >= 0
        }

        private fun recordPath(): Boolean {
            if (chains.any { it.isSubsequenceOf(path) }) return true
            val fits = chains.size < limits.maxChains
            if (fits) chains += path.toList()
            return fits
        }

        private fun Chain.isSubsequenceOf(candidate: Chain): Boolean {
            if (size >= candidate.size) return false
            var matched = 0
            for (edge in candidate) {
                if (matched == size) break
                if (this[matched].move == edge.move) matched++
            }
            return matched == size
        }
    }
}
