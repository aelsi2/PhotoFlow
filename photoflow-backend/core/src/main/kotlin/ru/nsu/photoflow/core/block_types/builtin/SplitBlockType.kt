package ru.nsu.photoflow.core.block_types.builtin

import ru.nsu.photoflow.core.artifact_types.AnyType
import ru.nsu.photoflow.core.artifact_types.ListType
import ru.nsu.photoflow.core.block_types.BlockInputState
import ru.nsu.photoflow.core.block_types.BlockType
import ru.nsu.photoflow.core.parameters.ParamValueSet
import ru.nsu.photoflow.core.signature.*

class SplitBlockType : BlockType {
    override fun getSignature(
        blockId: UInt,
        params: ParamValueSet,
        inputs: BlockInputState,
    ): BlockSignature = BlockSignature(
        name = "Split",
        isRoot = false,
        inputs = InputPortSet(
            InputPortDefinition(
                key = "group",
                label = "Group",
                constraint = InputConstraint(
                    pattern = ListType(AnyType),
                ),
                required = true
            )
        ),
        outputs = OutputPortSet(
            OutputPortDefinition(
                key = "element",
                label = "Element",
                type = inputs["group"].let { group ->
                    if (group?.pattern !is ListType) {
                        return@let OutputType(AnyType)
                    }
                    return@let OutputType(
                        pattern = group.pattern.element,
                        tags = group.tags,
                        scope = group.scope.push(blockId)
                    )
                }
            )
        ),
        params = ParamSchema()
    )
}