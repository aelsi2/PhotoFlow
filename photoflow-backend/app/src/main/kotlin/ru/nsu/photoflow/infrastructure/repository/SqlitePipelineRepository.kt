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
import ru.nsu.photoflow.core.serialization.ModelSerializer
import ru.nsu.photoflow.domain.model.Pipeline
import ru.nsu.photoflow.domain.model.PipelineName
import ru.nsu.photoflow.domain.repository.PipelineRepository
import ru.nsu.photoflow.domain.repository.PipelineUpdateResult
import ru.nsu.photoflow.infrastructure.db.PipelinesTable

class SqlitePipelineRepository(
    private val database: Database,
) : PipelineRepository {
    private fun checkName(
        name: PipelineName,
        except: Int = 0,
    ) {
        if (PipelinesTable.selectAll().where { (PipelinesTable.name eq name.value) and (PipelinesTable.id neq except) }.any()) {
            throw ConflictException("Pipeline name already in use")
        }
    }

    override fun create(name: PipelineName): Pipeline =
        transaction(database) {
            checkName(name)
            val insertedId =
                PipelinesTable.insert {
                    it[PipelinesTable.name] = name.value
                } get PipelinesTable.id

            Pipeline(id = insertedId.value, name = name)
        }

    override fun update(pipeline: Pipeline): PipelineUpdateResult =
        transaction(database) {
            checkName(pipeline.name, pipeline.id)
            val updated =
                PipelinesTable.update({ (PipelinesTable.id eq pipeline.id) and (PipelinesTable.version eq pipeline.version) }) {
                    it[name] = pipeline.name.value
                    it[version] = pipeline.version + 1
                    it[data] = ModelSerializer.NETWORK.encodeToString(pipeline.data)
                }
            if (updated == 0) {
                if (PipelinesTable.selectAll().where { PipelinesTable.id eq pipeline.id }.any()) {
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

    override fun findById(id: Int): Pipeline? =
        transaction(database) {
            PipelinesTable
                .selectAll()
                .where { PipelinesTable.id eq id }
                .firstOrNull()
                ?.toPipeline()
        }

    override fun deleteById(id: Int): Boolean =
        transaction(database) {
            PipelinesTable.deleteWhere { PipelinesTable.id eq id } > 0
        }
}

private fun ResultRow.toPipeline(): Pipeline {
    val pipeline =
        Pipeline(
            id = this[PipelinesTable.id].value,
            name = PipelineName(this[PipelinesTable.name]),
            version = this[PipelinesTable.version],
        )
    val json = this[PipelinesTable.data] ?: return pipeline
    return pipeline.copy(data = ModelSerializer.NETWORK.decodeFromString(json))
}
