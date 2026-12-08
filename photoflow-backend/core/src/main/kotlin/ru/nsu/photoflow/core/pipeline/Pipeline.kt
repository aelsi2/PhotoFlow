package ru.nsu.photoflow.core.pipeline

import kotlinx.serialization.Serializable
import ru.nsu.photoflow.core.signature.ParamSchema

/**
 * Main pipeline object saved to disk and sent over the network.
 * - [id] The unique id of the pipeline database entry.
 * - [version] The version of the pipeline file. Incremented on each save.
 * - [name] The human-readable name of the pipeline.
 * - [directory] The directory used as the working directory when running the pipeline.
 *               A cache directory is created in this directory.
 * - [params] The parameters the user has to specify when running the pipeline.
 * - [blocks] The set of blocks in this pipeline.
 * - [connections] The set of block connections in this pipeline.
 */
@Serializable
data class Pipeline(
    val id: UInt,
    val version: UInt,
    val name: String,
    val directory: String?,
    val params: ParamSchema,
    val blocks: BlockSet,
    val connections: Set<Connection>,
)