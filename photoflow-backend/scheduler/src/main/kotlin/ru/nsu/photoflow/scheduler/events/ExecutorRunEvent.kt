package ru.nsu.photoflow.scheduler.events

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import ru.nsu.photoflow.core.runs.events.RunEvent

@Serializable
@SerialName("runEvent")
data class ExecutorRunEvent(
    val runEvent: RunEvent
) : ExecutorEvent
