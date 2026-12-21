package ru.nsu.photoflow.scheduler.events

import kotlinx.serialization.Serializable

@Serializable
enum class ExecutorErrorKind {
    DUPLICATE_RUNS,
    INTERNAL_ERROR,
}