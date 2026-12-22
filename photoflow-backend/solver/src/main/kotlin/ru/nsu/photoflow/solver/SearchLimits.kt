package ru.nsu.photoflow.solver

data class SearchLimits(
    val maxDepth: Int = DEFAULT_MAX_DEPTH,
    val maxStates: Int = DEFAULT_MAX_STATES,
    val maxLen: Int = DEFAULT_MAX_LEN,
    val maxExpansions: Int = DEFAULT_MAX_EXPANSIONS,
    val maxChains: Int = DEFAULT_MAX_CHAINS,
    val maxChecks: Int = DEFAULT_MAX_CHECKS,
) {
    init {
        require(maxDepth >= 0) { "maxDepth cannot be negative" }
        require(maxLen >= 0) { "maxLen cannot be negative" }
        require(maxStates > 0) { "maxStates must be positive" }
        require(maxChains > 0) { "maxChains must be positive" }
        require(maxExpansions > 0) { "maxExpansions must be positive" }
        require(maxChecks > 0) { "maxChecks must be positive" }
    }

    companion object {
        const val DEFAULT_MAX_DEPTH = 3
        const val DEFAULT_MAX_STATES = 5000
        const val DEFAULT_MAX_LEN = 14
        const val DEFAULT_MAX_EXPANSIONS = 100_000
        const val DEFAULT_MAX_CHECKS = 100_000
        const val DEFAULT_MAX_CHAINS = 200
    }
}

internal class SearchBudget(
    private var remaining: Int,
    private val isCancelled: () -> Boolean,
) {
    var exhausted = false
        private set

    fun checkCancellation() {
        if (Thread.currentThread().isInterrupted || isCancelled()) {
            throw java.util.concurrent.CancellationException("Pipeline search cancelled")
        }
    }

    fun tryStep(): Boolean {
        checkCancellation()
        if (remaining == 0) {
            exhausted = true
            return false
        }
        remaining--
        return true
    }
}
