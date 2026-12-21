package ru.nsu.photoflow.executor.events

import ru.nsu.photoflow.core.runs.RunEventReporter
import ru.nsu.photoflow.core.runs.events.Log
import ru.nsu.photoflow.core.runs.events.LogSeverity

class RunEventExecLogger(
    private val eventReporter: RunEventReporter,
    private val runId: UInt,
    private val blockId: UInt,
) : ExecLogger {
    override fun log(severity: LogSeverity, message: String, instanceId: UInt?) {
        eventReporter.report(
            Log(
                runId = runId,
                blockId = blockId,
                blockInstanceId = instanceId,
                severity = severity,
                message = message
            )
        )
    }
}