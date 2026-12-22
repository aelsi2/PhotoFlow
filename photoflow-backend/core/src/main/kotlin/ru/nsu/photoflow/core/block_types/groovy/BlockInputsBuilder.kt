package ru.nsu.photoflow.core.block_types.groovy

import groovy.lang.Closure
import ru.nsu.photoflow.core.artifact_types.AnyType
import ru.nsu.photoflow.core.artifact_types.ArtifactPattern
import ru.nsu.photoflow.core.block_types.BlockInputState
import ru.nsu.photoflow.core.block_types.mostNestedScope
import ru.nsu.photoflow.core.parameters.ParamValue.Companion.toRaw
import ru.nsu.photoflow.core.parameters.ParamValueSet
import ru.nsu.photoflow.core.signature.*

class BlockInputsBuilder(params: ParamValueSet, inputs: BlockInputState) {
    private val previousParams = params.mapValues { (_, value) -> value.toRaw() }
    private val mostNestedScope = inputs.mostNestedScope()
    private val previousInputs = inputs.mapValues { (_, value) -> PreviousInputPort.fromOutputType(value) }

    private val portBuilders = ArrayList<InputPortBuilder>()

    inner class Dsl {
        val params: Map<String, Any>
            get() = previousParams
        val inputs: Map<String, PreviousInputPort>
            get() = portBuilders.associate { it.key to it.buildPrevious() } + this@BlockInputsBuilder.previousInputs

        fun input(key: CharSequence): InputPortBuilder.Dsl {
            val key = key.toString()
            require(portBuilders.none { it.key == key }) { "Duplicate input ports" }
            val portBuilder = InputPortBuilder(key, mostNestedScope)
            portBuilders.addLast(portBuilder)
            return portBuilder.Dsl()
        }
    }

    fun build() = InputPortSet(portBuilders.map(InputPortBuilder::build))
    fun apply(closure: Closure<*>) = apply {
        closure.delegate = Dsl()
        closure.resolveStrategy = Closure.DELEGATE_FIRST
        closure.call()
    }
}

class InputPortBuilder(val key: String, private val mostNestedScope: ValueScope?) {
    private var label: String = key
    private var required: Boolean = true
    private var pattern: ArtifactPattern = AnyType
    private val requiredTags = HashSet<TypeTag>()
    private val prohibitedTags = HashSet<TypeTag>()

    inner class Dsl {
        fun display(label: CharSequence) = apply { this@InputPortBuilder.label = label.toString() }
        fun required(value: Boolean) = apply { this@InputPortBuilder.required = value }
        fun type(type: ArtifactPattern) = apply { this@InputPortBuilder.pattern = type }
        fun tags(closure: Closure<*>) = apply {
            closure.delegate = InputTagDsl()
            closure.resolveStrategy = Closure.DELEGATE_FIRST
            closure.call()
        }
    }

    inner class InputTagDsl {
        fun require(tag: CharSequence) {
            requiredTags.add(TypeTag(tag.toString()))
        }

        fun require(tags: Iterable<CharSequence>) {
            for (tag in tags) {
                requiredTags.add(TypeTag(tag.toString()))
            }
        }

        fun require(vararg tags: CharSequence) {
            for (tag in tags) {
                requiredTags.add(TypeTag(tag.toString()))
            }
        }

        fun exclude(tag: CharSequence) {
            prohibitedTags.add(TypeTag(tag.toString()))
        }

        fun exclude(tags: Iterable<CharSequence>) {
            for (tag in tags) {
                prohibitedTags.add(TypeTag(tag.toString()))
            }
        }

        fun exclude(vararg tags: CharSequence) {
            for (tag in tags) {
                prohibitedTags.add(TypeTag(tag.toString()))
            }
        }
    }

    fun build() = InputPortDefinition(
        key = key,
        label = label,
        constraint = InputConstraint(
            pattern = pattern,
            requiredTags = requiredTags,
            prohibitedTags = prohibitedTags,
            scope = mostNestedScope,
        ),
        required = required
    )

    fun buildPrevious() = PreviousInputPort(pattern, setOf(), false)
}
