package ru.nsu.photoflow.executor.events

import ru.nsu.photoflow.core.runs.RunEventReporter
import ru.nsu.photoflow.core.runs.events.BlockStatusUpdate
import ru.nsu.photoflow.core.runs.events.Log
import ru.nsu.photoflow.core.runs.events.RunEvent
import ru.nsu.photoflow.core.runs.events.RunStatusUpdate
import java.io.PrintStream
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class PrintStreamEventReporter(private val stream: PrintStream) : RunEventReporter {
    override fun report(event: RunEvent) {
        val dateTime = TIME_FORMAT.format(Instant.ofEpochMilli(event.timestampMs))

        when (event) {
            is BlockStatusUpdate -> {
                val runId = event.runId
                val blockId = event.blockId
                val status = event.blockStatus
                stream.println("$dateTime\tSTATUS\t$runId.$blockId\t$status")
            }

            is Log -> {
                val severity = event.severity
                val runId = event.runId
                val blockId = event.blockId
                val instanceId = event.blockInstanceId
                val message = event.message
                val path =
                    "$runId" + blockId?.let { ".$it" }.let { it ?: "" } + instanceId?.let { ".$it" }.let { it ?: "" }
                stream.println("$dateTime\t$severity\t$path\t$message")
            }

            is RunStatusUpdate -> stream.println("$dateTime\tRUN\t${event.runId}\t${event.status}")
        }
    }

    companion object {
        private val TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault())
    }
}