package ru.nsu.photoflow.core.block_types.groovy

import groovy.lang.Closure
import ru.nsu.photoflow.core.artifact_types.AnyType
import ru.nsu.photoflow.core.artifact_types.ArtifactPattern
import ru.nsu.photoflow.core.block_types.BlockInputState
import ru.nsu.photoflow.core.block_types.mostNestedScope
import ru.nsu.photoflow.core.parameters.ParamValue.Companion.toRaw
import ru.nsu.photoflow.core.parameters.ParamValueSet
import ru.nsu.photoflow.core.signature.*

class BlockOutputsBuilder(params: ParamValueSet, inputs: BlockInputState, resolvedInputs: InputPortSet) {
    private val previousParams = params.mapValues { (_, value) -> value.toRaw() }
    private val outputScope = inputs.mostNestedScope() ?: ValueScope.GLOBAL
    private val inputs = resolvedInputs.byKey.mapValues { (_, value) -> PreviousInputPort.fromDefinition(value) } +
            inputs.mapValues { (_, value) -> PreviousInputPort.fromOutputType(value) }

    private val portBuilders = ArrayList<OutputPortBuilder>()

    inner class Dsl {
        val params: Map<String, Any>
            get() = this@BlockOutputsBuilder.previousParams
        val inputs: Map<String, PreviousInputPort>
            get() = this@BlockOutputsBuilder.inputs

        fun output(key: CharSequence): OutputPortBuilder.Dsl {
            val key = key.toString()
            require(portBuilders.none { it.key == key }) { "Duplicate output ports" }
            val portBuilder = OutputPortBuilder(key, outputScope)
            portBuilders.addLast(portBuilder)
            return portBuilder.Dsl()
        }
    }

    fun build() = OutputPortSet(portBuilders.map(OutputPortBuilder::build))
    fun apply(closure: Closure<*>) = apply {
        closure.delegate = Dsl()
        closure.resolveStrategy = Closure.DELEGATE_FIRST
        closure.call()
    }
}

class OutputPortBuilder(val key: String, private val outputScope: ValueScope) {
    private var label: String = key
    private var pattern: ArtifactPattern = AnyType
    private val outputTags = HashSet<TypeTag>()

    inner class Dsl {
        fun display(label: CharSequence) = apply { this@OutputPortBuilder.label = label.toString() }
        fun type(type: ArtifactPattern) = apply { this@OutputPortBuilder.pattern = type }
        fun tags(closure: Closure<*>) = apply {
            closure.delegate = OutputTagDsl()
            closure.resolveStrategy = Closure.DELEGATE_FIRST
            closure.call()
        }
    }

    inner class OutputTagDsl {
        fun with(tag: CharSequence) {
            outputTags.add(TypeTag(tag.toString()))
        }

        fun with(vararg tags: CharSequence) {
            for (tag in tags) {
                outputTags.add(TypeTag(tag.toString()))
            }
        }

        fun with(tags: Iterable<CharSequence>) {
            for (tag in tags) {
                outputTags.add(TypeTag(tag.toString()))
            }
        }
    }

    fun build() = OutputPortDefinition(
        key = key,
        label = label,
        type = OutputType(
            pattern = pattern,
            tags = outputTags,
            scope = outputScope,
        ),
    )
}
