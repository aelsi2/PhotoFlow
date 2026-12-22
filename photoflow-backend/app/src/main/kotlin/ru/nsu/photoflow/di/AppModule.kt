package ru.nsu.photoflow.di

import org.jetbrains.exposed.v1.core.DatabaseConfig
import org.jetbrains.exposed.v1.jdbc.Database
import org.koin.dsl.module
import ru.nsu.photoflow.application.repository.PipelineRepository
import ru.nsu.photoflow.application.service.PipelineService
import ru.nsu.photoflow.core.block_types.registry.BuiltInBlockTypeRegistry
import ru.nsu.photoflow.infrastructure.db.initializePipelineStorage
import ru.nsu.photoflow.infrastructure.repository.SqlitePipelineRepository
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
        single<PipelineRepository> { SqlitePipelineRepository(get(), get()) }
        single { PipelineService(get(), BuiltInBlockTypeRegistry) }
    }
