package ru.nsu.photoflow.infrastructure.db

import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import ru.nsu.photoflow.application.repository.TransactionRunner

class ExposedTransactionRunner(
    private val database: Database,
) : TransactionRunner {
    override fun <T> run(block: () -> T): T = transaction(database) { block() }
}
