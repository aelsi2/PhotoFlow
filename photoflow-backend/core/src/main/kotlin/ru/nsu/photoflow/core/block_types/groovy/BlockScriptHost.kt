package ru.nsu.photoflow.core.block_types.groovy

import groovy.lang.Closure
import groovy.lang.GroovyClassLoader
import groovy.lang.Script
import org.codehaus.groovy.control.CompilerConfiguration
import ru.nsu.photoflow.core.block_types.BlockInputState
import ru.nsu.photoflow.core.parameters.EnumType
import ru.nsu.photoflow.core.parameters.ParamValueSet
import ru.nsu.photoflow.core.signature.InputPortSet
import ru.nsu.photoflow.core.signature.OutputPortSet
import ru.nsu.photoflow.core.signature.ParamSchema
import java.io.Writer

class BlockScriptHost private constructor() {
    var blockMetaClosure: Closure<*>? = null
        private set
    var paramsClosure: Closure<*>? = null
        private set
    var inputsClosure: Closure<*>? = null
        private set
    var outputsClosure: Closure<*>? = null
        private set
    var runClosure: Closure<*>? = null
        private set

    abstract class ScriptBase : Script() {
        @Suppress("PropertyName")
        val Types = GroovyTypesNamespace

        fun blockType(closure: Closure<*>) {
            current().blockMetaClosure = closure
        }

        fun params(closure: Closure<*>) {
            current().paramsClosure = closure
        }

        fun inputs(closure: Closure<*>) {
            current().inputsClosure = closure
        }

        fun outputs(closure: Closure<*>) {
            current().outputsClosure = closure
        }

        fun run(closure: Closure<*>) {
            current().runClosure = closure
        }

        fun choice(closure: Closure<*>): EnumType {
            val builder = ChoiceBuilder()
            closure.delegate = builder.Dsl()
            closure.resolveStrategy = Closure.DELEGATE_FIRST
            closure.call()
            return builder.build()
        }
    }

    typealias CompiledScript = Class<out ScriptBase>

    companion object {
        private val activeHost = ThreadLocal<BlockScriptHost>()

        internal fun current(): BlockScriptHost =
            activeHost.get() ?: error("DSL block functions can only be called at the top level of a block script")

        fun compile(sourceCode: String): CompiledScript {
            val config = CompilerConfiguration().apply {
                scriptBaseClass = ScriptBase::class.java.name
            }
            val loader = GroovyClassLoader(ScriptBase::class.java.classLoader, config)

            @Suppress("UNCHECKED_CAST")
            val scriptClass = loader.parseClass(sourceCode) as CompiledScript
            return scriptClass
        }

        fun CompiledScript.run(
            outWriter: Writer = Writer.nullWriter(),
            errWriter: Writer = Writer.nullWriter(),
        ): BlockScriptHost {
            val host = BlockScriptHost()
            activeHost.set(host)
            try {
                val script = getDeclaredConstructor().newInstance()
                script.binding.setVariable("out", outWriter)
                script.binding.setVariable("err", errWriter)
                script.run()
            } finally {
                activeHost.remove()
            }
            return host
        }
    }
}