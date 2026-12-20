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

    abstract inner class ScriptBase : Script() {
        @Suppress("PropertyName")
        val Types = GroovyTypesNamespace

        fun blockType(closure: Closure<*>) {
            blockMetaClosure = closure
        }

        fun params(closure: Closure<*>) {
            paramsClosure = closure
        }

        fun inputs(closure: Closure<*>) {
            inputsClosure = closure
        }

        fun outputs(closure: Closure<*>) {
            outputsClosure = closure
        }

        fun run(closure: Closure<*>) {
            runClosure = closure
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
        fun compile(sourceCode: String): CompiledScript {
            val config = CompilerConfiguration().apply {
                scriptBaseClass = ScriptBase::class.java.name
            }
            val loader = GroovyClassLoader(ScriptBase::class.java.classLoader, config)

            @Suppress("UNCHECKED_CAST")
            val scriptClass = loader.parseClass(sourceCode) as CompiledScript
            return scriptClass
        }

        fun CompiledScript.run(): BlockScriptHost {
            val host = BlockScriptHost()
            val script = getDeclaredConstructor(BlockScriptHost::class.java)
                .newInstance(host)
            script.run()
            return host
        }
    }
}