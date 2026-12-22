package ru.nsu.photoflow.solver

import ru.nsu.photoflow.core.block_types.BlockTypeId
import ru.nsu.photoflow.core.parameters.ParamValue

enum class MoveKind {
    BLOCK,
    SPLIT,
    COLLECT,
}

data class Move(
    val kind: MoveKind,
    val typeId: BlockTypeId,
    val typeName: String = "",
    val params: Map<String, ParamValue> = emptyMap(),
    val portFrom: String = "",
    val portTo: String = "",
) {
    fun describe(): String =
        when (kind) {
            MoveKind.SPLIT -> "split"
            MoveKind.COLLECT -> "collect"
            MoveKind.BLOCK -> describeBlock()
        }

    private fun describeBlock(): String {
        if (params.isEmpty()) return typeName
        val args =
            params.entries.joinToString(", ") { (key, value) ->
                "$key=${TypeFormatting.formatParam(value)}"
            }
        return "$typeName($args)"
    }
}
