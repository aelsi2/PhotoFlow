package ru.nsu.photoflow.core.block_types

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Object that uniquely identifies a [BlockType] in the system.
 * There are several built-in block types in the system.
 * Other types are defined by the user and stored in a database.
 */
@Serializable
sealed interface BlockTypeId {
    /**
     * Built-in block type id.
     * - [builtinId] ID of the build-in block type.
     */
    @Serializable
    @SerialName("builtin")
    data class Builtin(val builtinId: BuiltinBlockTypeId) : BlockTypeId

    /**
     * User-defined block type id.
     * - [id] ID of the block type in the database.
     */
    @Serializable
    @SerialName("user")
    data class User(val id: UInt) : BlockTypeId
}