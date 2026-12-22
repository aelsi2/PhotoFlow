package ru.nsu.photoflow.core.block_types.groovy

import groovy.lang.Closure
import groovy.lang.GroovyClassLoader
import groovy.lang.Script
import org.codehaus.groovy.control.CompilerConfiguration
import ru.nsu.photoflow.core.parameters.EnumType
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
            val current = current()
            check(current.blockMetaClosure == null) { "Duplicate 'blockType' section" }
            current.blockMetaClosure = closure
        }

        fun params(closure: Closure<*>) {
            val current = current()
            check(current.paramsClosure == null) { "Duplicate 'params' section" }
            current.paramsClosure = closure
        }

        fun inputs(closure: Closure<*>) {
            val current = current()
            check(current.inputsClosure == null) { "Duplicate 'inputs' section" }
            current.inputsClosure = closure
        }

        fun outputs(closure: Closure<*>) {
            val current = current()
            check(current.outputsClosure == null) { "Duplicate 'outputs' section" }
            current.outputsClosure = closure
        }

        fun run(closure: Closure<*>) {
            val current = current()
            check(current.runClosure == null) { "Duplicate 'run' section" }
            current.runClosure = closure
        }

        fun choice(closure: Closure<*>): EnumType {
            val builder = ChoiceBuilder()
            closure.delegate = builder.Dsl()
            closure.resolveStrategy = Closure.DELEGATE_FIRST
            closure.call()
            return builder.build()
        }
    }

    class CompiledScript(
        private val scriptClass: Class<out ScriptBase>,
        val sourceCode: String,
    ) {
        fun run(
            outWriter: Writer = Writer.nullWriter(),
            errWriter: Writer = Writer.nullWriter(),
        ): BlockScriptHost {
            val host = BlockScriptHost()
            activeHost.set(host)
            try {
                val script = scriptClass.getDeclaredConstructor().newInstance()
                script.binding.setVariable("out", outWriter)
                script.binding.setVariable("err", errWriter)
                script.run()
            } finally {
                activeHost.remove()
            }
            return host
        }
    }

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
            val scriptClass = loader.parseClass(sourceCode) as Class<out ScriptBase>
            val compiledScript = CompiledScript(scriptClass, sourceCode)
            return compiledScript
        }
    }
}