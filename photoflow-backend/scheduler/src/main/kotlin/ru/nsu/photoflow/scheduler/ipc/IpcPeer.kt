package ru.nsu.photoflow.scheduler.ipc

import com.google.common.io.Closer
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import java.io.*

internal class IpcPeer(
    private val reader: Reader,
    private val writer: Writer,
    private val closer: Closer,
    private val messageHandler: IpcMessageHandler,
) : AutoCloseable {
    private val eventChannel = Channel<String>(
        capacity = Channel.UNLIMITED
    )

    suspend fun run() {
        coroutineScope {
            launch { writeOutput() }
            try {
                readInput()
            }
            finally {
                coroutineContext.cancelChildren()
            }
        }
    }

    fun sendMessage(message: String) {
        eventChannel.trySend(message)
    }

    private suspend fun readInput() = withContext(Dispatchers.IO) {
        runInterruptible {
            reader.useLines { lines ->
                for (line in lines) {
                    messageHandler.onMessage(line)
                }
            }
        }
    }

    private suspend fun writeOutput() {
        while (true) {
            val message = eventChannel.receive()
            withContext(Dispatchers.IO) {
                runInterruptible {
                    writer.write(message)
                    writer.write("\n")
                    writer.flush()
                }
            }
        }
    }

    override fun close() = closer.close()

    companion object {
        fun from(inputStream: InputStream, outputStream: OutputStream, messageHandler: IpcMessageHandler): IpcPeer {
            val closer = Closer.create()
            try {
                val reader = closer.register(InputStreamReader(inputStream))
                val bufferedReader = closer.register(BufferedReader(reader))
                val writer = closer.register(OutputStreamWriter(outputStream))
                val bufferedWriter = closer.register(BufferedWriter(writer))
                val printWriter = closer.register(PrintWriter(bufferedWriter, true))

                return IpcPeer(bufferedReader, printWriter, closer, messageHandler)
            } catch (error: Throwable) {
                try {
                    closer.close()
                } catch (closeErr: Throwable) {
                    error.addSuppressed(closeErr)
                }
                throw error
            }
        }
    }
}
