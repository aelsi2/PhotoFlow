package ru.nsu.photoflow.core.block_types.groovy

import groovy.lang.Closure

object EmptyClosure : Closure<Any>(null) {
    fun doCall(args: Any?): Any? = null
}
