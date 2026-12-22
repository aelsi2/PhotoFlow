package ru.nsu.photoflow.scheduler

import kotlinx.coroutines.*
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.sync.Semaphore
import ru.nsu.photoflow.core.runs.RunEventReporter
import ru.nsu.photoflow.core.runs.events.RunStatus
import ru.nsu.photoflow.core.runs.events.RunStatusUpdate
import ru.nsu.photoflow.scheduler.commands.CancelCommand
import ru.nsu.photoflow.scheduler.commands.ScheduleCommand
import ru.nsu.photoflow.scheduler.events.ExecutorError
import ru.nsu.photoflow.scheduler.events.ExecutorErrorKind
import ru.nsu.photoflow.scheduler.events.ExecutorRunEvent
import ru.nsu.photoflow.scheduler.ipc.ExecutorClient
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.time.Duration.Companion.milliseconds

/**
 * Helper for dispatching pipeline runs across executors running in separate worker processes.
 */
class PipelineScheduler(
    private val workerCommandBuilder: () -> ProcessBuilder,
    private val workerCount: Int = 4,
    private val maxRunsPerWorker: Int = 1,
    private val runEventReporter: RunEventReporter = RunEventReporter {},
    private val workerErrorReporter: WorkerErrorReporter = WorkerErrorReporter {},
) {
    private val scheduleQueue = Channel<ScheduleCommand>(
        capacity = Channel.UNLIMITED
    )
    private val cancelFlow = MutableSharedFlow<CancelCommand>(
        onBufferOverflow = BufferOverflow.SUSPEND,
        extraBufferCapacity = 100
    )
    private val scheduledIds = HashSet<UInt>()
    private val cancelledIds = HashSet<UInt>()
    private val stateLock = Any()

    /**
     * Spawns [workerCount] of worker processes. Cancelling this coroutine will kill the processes.
     */
    suspend fun run() {
        coroutineScope {
            for (index in 0 until workerCount) {
                launch { runWorker(index) }
            }
        }
    }

    /**
     * Puts a pipeline into the execution queue.
     * The pipeline begins executing when an available worker picks it up from the queue.
     */
    fun schedule(command: ScheduleCommand) {
        synchronized(stateLock) {
            check(command.runId !in scheduledIds) {
                "Run ${command.runId} is already active"
            }
            scheduleQueue.trySend(command)
            scheduledIds.add(command.runId)
        }
    }

    /**
     * Cancels a started pipeline run.
     */
    fun cancel(runId: UInt) {
        synchronized(stateLock) {
            if (runId !in scheduledIds) {
                return
            }
            check(cancelFlow.tryEmit(CancelCommand(runId))) {
                "Cancellation message buffer overflow"
            }
            cancelledIds.add(runId)
        }
    }

    private suspend fun runWorker(index: Int) {
        while (true) {
            try {
                runWorkerProcess(index)
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (error: Exception) {
                workerErrorReporter.report(
                    ExecutorError(
                        ExecutorErrorKind.INTERNAL_ERROR,
                        "Worker $index crashed: ${error.message ?: error.toString()}"
                    )
                )
            }
            delay(500.milliseconds)
        }
    }

    private suspend fun runWorkerProcess(index: Int) = withContext(Dispatchers.IO) {
        val runningIds = HashSet<UInt>()
        val semaphore = Semaphore(maxRunsPerWorker)

        val process = workerCommandBuilder().start()
        val shutdown = launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                awaitCancellation()
            } finally {
                process.destroy()
            }
        }
        val stderrThread = thread(isDaemon = true, name = "executor-$index-stderr") {
            process.errorStream.bufferedReader().useLines { lines ->
                lines.forEach { System.err.println("[executor-$index] $it") }
            }
        }

        var scheduleJob: Job? = null
        var cancelJob: Job? = null

        try {
            val client = ExecutorClient(
                inputStream = process.inputStream,
                outputStream = process.outputStream,
                eventHandler = { _, event ->
                    when (event) {
                        is ExecutorRunEvent -> {
                            val runEvent = event.runEvent
                            if (runEvent is RunStatusUpdate && runEvent.status.isTerminal) {
                                synchronized(stateLock) {
                                    runningIds.remove(runEvent.runId)
                                    scheduledIds.remove(runEvent.runId)
                                    cancelledIds.remove(runEvent.runId)
                                }
                                semaphore.release()
                            }
                            runEventReporter.report(runEvent)
                        }

                        is ExecutorError -> workerErrorReporter.report(event)
                    }
                }
            )

            scheduleJob = launch {
                while (true) {
                    semaphore.acquire()
                    val command = scheduleQueue.receive()
                    val runId = command.runId
                    val cancelled = synchronized(stateLock) {
                        if (cancelledIds.contains(runId)) {
                            scheduledIds.remove(runId)
                            cancelledIds.remove(runId)
                            true
                        } else {
                            runningIds.add(runId)
                            client.sendCommand(command)
                            false
                        }
                    }
                    if (cancelled) {
                        runEventReporter.report(RunStatusUpdate(runId, RunStatus.CANCELLED))
                        semaphore.release()
                    }
                }
            }

            cancelJob = launch {
                cancelFlow.collect { command ->
                    synchronized(stateLock) {
                        if (command.runId in runningIds) {
                            cancelledIds.remove(command.runId)
                            client.sendCommand(command)
                        }
                    }
                }
            }

            client.use { it.run() }
        } finally {
            shutdown.cancel()
            scheduleJob?.cancel()
            cancelJob?.cancel()

            val orphanedIds = synchronized(stateLock) {
                scheduledIds.removeAll(runningIds)
                cancelledIds.removeAll(runningIds)
                runningIds.toList()
            }
            for (runId in orphanedIds) {
                runEventReporter.report(RunStatusUpdate(runId, RunStatus.ERROR))
            }
            withContext(Dispatchers.IO + NonCancellable) {
                if (!process.waitFor(5, TimeUnit.SECONDS)) {
                    process.destroyForcibly()
                }
                stderrThread.interrupt()
            }
        }
    }
}