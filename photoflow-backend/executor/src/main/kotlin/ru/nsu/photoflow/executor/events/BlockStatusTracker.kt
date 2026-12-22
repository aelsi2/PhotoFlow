package ru.nsu.photoflow.executor.events

import ru.nsu.photoflow.core.runs.events.BlockStatus

class BlockStatusTracker(private val reporter: ExecStatusReporter) {
    private val lock = object {}

    private var numQueued: Int = 0
    private var numFinished: Int = 0
    private var numRunning: Int = 0
    private var numCached: Int = 0
    private var errored: Boolean = false

    fun onQueued() {
        synchronized(lock) {
            numQueued += 1
            val newStatus = BlockStatus(numQueued, numFinished, numRunning, numCached, errored)
            reporter.report(newStatus)
        }
    }

    fun onStarted() {
        synchronized(lock) {
            require(numQueued > 0)
            numQueued -= 1
            numRunning += 1
            val newStatus = BlockStatus(numQueued, numFinished, numRunning, numCached, errored)
            reporter.report(newStatus)
        }
    }

    fun onFinished() {
        synchronized(lock) {
            require(numRunning > 0)
            numRunning -= 1
            numFinished += 1
            val newStatus = BlockStatus(numQueued, numFinished, numRunning, numCached, errored)
            reporter.report(newStatus)
        }
    }

    fun onCacheHit() {
        synchronized(lock) {
            numCached += 1
            val newStatus = BlockStatus(numQueued, numFinished, numRunning, numCached, errored)
            reporter.report(newStatus)
        }
    }

    fun onError() {
        synchronized(lock) {
            errored = true
            val newStatus = BlockStatus(numQueued, numFinished, numRunning, numCached, true)
            reporter.report(newStatus)
        }
    }
}