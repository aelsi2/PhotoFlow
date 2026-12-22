package ru.nsu.photoflow.presentation.dto

import kotlinx.serialization.Serializable

@Serializable
data class SaveBlockTypeRequest(
    val version: Int,
    val script: String,
    val confirm: Boolean = false,
)
