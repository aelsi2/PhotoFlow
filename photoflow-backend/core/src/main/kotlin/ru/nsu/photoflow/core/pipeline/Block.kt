package ru.nsu.photoflow.core.pipeline

import kotlinx.serialization.Serializable
import ru.nsu.photoflow.core.HasKey
import ru.nsu.photoflow.core.KeyedList
import ru.nsu.photoflow.core.block_types.BlockTypeId
import ru.nsu.photoflow.core.parameters.ParamValueSet

/**
 * Block in a [Pipeline]. [id] must be unique across the pipeline.
 */
@Serializable
data class Block(
    val id: UInt,
    val position: BlockPosition,
    val typeId: BlockTypeId,
    val params: ParamValueSet,
) : HasKey<UInt> {
    /**
     * Same as [id]. Required by [HasKey]
     */
    @Deprecated(
        "Use `id` directly instead",
        ReplaceWith("id"),
        DeprecationLevel.WARNING
    )
    override val key: UInt
        get() = id
}

typealias BlockSet = KeyedList<UInt, Block>