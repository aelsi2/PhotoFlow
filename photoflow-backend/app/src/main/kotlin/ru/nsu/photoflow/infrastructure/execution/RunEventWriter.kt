package ru.nsu.photoflow.infrastructure.execution

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.slf4j.LoggerFactory
import ru.nsu.photoflow.application.repository.RunRepository
import ru.nsu.photoflow.core.runs.events.BlockStatusUpdate
import ru.nsu.photoflow.core.runs.events.Log
import ru.nsu.photoflow.core.runs.events.RunEvent
import java.sql.SQLException

private const val RETRY_MS = 1000L
private const val COMPACT_AFTER = 256

internal class RunEventWriter(
    private val runs: RunRepository,
) : AutoCloseable {
    private val logger = LoggerFactory.getLogger(javaClass)
    private val pending = mutableMapOf<UInt, ArrayDeque<RunEvent>>()
    private val retries = CoroutineScope(Dispatchers.IO)

    @Synchronized
    fun record(event: RunEvent) {
        val id = event.runId
        val queue = pending[id]
        if (queue != null) {
            queue.enqueue(event)
        } else if (!save(event)) {
            pending[id] = ArrayDeque(listOf(event))
            retries.launch {
                do {
                    delay(RETRY_MS)
                } while (!flush(id))
            }
        }
    }

    private fun ArrayDeque<RunEvent>.enqueue(event: RunEvent) {
        if (size >= COMPACT_AFTER) {
            if (event is Log) return
            if (event is BlockStatusUpdate) removeAll { it is BlockStatusUpdate && it.blockId == event.blockId }
        }
        addLast(event)
    }

    @Synchronized
    private fun flush(id: UInt): Boolean {
        val queue = pending.getValue(id)
        while (queue.isNotEmpty()) {
            val event = queue.first()
            if (!save(event) && event !is Log) return false
            queue.removeFirst()
        }
        pending.remove(id)
        return true
    }

    private fun save(event: RunEvent): Boolean =
        try {
            runs.record(event)
            true
        } catch (e: SQLException) {
            logger.warn("Could not save {} for run {}", event.javaClass.simpleName, event.runId, e)
            false
        }

    override fun close() {
        runBlocking { retries.coroutineContext.job.cancelAndJoin() }
        pending.keys.toList().forEach { flush(it) }
        if (pending.isNotEmpty()) logger.error("Unsaved events at shutdown for runs {}", pending.keys)
    }
}
