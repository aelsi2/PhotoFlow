package ru.nsu.photoflow.executor

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import ru.nsu.photoflow.executor.cache.CacheManager
import ru.nsu.photoflow.executor.events.BlockStatusTracker
import ru.nsu.photoflow.executor.events.ExecLogger
import ru.nsu.photoflow.executor.events.ExecStatusReporter

data class BlockContext(
    val blockId: UInt,
    val cacheManager: CacheManager,
    val coroutineScope: CoroutineScope,
    val processDispatcher: CoroutineDispatcher,
    val statusTracker: BlockStatusTracker,
    val logger: ExecLogger,
)