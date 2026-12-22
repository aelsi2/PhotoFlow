package ru.nsu.photoflow.scheduler.ipc

import kotlinx.serialization.json.Json
import ru.nsu.photoflow.scheduler.commands.ExecutorCommand
import ru.nsu.photoflow.scheduler.events.ExecutorEvent
import java.io.InputStream
import java.io.OutputStream

class ExecutorClient(
    inputStream: InputStream,
    outputStream: OutputStream,
    eventHandler: ExecutorEventHandler,
) : AutoCloseable {
    private val messageHandler = IpcMessageHandler { line ->
        val message = JSON.decodeFromString<ExecutorEvent>(line)
        eventHandler.onEvent(this, message)
    }
    private val peer = IpcPeer.from(inputStream, outputStream, messageHandler)

    suspend fun run() = peer.run()
    fun sendCommand(command: ExecutorCommand) {
        val line = JSON.encodeToString(command)
        peer.sendMessage(line)
    }

    override fun close() = peer.close()

    companion object {
        private val JSON = Json {
            prettyPrint = false
            classDiscriminator = "type"
        }
    }
}