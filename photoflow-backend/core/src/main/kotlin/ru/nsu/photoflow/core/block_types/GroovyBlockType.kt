package ru.nsu.photoflow.core.block_types

import ru.nsu.photoflow.core.block_types.groovy.BlockInputsBuilder
import ru.nsu.photoflow.core.block_types.groovy.BlockMetaBuilder
import ru.nsu.photoflow.core.block_types.groovy.BlockOutputsBuilder
import ru.nsu.photoflow.core.block_types.groovy.BlockParamsBuilder
import ru.nsu.photoflow.core.block_types.groovy.BlockScriptHost
import ru.nsu.photoflow.core.block_types.groovy.BlockScriptHost.Companion.run
import ru.nsu.photoflow.core.block_types.groovy.EmptyClosure
import ru.nsu.photoflow.core.parameters.ParamValueSet
import ru.nsu.photoflow.core.signature.BlockSignature

class GroovyBlockType(private val compiledScript: BlockScriptHost.CompiledScript) : BlockType {
    override fun getSignature(
        blockId: UInt,
        params: ParamValueSet,
        inputs: BlockInputState
    ): BlockSignature {
        val host = compiledScript.run()

        val blockMeta = BlockMetaBuilder().apply(host.blockMetaClosure ?: EmptyClosure).build()
        val newParams = BlockParamsBuilder(params).apply(host.paramsClosure ?: EmptyClosure).build()
        val newInputs = BlockInputsBuilder(params, inputs).apply(host.inputsClosure ?: EmptyClosure).build()
        val newOutputs = BlockOutputsBuilder(params, inputs, newInputs)
            .apply(host.outputsClosure ?: EmptyClosure).build()

        return BlockSignature(
            name = blockMeta.name,
            isRoot = blockMeta.isRoot,
            params = newParams,
            inputs = newInputs,
            outputs = newOutputs,
        )
    }
}