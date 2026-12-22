package ru.nsu.photoflow.executor

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import ru.nsu.photoflow.core.runs.RunEventReporter
import ru.nsu.photoflow.executor.cache.CacheManager
import ru.nsu.photoflow.executor.events.BlockStatusTracker
import ru.nsu.photoflow.executor.events.RunEventExecLogger
import ru.nsu.photoflow.executor.events.RunEventStatusReporter

data class PipelineContext(
    val runId: UInt,
    val cacheManager: CacheManager,
    val coroutineScope: CoroutineScope,
    val processDispatcher: CoroutineDispatcher,
    val eventReporter: RunEventReporter,
) {
    fun makeBlockContext(blockId: UInt) = BlockContext(
        blockId = blockId,
        cacheManager = cacheManager,
        coroutineScope = coroutineScope,
        processDispatcher = processDispatcher,
        logger = RunEventExecLogger(eventReporter, runId, blockId),
        statusTracker = BlockStatusTracker(
            reporter = RunEventStatusReporter(eventReporter, runId, blockId)
        )
    )
}