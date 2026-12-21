package ru.nsu.photoflow.executor.events

import ru.nsu.photoflow.core.runs.RunEventReporter
import ru.nsu.photoflow.core.runs.events.RunEvent
import ru.nsu.photoflow.scheduler.ipc.ExecutorServer
import ru.nsu.photoflow.scheduler.events.ExecutorRunEvent

class ExecutorServerEventReporter(private val server: ExecutorServer) : RunEventReporter {
    override fun report(event: RunEvent) {
        server.sendEvent(ExecutorRunEvent(event))
    }
}