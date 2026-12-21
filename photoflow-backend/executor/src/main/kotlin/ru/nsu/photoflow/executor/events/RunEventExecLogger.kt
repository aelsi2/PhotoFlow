package ru.nsu.photoflow.executor.events

import ru.nsu.photoflow.core.runs.RunEventReporter
import ru.nsu.photoflow.core.runs.events.Log
import ru.nsu.photoflow.core.runs.events.LogSeverity

class RunEventExecLogger(
    private val eventReporter: RunEventReporter,
    private val runId: UInt,
    private val blockId: UInt? = null,
) : ExecLogger {
    override fun log(severity: LogSeverity, message: String, instanceId: UInt?) {
        for (line in message.lines()) {
            eventReporter.report(
                Log(
                    runId = runId,
                    blockId = blockId,
                    blockInstanceId = instanceId,
                    severity = severity,
                    message = line
                )
            )
        }
    }
}