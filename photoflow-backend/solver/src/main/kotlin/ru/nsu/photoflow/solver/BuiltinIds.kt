package ru.nsu.photoflow.solver

import ru.nsu.photoflow.core.block_types.BlockTypeId
import ru.nsu.photoflow.core.block_types.BuiltinBlockTypeId

internal object BuiltinIds {
    val SPLIT: BlockTypeId = BlockTypeId.Builtin(BuiltinBlockTypeId.SPLIT)
    val COLLECT: BlockTypeId = BlockTypeId.Builtin(BuiltinBlockTypeId.COLLECT)
    val IMPORT: BlockTypeId = BlockTypeId.Builtin(BuiltinBlockTypeId.IMPORT)
}
