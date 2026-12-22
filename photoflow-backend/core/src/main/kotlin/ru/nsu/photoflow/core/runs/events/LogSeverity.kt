package ru.nsu.photoflow.core.runs.events

import kotlinx.serialization.Serializable

@Serializable
enum class LogSeverity {
    DEBUG,
    INFO,
    WARN,
    ERROR,
}