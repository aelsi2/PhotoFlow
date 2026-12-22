package ru.nsu.photoflow.solver

import ru.nsu.photoflow.core.artifact_types.AnyFile
import ru.nsu.photoflow.core.artifact_types.AnyType
import ru.nsu.photoflow.core.artifact_types.ArtifactPattern
import ru.nsu.photoflow.core.artifact_types.FileType
import ru.nsu.photoflow.core.artifact_types.ListType
import ru.nsu.photoflow.core.artifact_types.UnionType
import ru.nsu.photoflow.core.parameters.BoolValue
import ru.nsu.photoflow.core.parameters.EnumValue
import ru.nsu.photoflow.core.parameters.FilePathValue
import ru.nsu.photoflow.core.parameters.ListValue
import ru.nsu.photoflow.core.parameters.NumberValue
import ru.nsu.photoflow.core.parameters.ParamBinding
import ru.nsu.photoflow.core.parameters.ParamValue
import ru.nsu.photoflow.core.parameters.StringValue
import ru.nsu.photoflow.core.signature.TypeTag

internal object TypeFormatting {
    fun formatState(state: State): String = formatPattern(state.pattern) + formatTagsSuffix(state.tags)

    fun formatGoal(
        pattern: ArtifactPattern,
        tags: Set<TypeTag>,
    ): String = formatPattern(pattern) + formatTagsSuffix(tags)

    fun formatPattern(pattern: ArtifactPattern): String =
        when (pattern) {
            is ListType -> "[${formatPattern(pattern.element)}]"
            FileType.Unknown -> "Unknown"
            is FileType.Builtin -> pattern.builtinId.name
            is FileType.User -> pattern.suffixes.joinToString("|")
            is UnionType -> pattern.types.joinToString("+") { formatPattern(it) }
            AnyType -> "Any"
            AnyFile -> "AnyFile"
        }

    fun formatTag(tag: TypeTag): String = tag.name

    fun formatParam(value: ParamValue): String =
        when (value) {
            is EnumValue -> value.value
            is StringValue -> value.value
            is BoolValue -> value.value.toString()
            is NumberValue -> value.value.toString()
            is FilePathValue -> value.value
            is ParamBinding -> "@${value.targetKey}"
            is ListValue -> value.value.joinToString(", ", "[", "]") { formatParam(it) }
        }

    fun describeSegment(segment: MoveSequence): String =
        if (segment.isEmpty()) "(no steps)" else segment.joinToString(" -> ") { it.describe() }

    private fun formatTagsSuffix(tags: Set<TypeTag>): String =
        if (tags.isEmpty()) "" else " " + tags.joinToString(", ", "[", "]") { formatTag(it) }
}
