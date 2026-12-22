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
    private val runningIds = HashSet<UInt>()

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
        synchronized(runningIds) {
            check(command.runId !in runningIds) {
                "Run ${command.runId} is already active"
            }
            scheduleQueue.trySend(command)
            runningIds.add(command.runId)
        }
    }

    /**
     * Cancels a started pipeline run.
     */
    fun cancel(runId: UInt) {
        check(cancelFlow.tryEmit(CancelCommand(runId))) {
            "Cancellation message buffer overflow"
        }
    }

    private suspend fun runWorker(index: Int) = coroutineScope {
        while (true) {
            val ownedRunningIds = HashSet<UInt>()
            val semaphore = Semaphore(maxRunsPerWorker)

            val process = withContext(Dispatchers.IO) { workerCommandBuilder().start() }
            val stderrThread = thread(isDaemon = true, name = "executor-$index-stderr") {
                process.errorStream.bufferedReader().useLines { lines ->
                    lines.forEach { System.err.println("[executor-$index] $it") }
                }
            }

            val client = ExecutorClient(
                inputStream = process.inputStream,
                outputStream = process.outputStream,
                eventHandler = { _, event ->
                    when (event) {
                        is ExecutorRunEvent -> {
                            val runEvent = event.runEvent
                            if (runEvent is RunStatusUpdate && runEvent.status.isTerminal) {
                                synchronized(ownedRunningIds) {
                                    ownedRunningIds.remove(runEvent.runId)
                                }
                                synchronized(runningIds) {
                                    runningIds.remove(runEvent.runId)
                                }
                                semaphore.release()
                            }
                            runEventReporter.report(runEvent)
                        }

                        is ExecutorError -> workerErrorReporter.report(event)
                    }
                }
            )

            val scheduleJob = launch {
                while (true) {
                    semaphore.acquire()
                    val command = scheduleQueue.receive()
                    synchronized(ownedRunningIds) {
                        ownedRunningIds.add(command.runId)
                        client.sendCommand(command)
                    }
                }
            }

            val cancelJob = launch {
                cancelFlow.collect { command ->
                    synchronized(ownedRunningIds) {
                        if (command.runId in ownedRunningIds) {
                            client.sendCommand(command)
                        }
                    }
                }
            }

            try {
                client.use { it.run() }
            } finally {
                scheduleJob.cancel()
                cancelJob.cancel()

                synchronized(ownedRunningIds) {
                    synchronized(runningIds) {
                        runningIds.removeAll(ownedRunningIds)
                    }
                    for (runId in ownedRunningIds) {
                        runEventReporter.report(RunStatusUpdate(runId, RunStatus.ERROR))
                    }
                }
                withContext(Dispatchers.IO + NonCancellable) {
                    if (!process.waitFor(5, TimeUnit.SECONDS)) {
                        process.destroyForcibly()
                    }
                    stderrThread.interrupt()
                }
            }

            delay(500.milliseconds)
        }
    }
}