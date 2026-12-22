package ru.nsu.photoflow.scheduler.commands

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import ru.nsu.photoflow.core.parameters.ParamValueSet

@Serializable
@SerialName("schedule")
data class ScheduleCommand(
    val runId: UInt,
    val params: ParamValueSet,
    val pipeline: String,
    val blocks: Map<UInt, String>,
) : ExecutorCommand
