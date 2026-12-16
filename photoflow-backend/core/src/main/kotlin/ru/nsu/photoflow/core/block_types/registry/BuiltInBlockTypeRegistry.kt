package ru.nsu.photoflow.core.block_types.registry

import ru.nsu.photoflow.core.block_types.BlockTypeId
import ru.nsu.photoflow.core.block_types.BuiltinBlockTypeId
import ru.nsu.photoflow.core.block_types.builtin.CastBlockType
import ru.nsu.photoflow.core.block_types.builtin.CollectBlockType
import ru.nsu.photoflow.core.block_types.builtin.ExportBlockType
import ru.nsu.photoflow.core.block_types.builtin.ImportBlockType
import ru.nsu.photoflow.core.block_types.builtin.SplitBlockType

/**
 * A registry of built-in block types.
 */
object BuiltInBlockTypeRegistry : BlockTypeRegistry by MapBlockTypeRegistry(
    BlockTypeId.Builtin(BuiltinBlockTypeId.SPLIT) to SplitBlockType(),
    BlockTypeId.Builtin(BuiltinBlockTypeId.COLLECT) to CollectBlockType(),
    BlockTypeId.Builtin(BuiltinBlockTypeId.IMPORT) to ImportBlockType(),
    BlockTypeId.Builtin(BuiltinBlockTypeId.EXPORT) to ExportBlockType(),
    BlockTypeId.Builtin(BuiltinBlockTypeId.CAST) to CastBlockType(),
)