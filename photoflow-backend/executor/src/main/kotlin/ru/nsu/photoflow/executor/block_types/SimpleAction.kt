package ru.nsu.photoflow.executor.block_types

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import ru.nsu.photoflow.core.signature.BlockSignature
import ru.nsu.photoflow.executor.BlockContext
import ru.nsu.photoflow.executor.model.Artifact
import ru.nsu.photoflow.executor.model.ExecPort
import ru.nsu.photoflow.executor.model.SplitNode
import java.util.concurrent.atomic.AtomicInteger

abstract class SimpleAction(override val signature: BlockSignature) : ExecAction {
    /**
     * Splits the trees passed in [inputs], tries to match them with each other, forming flat lists of [Artifact]s,
     * repeating leaves, if needed. Runs the action specified by the other overload of [run] for each input set,
     * forming the same structure as the most nested input tree for each output.
     *
     * For example:
     * ```txt
     *                                 |-------------|
     *  Leaf1 |                        |   Action    |                        | run(Leaf1, Leaf5, Leaf7)["out1"]
     *  Leaf2 | Branch |               |             |               | Branch | run(Leaf2, Leaf5, Leaf7)["out1"]
     *                 | Branch | ===> o in1    out1 o ===> | Branch |
     *  Leaf3 | Branch |               |             |               | Branch | run(Leaf3, Leaf6, Leaf7)["out1"]
     *  Leaf4 |                        |             |                        | run(Leaf4, Leaf6, Leaf7)["out1"]
     *                                 |             |
     *                                 |             |                        | run(Leaf1, Leaf5, Leaf7)["out2"]
     *           Leaf5 |               |             |               | Branch | run(Leaf2, Leaf5, Leaf7)["out2"]
     *                 | Branch | ===> o in2    out2 o ===> | Branch |
     *           Leaf6 |               |             |               | Branch | run(Leaf3, Leaf6, Leaf7)["out2"]
     *                                 |             |                        | run(Leaf4, Leaf6, Leaf7)["out2"]
     *                    Leaf7 | ===> o in3         |
     *                                 |             |
     *                                 |-------------|
     * ```
     */
    override suspend fun run(
        inputs: Map<String, ExecPort>,
        context: BlockContext
    ): Map<String, SplitNode> {
        val runCounter = AtomicInteger(0)

        // Await to know the top level structure of the input split trees
        val inputSplitNodes = coroutineScope {
            inputs
                .mapValues { (_, port) -> async { port.value.await() } }
                .mapValues { (_, deferred) -> deferred.await() }
        }
        return run(inputSplitNodes, context, runCounter)
    }

    private suspend fun run(
        inputs: Map<String, SplitNode>,
        context: BlockContext,
        runCounter: AtomicInteger,
    ): Map<String, SplitNode> {
        // If all inputs are leaves, run the action once
        if (inputs.values.all { it is SplitNode.Leaf }) {
            val outputs = context.coroutineScope.async {
                val inputs = coroutineScope {
                    inputs
                        .mapValues { (_, node) -> async { (node as SplitNode.Leaf).artifact.await() } }
                        .mapValues { (_, deferred) -> deferred.await() }
                }
                val runId = runCounter.getAndAdd(1)
                return@async runSingle(inputs, context, runId)
            }
            if (signature.outputs.isEmpty()) {
                // If we don't do this, we'd just return an empty map straight away,
                // and the caller wouldn't have anything to await.
                outputs.await()
            }
            val splitOutputs = signature.outputs.byKey.keys.associateWith { key ->
                context.coroutineScope.async {
                    val outputList = outputs.await()
                    val output = outputList[key]
                    check(output != null) {
                        "Missing output artifact with key $key"
                    }
                    output
                }.let(SplitNode::Leaf)
            }
            return splitOutputs
        }

        val outputs = context.coroutineScope.async {
            // Each input is iterated simultaneously. SplitNode::iterator is a suspend function.
            // We need to know the shape of the inputs before we can go further.
            val iterators = coroutineScope {
                inputs
                    .mapValues { (_, value) -> async { value.iterator() } }
                    .mapValues { (_, deferred) -> deferred.await() }
            }

            val elementInputs = generateSequence {
                if (iterators.values.all { it.hasNext() }) {
                    iterators.entries.associate { (key, value) -> key to value.next() }
                } else {
                    check(iterators.entries.all { (key, value) ->
                        inputs[key] is SplitNode.Leaf || !value.hasNext()
                    }) { "Branch split node length mismatch" }
                    null
                }
            }

            val results = signature.outputs.byKey.keys.associateWith { mutableListOf<SplitNode>() }
            for (inputs in elementInputs) {
                val currentResults = run(inputs, context, runCounter)
                for (key in signature.outputs.byKey.keys) {
                    val outputNode = currentResults[key]
                    check(outputNode != null) {
                        "Missing output split tree with key $key"
                    }
                    results[key]!!.addLast(outputNode)
                }
            }
            results
        }
        if (signature.outputs.isEmpty()) {
            // Same as above
            outputs.await()
        }

        return signature.outputs.byKey.keys.associateWith { key ->
            SplitNode.Branch(context.coroutineScope.async {
                val output = outputs.await()[key]
                // This is not necessary, just an additional sanity check
                check(output != null) {
                    "Missing output split tree with key $key"
                }
                output
            })
        }
    }

    /**
     * Processes a list of input items to produce a list of output items.
     * Each input/output item corresponds to an input/output port in the same order.
     */
    abstract suspend fun runSingle(
        inputs: Map<String, Artifact>,
        context: BlockContext,
        instanceId: Int
    ): Map<String, Artifact>
}