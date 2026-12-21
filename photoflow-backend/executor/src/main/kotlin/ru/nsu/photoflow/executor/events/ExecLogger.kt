package ru.nsu.photoflow.executor.events

import ru.nsu.photoflow.core.runs.events.LogSeverity

interface ExecLogger {
    fun log(severity: LogSeverity, message: String, instanceId: UInt? = null)
}