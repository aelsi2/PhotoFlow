package ru.nsu.photoflow.core.block_types.groovy

import groovy.lang.Closure

class BlockMetaBuilder {
    private var name: String = "Unnamed Block"
    private var isRoot: Boolean = false

    inner class Dsl {
        fun name(value: String) {
            name = value
        }

        fun root(value: Boolean = true) {
            isRoot = value
        }
    }

    fun build() = BlockMetadata(name, isRoot)
    fun apply(closure: Closure<*>) = apply {
        closure.delegate = Dsl()
        closure.resolveStrategy = Closure.DELEGATE_FIRST
        closure.call()
    }
}