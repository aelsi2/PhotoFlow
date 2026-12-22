package ru.nsu.photoflow.scheduler.commands

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@SerialName("cancel")
data class CancelCommand(
    val runId: UInt,
) : ExecutorCommand
