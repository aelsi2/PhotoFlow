package ru.nsu.photoflow.core.runs.events

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@SerialName("blockStatus")
data class BlockStatusUpdate(
    override val runId: UInt,
    val blockId: UInt,
    val blockStatus: BlockStatus,
    override val timestampMs: Long = System.currentTimeMillis(),
) : RunEvent