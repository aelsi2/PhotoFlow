package ru.nsu.photoflow.core.block_types.builtin

import ru.nsu.photoflow.core.artifact_types.AnyFile
import ru.nsu.photoflow.core.artifact_types.ArtifactPattern
import ru.nsu.photoflow.core.artifact_types.BuiltinType
import ru.nsu.photoflow.core.artifact_types.FileType
import ru.nsu.photoflow.core.block_types.BlockInputState
import ru.nsu.photoflow.core.block_types.BlockType
import ru.nsu.photoflow.core.parameters.EnumType
import ru.nsu.photoflow.core.parameters.EnumValue
import ru.nsu.photoflow.core.parameters.EnumVariantInfo
import ru.nsu.photoflow.core.parameters.ParamBinding
import ru.nsu.photoflow.core.parameters.ParamValue
import ru.nsu.photoflow.core.parameters.ParamValueSet
import ru.nsu.photoflow.core.signature.*

class CastBlockType : BlockType {
    override fun getSignature(
        blockId: UInt,
        params: ParamValueSet,
        inputs: BlockInputState,
    ) = BlockSignature(
        name = "Cast",
        isRoot = false,
        inputs = InputPortSet(
            InputPortDefinition(
                key = "in",
                label = "In",
                constraint = InputConstraint(
                    pattern = AnyFile,
                ),
                required = true
            )
        ),
        outputs = OutputPortSet(
            OutputPortDefinition(
                key = "out",
                label = "Out",
                type = OutputType(
                    pattern = getPattern(params["type"]),
                    tags = inputs["in"]?.tags ?: setOf(),
                    scope = inputs["in"]?.scope ?: ValueScope.GLOBAL
                )
            )
        ),
        params = ParamSchema(
            ParamDefinition(
                key = "type",
                label = "Type",
                type = CHOICE_ENUM,
                defaultValue = DEFAULT_CHOICE,
                bindable = true,
            )
        )
    )

    companion object {
        private val ENUM_TO_TYPE: Map<EnumValue, BuiltinType> =
            BuiltinType.entries.associateBy { EnumValue(it.suffixes.first()) }
        private val DEFAULT_CHOICE = ENUM_TO_TYPE.keys.first()
        private val CHOICE_ENUM = EnumType(ENUM_TO_TYPE.keys.map { EnumVariantInfo.from(it) })

        private fun getPattern(param: ParamValue?): ArtifactPattern {
            if (param is ParamBinding) {
                return AnyFile
            }
            return FileType.Builtin(ENUM_TO_TYPE[param as? EnumValue] ?: ENUM_TO_TYPE[DEFAULT_CHOICE]!!)
        }
    }
}