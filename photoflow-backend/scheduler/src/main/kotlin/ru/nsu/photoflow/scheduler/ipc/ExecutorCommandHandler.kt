package ru.nsu.photoflow.scheduler.ipc

import ru.nsu.photoflow.scheduler.commands.ExecutorCommand

fun interface ExecutorCommandHandler {
    fun onCommand(server: ExecutorServer, command: ExecutorCommand)
}