package ru.nsu.photoflow.di

import org.jetbrains.exposed.v1.core.DatabaseConfig
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.koin.dsl.module
import org.koin.dsl.onClose
import ru.nsu.photoflow.application.repository.BlockTypeRepository
import ru.nsu.photoflow.application.repository.PipelineRepository
import ru.nsu.photoflow.application.repository.RunRepository
import ru.nsu.photoflow.application.repository.TransactionRunner
import ru.nsu.photoflow.application.service.BlockTypeService
import ru.nsu.photoflow.application.service.InferenceService
import ru.nsu.photoflow.application.service.PipelineService
import ru.nsu.photoflow.application.service.RunService
import ru.nsu.photoflow.application.service.ScriptInference
import ru.nsu.photoflow.application.service.SolverService
import ru.nsu.photoflow.infrastructure.db.ExposedTransactionRunner
import ru.nsu.photoflow.infrastructure.db.databaseFile
import ru.nsu.photoflow.infrastructure.db.initializePipelineStorage
import ru.nsu.photoflow.infrastructure.execution.RunSnapshots
import ru.nsu.photoflow.infrastructure.execution.ScheduledRuns
import ru.nsu.photoflow.infrastructure.repository.SqliteBlockTypeRepository
import ru.nsu.photoflow.infrastructure.repository.SqlitePipelineRepository
import ru.nsu.photoflow.infrastructure.repository.SqliteRunRepository
import java.nio.file.Path
import java.sql.Connection

fun appModule(databaseUrl: String) =
    module {
        single(createdAtStart = true) {
            Database
                .connect(
                    url = databaseUrl,
                    driver = "org.sqlite.JDBC",
                    databaseConfig = DatabaseConfig { defaultIsolationLevel = Connection.TRANSACTION_SERIALIZABLE },
                )
        }
        single(createdAtStart = true) { initializePipelineStorage(get()) }
        single<TransactionRunner> { ExposedTransactionRunner(get()) }
        single<BlockTypeRepository> { SqliteBlockTypeRepository(get()) }
        single<PipelineRepository> { SqlitePipelineRepository(get(), get()) }
        single<RunRepository>(createdAtStart = true) { SqliteRunRepository(get()) }
        single(createdAtStart = true) {
            val file = transaction(get<Database>()) { databaseFile() }
            RunSnapshots(Path.of("$file.run-snapshots"))
        }
        single { ScheduledRuns(get(), get()) } onClose { it?.close() }
        single { RunService(get(), get(), get(), get(), get<ScheduledRuns>()) }
        single { ScriptInference() } onClose { it?.close() }
        single { InferenceService(get(), get()) }
        single { BlockTypeService(get(), get(), get(), get()) }
        single { PipelineService(get(), get(), get()) }
        single { SolverService(get(), get(), get()) }
    }
