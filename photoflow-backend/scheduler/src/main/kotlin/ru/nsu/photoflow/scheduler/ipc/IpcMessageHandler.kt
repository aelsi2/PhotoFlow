package ru.nsu.photoflow.scheduler.ipc

internal fun interface IpcMessageHandler {
    fun onMessage(message: String)
}
