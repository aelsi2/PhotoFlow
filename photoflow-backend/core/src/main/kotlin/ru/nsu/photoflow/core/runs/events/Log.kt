package ru.nsu.photoflow.core.runs.events

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@SerialName("log")
data class Log(
    override val runId: UInt,
    val blockId: UInt? = null,
    val blockInstanceId: UInt? = null,
    val severity: LogSeverity,
    val message: String,
    override val timestampMs: Long = System.currentTimeMillis(),
) : RunEvent
