package ru.nsu.photoflow.infrastructure.repository

import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.neq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update
import ru.nsu.photoflow.application.exception.ConflictException
import ru.nsu.photoflow.application.repository.PipelineRepository
import ru.nsu.photoflow.application.repository.PipelineUpdateResult
import ru.nsu.photoflow.core.pipeline.BlockSet
import ru.nsu.photoflow.core.pipeline.Pipeline
import ru.nsu.photoflow.core.pipeline.PipelineData
import ru.nsu.photoflow.core.pipeline.PipelineKey
import ru.nsu.photoflow.core.serialization.ModelSerializer
import ru.nsu.photoflow.core.signature.ParamSchema
import ru.nsu.photoflow.infrastructure.db.PipelinesTable

class SqlitePipelineRepository(
    private val database: Database,
) : PipelineRepository {
    private fun checkName(
        name: String,
        except: Int = 0,
    ) {
        if (PipelinesTable.selectAll().where { (PipelinesTable.name eq name) and (PipelinesTable.id neq except) }.any()) {
            throw ConflictException("Pipeline name already in use")
        }
    }

    override fun create(name: String): Pipeline =
        transaction(database) {
            checkName(name)
            val insertedId =
                PipelinesTable.insert {
                    it[PipelinesTable.name] = name
                } get PipelinesTable.id

            Pipeline(PipelineKey(insertedId.value.toUInt(), 1u), emptyData(name))
        }

    override fun update(pipeline: Pipeline): PipelineUpdateResult =
        transaction(database) {
            val id = pipeline.key.id.toInt()
            val currentVersion = pipeline.key.version.toInt()
            checkName(pipeline.data.name, id)
            val updated =
                PipelinesTable.update({ (PipelinesTable.id eq id) and (PipelinesTable.version eq currentVersion) }) {
                    it[name] = pipeline.data.name
                    it[version] = currentVersion + 1
                    it[data] = ModelSerializer.NETWORK.encodeToString(pipeline.data)
                }
            if (updated == 0) {
                if (PipelinesTable.selectAll().where { PipelinesTable.id eq id }.any()) {
                    throw ConflictException("Pipeline changed. Reload its current version before saving.")
                }
                PipelineUpdateResult.NotFound
            } else {
                PipelineUpdateResult.Success
            }
        }

    override fun findAll(): List<Pipeline> =
        transaction(database) {
            PipelinesTable.selectAll().map { it.toPipeline() }
        }

    override fun findById(id: UInt): Pipeline? =
        transaction(database) {
            PipelinesTable
                .selectAll()
                .where { PipelinesTable.id eq id.toInt() }
                .firstOrNull()
                ?.toPipeline()
        }

    override fun deleteById(id: UInt): Boolean =
        transaction(database) {
            PipelinesTable.deleteWhere { PipelinesTable.id eq id.toInt() } > 0
        }
}

private fun emptyData(name: String) = PipelineData(name, null, ParamSchema(), BlockSet(), emptySet())

private fun ResultRow.toPipeline(): Pipeline {
    val key = PipelineKey(this[PipelinesTable.id].value.toUInt(), this[PipelinesTable.version].toUInt())
    val data =
        this[PipelinesTable.data]?.let { ModelSerializer.NETWORK.decodeFromString<PipelineData>(it) }
            ?: emptyData(this[PipelinesTable.name])
    return Pipeline(key, data)
}
