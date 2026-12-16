package ru.nsu.photoflow.core.pipeline

import kotlinx.serialization.Serializable
import ru.nsu.photoflow.core.block_types.BlockTypeId
import ru.nsu.photoflow.core.signature.ParamSchema

/**
 * Pipeline data object saved to disk and sent over the network.
 * - [name] The human-readable name of the pipeline.
 * - [directory] The directory used as the working directory when running the pipeline.
 *               A cache directory is created in this directory.
 * - [params] The parameters the user has to specify when running the pipeline.
 * - [blocks] The set of blocks in this pipeline.
 * - [connections] The set of block connections in this pipeline.
 */
@Serializable
data class PipelineData(
    val name: String,
    val directory: String?,
    val params: ParamSchema,
    val blocks: BlockSet,
    val connections: Set<Connection>,
) {
    init {
        require(params.all { !it.bindable }) {
            "Pipeline parameters cannot be bindable"
        }
    }

    /**
     * Sorts the blocks in the pipeline graph topologically. Returns a list of [BlockState] where the block
     * with the lowest index has no dependencies, and the block with the highest index has the greatest dependency depth.
     *
     * Throws [IllegalStateException] on errors.
     */
    fun topoSort(): List<BlockState> = TopoSort(this).resultOrThrow()

    /**
     * Collects the IDs of all block types used in this pipeline.
     */
    fun collectBlockTypes(): Set<BlockTypeId> = blocks.map { it.typeId }.toSet()
}