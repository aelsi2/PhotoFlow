package ru.nsu.photoflow.core.runs.events

import kotlinx.serialization.Serializable

@Serializable
enum class RunStatus(val isTerminal: Boolean) {
    RUNNING(false),
    FINISHED(true),
    ERROR(true),
    CANCELLED(true),
    INVALID(true);
}