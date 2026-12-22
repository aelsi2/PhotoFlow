package ru.nsu.photoflow.scheduler

import ru.nsu.photoflow.scheduler.events.ExecutorError

fun interface WorkerErrorReporter {
    fun report(error: ExecutorError)
}