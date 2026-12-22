package ru.nsu.photoflow.executor.events

import ru.nsu.photoflow.core.runs.events.BlockStatus

interface ExecStatusReporter {
    fun report(status: BlockStatus)
}