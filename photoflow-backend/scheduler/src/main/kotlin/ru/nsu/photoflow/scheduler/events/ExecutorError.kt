package ru.nsu.photoflow.scheduler.events

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@SerialName("executorError")
data class ExecutorError(
    val kind: ExecutorErrorKind,
    val message: String
) : ExecutorEvent
