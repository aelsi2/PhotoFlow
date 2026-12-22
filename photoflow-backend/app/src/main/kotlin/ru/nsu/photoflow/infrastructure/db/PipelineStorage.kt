package ru.nsu.photoflow.infrastructure.db

import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import ru.nsu.photoflow.core.pipeline.BlockSet
import ru.nsu.photoflow.core.pipeline.Pipeline
import ru.nsu.photoflow.core.pipeline.PipelineData
import ru.nsu.photoflow.core.pipeline.PipelineKey
import ru.nsu.photoflow.core.signature.ParamSchema
import ru.nsu.photoflow.infrastructure.files.PipelineFiles
import java.nio.file.Path

internal fun emptyPipelineData(name: String) = PipelineData(name, null, ParamSchema(), BlockSet(), emptySet())

fun initializePipelineStorage(database: Database): PipelineFiles =
    transaction(database) {
        SchemaUtils.create(PipelinesTable, BlockTypesTable)
        val dbFile = databaseFile()
        val files = PipelineFiles(Path.of("$dbFile.pipelines"))
        migratePipelines(files)
        files
    }

private fun JdbcTransaction.migratePipelines(files: PipelineFiles) {
    val legacy = exec("SELECT 1 FROM pragma_table_info('pipelines') WHERE name = 'version'") { !it.next() }
    if (legacy != true) return

    exec("ALTER TABLE pipelines ADD COLUMN version INTEGER NOT NULL DEFAULT 1")
    PipelinesTable.indices.flatMap { it.createStatement() }.forEach { exec(it) }
    for (row in PipelinesTable.selectAll()) {
        val key = PipelineKey(row[PipelinesTable.id].value.toUInt(), 1u)
        publish(files, Pipeline(key, emptyPipelineData(row[PipelinesTable.name])))
    }
}

internal fun JdbcTransaction.databaseFile(): String {
    val dbFile =
        exec("PRAGMA database_list") { rows ->
            check(rows.next())
            rows.getString("file")
        }
    check(!dbFile.isNullOrBlank()) { "Pipeline storage requires a file-backed SQLite database" }
    return dbFile
}
