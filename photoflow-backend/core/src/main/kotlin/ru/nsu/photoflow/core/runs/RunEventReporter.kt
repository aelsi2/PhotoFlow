package ru.nsu.photoflow.core.runs

import ru.nsu.photoflow.core.runs.events.RunEvent

fun interface RunEventReporter {
    fun report(event: RunEvent)
}