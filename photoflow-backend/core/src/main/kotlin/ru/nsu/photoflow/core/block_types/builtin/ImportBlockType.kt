package ru.nsu.photoflow.core.block_types.builtin

import ru.nsu.photoflow.core.artifact_types.AnyFile
import ru.nsu.photoflow.core.block_types.BlockInputState
import ru.nsu.photoflow.core.block_types.BlockType
import ru.nsu.photoflow.core.parameters.FilePathType
import ru.nsu.photoflow.core.parameters.ParamValueSet
import ru.nsu.photoflow.core.signature.*

class ImportBlockType : BlockType {
    override fun getSignature(
        blockId: UInt,
        params: ParamValueSet,
        inputs: BlockInputState,
    ): BlockSignature = BlockSignature(
        name = "Import",
        isRoot = false,
        inputs = InputPortSet(),
        outputs = OutputPortSet(
            OutputPortDefinition(
                key = "file",
                label = "File",
                type = OutputType(
                    pattern = AnyFile,
                )
            )
        ),
        params = ParamSchema(
            ParamDefinition(
                key = "path",
                label = "Path",
                type = FilePathType.DEFAULT,
                defaultValue = null,
                bindable = true,
            )
        )
    )
}