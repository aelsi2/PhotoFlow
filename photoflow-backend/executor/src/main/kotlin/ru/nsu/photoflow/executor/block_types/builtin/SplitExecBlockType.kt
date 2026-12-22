package ru.nsu.photoflow.executor.block_types.builtin

import kotlinx.coroutines.async
import ru.nsu.photoflow.core.block_types.BlockType
import ru.nsu.photoflow.core.block_types.builtin.SplitBlockType
import ru.nsu.photoflow.core.pipeline.BlockState
import ru.nsu.photoflow.core.signature.BlockSignature
import ru.nsu.photoflow.executor.BlockContext
import ru.nsu.photoflow.executor.block_types.ExecAction
import ru.nsu.photoflow.executor.block_types.ExecBlockType
import ru.nsu.photoflow.executor.model.Artifact
import ru.nsu.photoflow.executor.model.ExecPort
import ru.nsu.photoflow.executor.model.SplitNode

object SplitExecBlockType : BlockType by SplitBlockType, ExecBlockType {
    override fun getAction(blockState: BlockState) = object : ExecAction {
        override val signature: BlockSignature = requireNotNull(blockState.signature)

        override suspend fun run(
            inputs: Map<String, ExecPort>,
            context: BlockContext,
        ): Map<String, SplitNode> {
            val groupNode = inputs.getValue("group").value.await()
            return mapOf("element" to splitNode(groupNode, context))
        }

        private fun splitNode(node: SplitNode, context: BlockContext): SplitNode = when (node) {
            is SplitNode.Leaf -> {
                val childrenDeferred = context.coroutineScope.async {
                    val listArtifact = node.artifact.await() as Artifact.List
                    listArtifact.children.map { child ->
                        SplitNode.Leaf(child)
                    }
                }
                SplitNode.Branch(childrenDeferred)
            }

            is SplitNode.Branch -> {
                val mappedChildren = context.coroutineScope.async {
                    node.children.await().map { child -> splitNode(child, context) }
                }
                SplitNode.Branch(mappedChildren)
            }
        }
    }
}
