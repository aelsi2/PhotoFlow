package ru.nsu.photoflow.core.block_types.builtin

import ru.nsu.photoflow.core.artifact_types.AnyType
import ru.nsu.photoflow.core.artifact_types.ListType
import ru.nsu.photoflow.core.block_types.BlockInputState
import ru.nsu.photoflow.core.block_types.BlockType
import ru.nsu.photoflow.core.parameters.ParamValueSet
import ru.nsu.photoflow.core.signature.BlockSignature
import ru.nsu.photoflow.core.signature.InputConstraint
import ru.nsu.photoflow.core.signature.InputPortDefinition
import ru.nsu.photoflow.core.signature.InputPortSet
import ru.nsu.photoflow.core.signature.OutputPortDefinition
import ru.nsu.photoflow.core.signature.OutputPortSet
import ru.nsu.photoflow.core.signature.OutputType
import ru.nsu.photoflow.core.signature.ParamSchema

class CollectBlockType : BlockType {
    override fun getSignature(
        blockId: UInt,
        params: ParamValueSet,
        inputs: BlockInputState,
    ): BlockSignature = BlockSignature(
        name = "Collect",
        isRoot = false,
        inputs = InputPortSet(
            InputPortDefinition(
                key = "item",
                label = "Item",
                constraint = InputConstraint(
                    pattern = AnyType,
                ),
                required = true
            )
        ),
        outputs = OutputPortSet(
            OutputPortDefinition(
                key = "group",
                label = "Group",
                type = inputs["item"].let { item ->
                    if (item == null) {
                        return@let OutputType(ListType(AnyType))
                    }
                    return@let OutputType(
                        pattern = ListType(item.pattern),
                        tags = item.tags,
                        scope = item.scope.pop()
                    )
                }
            )
        ),
        params = ParamSchema()
    )
}