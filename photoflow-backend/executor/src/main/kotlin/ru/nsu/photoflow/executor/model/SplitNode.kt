package ru.nsu.photoflow.executor.model

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred

sealed interface SplitNode {
    suspend fun iterator(): Iterator<SplitNode>

    data class Leaf(val artifact: Deferred<Artifact>) : SplitNode {
        constructor(artifact: Artifact) : this(CompletableDeferred(artifact))

        override suspend fun iterator(): Iterator<SplitNode> {
            return generateSequence { this }.iterator()
        }
    }

    data class Branch(val children: Deferred<List<SplitNode>>) : SplitNode {
        constructor(children: List<SplitNode>) : this(CompletableDeferred(children))

        override suspend fun iterator(): Iterator<SplitNode> {
            return children.await().iterator()
        }
    }
}