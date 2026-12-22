package ru.nsu.photoflow.infrastructure.execution

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.slf4j.LoggerFactory
import ru.nsu.photoflow.application.model.RunTask
import ru.nsu.photoflow.application.repository.RunDispatcher
import ru.nsu.photoflow.application.repository.RunRepository
import ru.nsu.photoflow.core.runs.events.RunEvent
import ru.nsu.photoflow.core.runs.events.RunStatus
import ru.nsu.photoflow.core.runs.events.RunStatusUpdate
import ru.nsu.photoflow.scheduler.PipelineScheduler

class ScheduledRuns(
    runs: RunRepository,
    private val snapshots: RunSnapshots,
) : RunDispatcher,
    AutoCloseable {
    private val logger = LoggerFactory.getLogger(javaClass)
    private val events = RunEventWriter(runs)
    private val scheduler =
        PipelineScheduler(
            workerCommandBuilder = {
                ProcessBuilder(
                    "${System.getProperty("java.home")}/bin/java",
                    "-cp",
                    System.getProperty("photoflow.executor.classpath", System.getProperty("java.class.path")),
                    "ru.nsu.photoflow.executor.AppKt",
                    "--ipc",
                )
            },
            runEventReporter = ::record,
            workerErrorReporter = { logger.error("Executor error: {}", it.message) },
        )
    private val job = CoroutineScope(Dispatchers.IO).launch(start = CoroutineStart.LAZY) { scheduler.run() }

    @Synchronized
    override fun schedule(task: RunTask) {
        val id = task.run.summary.id
        var accepted = false
        try {
            check(!job.isCancelled) { "Run dispatcher stopped" }
            val command = snapshots.prepare(task)
            job.start()
            scheduler.schedule(command)
            accepted = true
        } finally {
            if (!accepted) record(RunStatusUpdate(id, RunStatus.ERROR))
        }
    }

    private fun record(event: RunEvent) {
        try {
            events.record(event)
        } finally {
            if (event is RunStatusUpdate && event.status.isTerminal) {
                snapshots.remove(event.runId)
            }
        }
    }

    override fun cancel(id: UInt) = scheduler.cancel(id)

    @Synchronized
    override fun close() {
        runBlocking { job.cancelAndJoin() }
        snapshots.activeIds().forEach { record(RunStatusUpdate(it, RunStatus.ERROR)) }
        events.close()
    }
}
