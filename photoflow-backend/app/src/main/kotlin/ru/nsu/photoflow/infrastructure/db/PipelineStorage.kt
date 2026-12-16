package ru.nsu.photoflow.infrastructure.db

import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import ru.nsu.photoflow.core.pipeline.BlockSet
import ru.nsu.photoflow.core.pipeline.Pipeline
import ru.nsu.photoflow.core.pipeline.PipelineData
import ru.nsu.photoflow.core.pipeline.PipelineKey
import ru.nsu.photoflow.core.serialization.ModelSerializer
import ru.nsu.photoflow.core.signature.ParamSchema
import ru.nsu.photoflow.infrastructure.files.PipelineFiles
import java.nio.file.Path

internal fun emptyPipelineData(name: String) = PipelineData(name, null, ParamSchema(), BlockSet(), emptySet())

fun initializePipelineStorage(database: Database): PipelineFiles =
    transaction(database) {
        SchemaUtils.create(PipelinesTable, BlockTypesTable)
        val dbFile =
            exec("PRAGMA database_list") { rows ->
                check(rows.next())
                rows.getString("file")
            }
        check(!dbFile.isNullOrBlank()) { "Pipeline storage requires a file-backed SQLite database" }
        val files = PipelineFiles(Path.of("$dbFile.pipelines"))
        migratePipelines(files)
        files
    }

private fun JdbcTransaction.migratePipelines(files: PipelineFiles) {
    val columns =
        exec("PRAGMA table_info(pipelines)") { rows ->
            buildSet { while (rows.next()) add(rows.getString("name")) }
        }.orEmpty()
    if ("name" !in columns) return
    if ("version" !in columns) exec("ALTER TABLE pipelines ADD COLUMN version INTEGER NOT NULL DEFAULT 1")
    exec("UPDATE pipelines SET version = version WHERE 0")
    val data = if ("data" in columns) "data" else "NULL AS data"
    exec("SELECT id, version, name, $data FROM pipelines") { rows ->
        while (rows.next()) {
            val key = PipelineKey(rows.getInt("id").toUInt(), rows.getInt("version").toUInt())
            val content =
                rows.getString("data")?.let { ModelSerializer.NETWORK.decodeFromString<PipelineData>(it) }
                    ?: emptyPipelineData(rows.getString("name"))
            publish(files, Pipeline(key, content))
        }
    }
    if ("data" in columns) exec("ALTER TABLE pipelines DROP COLUMN data")
    exec("ALTER TABLE pipelines DROP COLUMN name")
}
