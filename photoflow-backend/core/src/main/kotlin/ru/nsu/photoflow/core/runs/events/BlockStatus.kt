package ru.nsu.photoflow.core.runs.events

import kotlinx.serialization.Serializable

@Serializable
data class BlockStatus(
    val numQueued: Int,
    val numFinished: Int,
    val numRunning: Int,
    val numCached: Int,
    val errored: Boolean,
)
