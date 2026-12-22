package ru.nsu.photoflow.core.runs.events

import kotlinx.serialization.Serializable

@Serializable
sealed interface RunEvent {
    val runId: UInt
    val timestampMs: Long
}