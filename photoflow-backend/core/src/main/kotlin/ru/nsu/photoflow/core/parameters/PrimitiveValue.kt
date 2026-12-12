package ru.nsu.photoflow.core.parameters

import kotlinx.serialization.Serializable

/**
 * Type of primitive values.
 */
@Serializable
sealed interface PrimitiveType : ParamType;

/**
 * Marker interface for primitive parameter values that don't consist of other values.
 */
@Serializable
sealed interface PrimitiveValue : ParamValue