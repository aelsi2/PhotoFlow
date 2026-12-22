package ru.nsu.photoflow.scheduler.ipc

import ru.nsu.photoflow.scheduler.events.ExecutorEvent

fun interface ExecutorEventHandler {
    fun onEvent(client: ExecutorClient, event: ExecutorEvent)
}