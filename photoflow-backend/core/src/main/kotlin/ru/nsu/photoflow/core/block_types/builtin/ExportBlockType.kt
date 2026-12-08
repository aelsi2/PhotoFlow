package ru.nsu.photoflow.core.block_types.builtin

import ru.nsu.photoflow.core.artifact_types.AnyFile
import ru.nsu.photoflow.core.block_types.BlockInputState
import ru.nsu.photoflow.core.block_types.BlockType
import ru.nsu.photoflow.core.parameters.FilePathType
import ru.nsu.photoflow.core.parameters.ParamValueSet
import ru.nsu.photoflow.core.signature.BlockSignature
import ru.nsu.photoflow.core.signature.InputConstraint
import ru.nsu.photoflow.core.signature.InputPortDefinition
import ru.nsu.photoflow.core.signature.InputPortSet
import ru.nsu.photoflow.core.signature.OutputPortSet
import ru.nsu.photoflow.core.signature.ParamDefinition
import ru.nsu.photoflow.core.signature.ParamSchema
import ru.nsu.photoflow.core.signature.ValueScope

class ExportBlockType : BlockType {
    override fun getSignature(
        blockId: UInt,
        params: ParamValueSet,
        inputs: BlockInputState,
    ): BlockSignature = BlockSignature(
        name = "Export",
        isRoot = true,
        inputs = InputPortSet(
            InputPortDefinition(
                key = "file",
                label = "File",
                constraint = InputConstraint(
                    pattern = AnyFile,
                    scope = ValueScope.GLOBAL,
                ),
                required = false
            )
        ),
        outputs = OutputPortSet(),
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