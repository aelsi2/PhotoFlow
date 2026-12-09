package ru.nsu.photoflow.core.signature

import kotlinx.serialization.Serializable

/**
 * Metadata object attached to output types used to do additional filtering.
 * Usually denotes a transformation the file has undergone.
 */
@Serializable
@JvmInline
value class TypeTag(val name: String)