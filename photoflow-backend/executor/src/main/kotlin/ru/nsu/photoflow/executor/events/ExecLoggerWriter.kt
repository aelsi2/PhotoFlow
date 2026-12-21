package ru.nsu.photoflow.executor.events

import ru.nsu.photoflow.core.runs.events.LogSeverity
import java.io.Writer

class ExecLoggerWriter(
    private val logger: ExecLogger,
    private val severity: LogSeverity,
    private val instanceId: UInt = 0u
) : Writer() {
    private val stringBuilder = StringBuilder()

    override fun write(data: CharArray, startIndex: Int, length: Int) {
        synchronized(stringBuilder) {
            stringBuilder.appendRange(data, startIndex, startIndex + length)
            val lines = stringBuilder.lines()
            if (lines.size < 2) {
                return
            }
            for (line in lines.dropLast(1)) {
                logger.log(severity, line, instanceId)
            }
            stringBuilder.clear()
            stringBuilder.append(lines.last())
        }
    }

    override fun flush() {
        synchronized(stringBuilder) {
            if (stringBuilder.isEmpty()) {
                return
            }
            for (line in stringBuilder.lines()) {
                logger.log(severity, line, instanceId)
            }
            stringBuilder.clear()
        }
    }

    override fun close() {
        flush()
    }
}