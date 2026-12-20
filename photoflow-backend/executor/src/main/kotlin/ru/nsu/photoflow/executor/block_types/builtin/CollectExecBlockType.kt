package ru.nsu.photoflow.executor.block_types.builtin

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import ru.nsu.photoflow.core.artifact_types.ListType
import ru.nsu.photoflow.core.block_types.BlockType
import ru.nsu.photoflow.core.block_types.builtin.CollectBlockType
import ru.nsu.photoflow.core.pipeline.BlockState
import ru.nsu.photoflow.core.signature.BlockSignature
import ru.nsu.photoflow.executor.BlockContext
import ru.nsu.photoflow.executor.block_types.ExecAction
import ru.nsu.photoflow.executor.block_types.ExecBlockType
import ru.nsu.photoflow.executor.cache.CacheKey
import ru.nsu.photoflow.executor.model.Artifact
import ru.nsu.photoflow.executor.model.ExecPort
import ru.nsu.photoflow.executor.model.SplitNode

object CollectExecBlockType : BlockType by CollectBlockType, ExecBlockType {
    override fun getAction(blockState: BlockState) = object : ExecAction {
        override val signature: BlockSignature = requireNotNull(blockState.signature)

        private val outType = signature.outputs.byKey.getValue("group").type
        private val outListType = outType.pattern as ListType
        private val remainingDepth = outType.scope.depth

        override suspend fun run(
            inputs: Map<String, ExecPort>,
            context: BlockContext,
        ): Map<String, SplitNode> {
            val itemNode = inputs.getValue("item").value.await()
            return mapOf("group" to collectAtDepth(itemNode, remainingDepth, context))
        }

        private fun collectAtDepth(
            node: SplitNode,
            depth: Int,
            context: BlockContext,
        ): SplitNode {
            if (depth == 0) {
                val listDeferred = context.coroutineScope.async {
                    val artifacts = when (node) {
                        is SplitNode.Leaf -> listOf(node.artifact.await())
                        is SplitNode.Branch -> node.children.await()
                            .map { (it as SplitNode.Leaf).artifact }
                            .awaitAll()
                    }
                    Artifact.List(artifacts, outListType, CacheKey.fromSequence(artifacts))
                }
                return SplitNode.Leaf(listDeferred)
            }

            return when (node) {
                is SplitNode.Leaf -> collectAtDepth(node, depth - 1, context)
                is SplitNode.Branch -> {
                    val mappedChildren = context.coroutineScope.async {
                        node.children.await().map { child ->
                            collectAtDepth(child, depth - 1, context)
                        }
                    }
                    SplitNode.Branch(mappedChildren)
                }
            }
        }
    }
}
