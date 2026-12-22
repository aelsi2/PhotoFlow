package ru.nsu.photoflow.core.runs.events

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@SerialName("pipelineStatus")
data class RunStatusUpdate(
    override val runId: UInt,
    val status: RunStatus,
    override val timestampMs: Long = System.currentTimeMillis(),
) : RunEvent
