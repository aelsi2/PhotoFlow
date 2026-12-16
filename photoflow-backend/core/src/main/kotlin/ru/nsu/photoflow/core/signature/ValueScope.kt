package ru.nsu.photoflow.core.signature

import kotlinx.serialization.Serializable

/**
 * Represents the scope where an artifact can be used. The list is the IDs of the blocks
 * that began a new scope in order of nesting, e.g. the most nested scope is represented by the last element.
 *
 * Used for pipeline validation only.
 */
@Serializable
@JvmInline
value class ValueScope(val blockIds: List<UInt> = listOf()) {
    val depth: Int
        get() = blockIds.size

    /**
     * Checks if the current scope contains (i.e. less nested) the other scope.
     * Returns `true` if the other scope is `null`.
     */
    fun contains(other: ValueScope?): Boolean {
        return other == null || other.blockIds.size >= blockIds.size && other.blockIds.take(blockIds.size) == blockIds
    }

    /**
     * Begins a new nested scope with the specified block id and returns the scope.
     */
    fun push(blockId: UInt): ValueScope {
        return ValueScope(blockIds + blockId)
    }

    /**
     * Ends the current scope, returning the containing scope.
     */
    fun pop(): ValueScope {
        return ValueScope(blockIds.dropLast(1))
    }

    companion object {
        /**
         * Special scope contained by all other scopes.
         */
        val ANY = null

        /**
         * Global value scope at the top level.
         */
        val GLOBAL = ValueScope()
    }
}