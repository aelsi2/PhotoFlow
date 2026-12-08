package ru.nsu.photoflow.core.block_types

import kotlinx.serialization.Serializable

@Serializable
enum class BuiltinBlockTypeId {
    SPLIT,
    COLLECT,
    IMPORT,
    EXPORT,
    CAST,
}