package ru.nsu.photoflow.executor.model

import kotlinx.coroutines.Deferred

/**
 * The output port of a [ExecBlock]. Can be awaited to run the block and get the artifacts produced by the port.
 */
@JvmInline
value class ExecPort(val value: Deferred<SplitNode>)