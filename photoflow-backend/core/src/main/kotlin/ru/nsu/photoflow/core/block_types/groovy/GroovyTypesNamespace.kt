package ru.nsu.photoflow.core.block_types.groovy

import groovy.lang.GroovyObjectSupport
import groovy.lang.MissingPropertyException
import ru.nsu.photoflow.core.artifact_types.AnyFile
import ru.nsu.photoflow.core.artifact_types.AnyType
import ru.nsu.photoflow.core.artifact_types.ArtifactPattern
import ru.nsu.photoflow.core.artifact_types.BuiltinType
import ru.nsu.photoflow.core.artifact_types.FileType
import ru.nsu.photoflow.core.artifact_types.ListType

object GroovyTypesNamespace : GroovyObjectSupport() {
    private val patterns: Map<String, ArtifactPattern> = buildMap {
        for (variant in BuiltinType.entries) {
            put(variant.name, FileType.Builtin(variant))
        }
        put("NOEXT", FileType.Unknown)
        put("ANY", AnyType)
        put("FILE", AnyFile)
    }

    fun list(element: ArtifactPattern): ListType = ListType(element)
    fun custom(vararg extensions: CharSequence): FileType.User = FileType.User(
        suffixes = extensions.map { it.toString() }.toSet()
    )

    override fun getProperty(propertyName: String): Any {
        return patterns[propertyName] ?: throw MissingPropertyException(propertyName, GroovyTypesNamespace::class.java)
    }
}