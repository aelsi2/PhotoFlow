package ru.nsu.photoflow.core.parameters

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import ru.nsu.photoflow.core.artifact_types.FileType

/**
 * File parameter type. Has an optional match filter by [FileType].
 * Matches all files when the filter is null.
 */
@Serializable
@SerialName("filePath")
data class FilePathType(val filter: List<FileType>?) : PrimitiveType {
    override fun isSuper(other: ParamType): Boolean {
        if (other is FilePathType) {
            if (filter == null) {
                return true
            }
            if (other.filter == null) {
                return false
            }
            return other.filter.all { otherType -> filter.any { it.isSuper(otherType) } }
        }
        return false
    }

    override fun match(value: ParamValue): Boolean {
        if (value !is FilePathValue) {
            return false
        }
        val types = filter ?: return false
        return types.any { it.match(value.value) }
    }

    companion object {
        /**
         * File path type with no filter by file type.
         */
        val DEFAULT = FilePathType(null)
    }
}

/**
 * File path parameter value.
 */
@Serializable
@SerialName("filePath")
data class FilePathValue(val value: String) : PrimitiveValue