package ru.nsu.photoflow.solver

import ru.nsu.photoflow.core.block_types.BlockInputState
import ru.nsu.photoflow.core.block_types.BlockType
import ru.nsu.photoflow.core.block_types.BlockTypeId
import ru.nsu.photoflow.core.parameters.ParamValueSet
import ru.nsu.photoflow.core.signature.BlockSignature

interface CatalogBlock : BlockType {
    val id: BlockTypeId
    val isSource: Boolean get() = id == BuiltinIds.IMPORT
}

internal fun CatalogBlock.signature(
    blockId: UInt? = null,
    params: ParamValueSet = ParamValueSet(),
    inputs: BlockInputState = emptyMap(),
): BlockSignature =
    try {
        if (blockId == null) getSignature() else getSignature(blockId, params, inputs)
    } catch (cancelled: java.util.concurrent.CancellationException) {
        throw cancelled
    } catch (failure: IllegalStateException) {
        throw IllegalArgumentException("Invalid block signature for $id at block ${blockId ?: 0u}", failure)
    } catch (failure: IllegalArgumentException) {
        throw IllegalArgumentException("Invalid block signature for $id at block ${blockId ?: 0u}", failure)
    }
