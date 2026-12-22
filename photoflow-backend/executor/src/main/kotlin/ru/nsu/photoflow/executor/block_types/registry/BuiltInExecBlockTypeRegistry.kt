package ru.nsu.photoflow.executor.block_types.registry

import ru.nsu.photoflow.core.block_types.BlockTypeId
import ru.nsu.photoflow.core.block_types.BuiltinBlockTypeId
import ru.nsu.photoflow.executor.block_types.builtin.*

/**
 * A registry of built-in block types.
 */
object BuiltInExecBlockTypeRegistry : ExecBlockTypeRegistry by MapExecBlockTypeRegistry(
    BlockTypeId.Builtin(BuiltinBlockTypeId.SPLIT) to SplitExecBlockType,
    BlockTypeId.Builtin(BuiltinBlockTypeId.COLLECT) to CollectExecBlockType,
    BlockTypeId.Builtin(BuiltinBlockTypeId.IMPORT) to ImportExecBlockType,
    BlockTypeId.Builtin(BuiltinBlockTypeId.EXPORT) to ExportExecBlockType,
    BlockTypeId.Builtin(BuiltinBlockTypeId.CAST) to CastExecBlockType,
)