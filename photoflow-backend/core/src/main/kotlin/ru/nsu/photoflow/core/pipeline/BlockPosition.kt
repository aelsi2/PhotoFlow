package ru.nsu.photoflow.core.pipeline

import kotlinx.serialization.Serializable

/**
 * A block's Cartesian coordinates on the pipeline plane relative to some center point.
 */
@Serializable
data class BlockPosition(val x: Double, val y: Double) {
    operator fun plus(other: BlockPosition): BlockPosition = BlockPosition(x + other.x, y + other.y)
    operator fun minus(other: BlockPosition) = BlockPosition(x - other.x, y - other.y)
    operator fun unaryMinus() = BlockPosition(-x, -y)
    operator fun unaryPlus() = this
    operator fun times(factor: Double) = BlockPosition(x * factor, y * factor)
    operator fun div(divisor: Double) = BlockPosition(x / divisor, y / divisor)
}
