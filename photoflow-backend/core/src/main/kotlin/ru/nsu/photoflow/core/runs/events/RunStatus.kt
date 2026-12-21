package ru.nsu.photoflow.core.runs.events

import kotlinx.serialization.Serializable

@Serializable
enum class RunStatus {
    RUNNING,
    FINISHED,
    ERROR,
    CANCELLED,
    INVALID,
}