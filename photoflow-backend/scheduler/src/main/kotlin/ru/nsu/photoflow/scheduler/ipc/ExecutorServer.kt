package ru.nsu.photoflow.scheduler.ipc

import kotlinx.serialization.json.Json
import ru.nsu.photoflow.scheduler.commands.ExecutorCommand
import ru.nsu.photoflow.scheduler.events.ExecutorError
import ru.nsu.photoflow.scheduler.events.ExecutorErrorKind
import ru.nsu.photoflow.scheduler.events.ExecutorEvent
import java.io.InputStream
import java.io.OutputStream

class ExecutorServer(
    inputStream: InputStream,
    outputStream: OutputStream,
    commandHandler: ExecutorCommandHandler,
) : AutoCloseable {
    private val messageHandler = IpcMessageHandler { line ->
        val message = JSON.decodeFromString<ExecutorCommand>(line)
        commandHandler.onCommand(this, message)
    }
    private val peer = IpcPeer.from(inputStream, outputStream, messageHandler)

    suspend fun run() = peer.run()
    fun sendEvent(event: ExecutorEvent) {
        val line = JSON.encodeToString(event)
        peer.sendMessage(line)
    }
    fun sendError(kind: ExecutorErrorKind, message: String) {
        sendEvent(ExecutorError(kind, message))
    }

    override fun close() = peer.close()

    companion object {
        private val JSON = Json {
            encodeDefaults = true
            explicitNulls = true
            ignoreUnknownKeys = false
            isLenient = false
            prettyPrint = false
            coerceInputValues = false
            classDiscriminator = "type"
            useAlternativeNames = true
            namingStrategy = null
            decodeEnumsCaseInsensitive = false
        }
    }
}