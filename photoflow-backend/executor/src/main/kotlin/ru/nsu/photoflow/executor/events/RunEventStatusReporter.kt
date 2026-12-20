package ru.nsu.photoflow.executor.events

import ru.nsu.photoflow.core.runs.RunEventReporter
import ru.nsu.photoflow.core.runs.events.BlockStatus
import ru.nsu.photoflow.core.runs.events.BlockStatusUpdate

class RunEventStatusReporter(
    private val eventReporter: RunEventReporter,
    private val runId: UInt,
    private val blockId: UInt,
) : ExecStatusReporter {
    override fun report(status: BlockStatus) {
        eventReporter.report(
            BlockStatusUpdate(
                runId = runId,
                blockId = blockId,
                blockStatus = status
            )
        )
    }
}