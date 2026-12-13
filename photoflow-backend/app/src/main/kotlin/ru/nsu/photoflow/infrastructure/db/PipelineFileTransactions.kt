package ru.nsu.photoflow.infrastructure.db

import org.jetbrains.exposed.v1.core.Transaction
import org.jetbrains.exposed.v1.core.statements.StatementInterceptor
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import ru.nsu.photoflow.core.pipeline.Pipeline
import ru.nsu.photoflow.core.pipeline.PipelineKey
import ru.nsu.photoflow.infrastructure.files.PipelineFiles

internal fun JdbcTransaction.publish(
    files: PipelineFiles,
    pipeline: Pipeline,
    previous: PipelineKey? = null,
) {
    files.save(pipeline)
    registerInterceptor(
        object : StatementInterceptor {
            override fun beforeRollback(transaction: Transaction) = files.remove(pipeline.key)
        },
    )
    if (previous != null) retire(files, previous)
}

internal fun JdbcTransaction.retire(
    files: PipelineFiles,
    key: PipelineKey,
) {
    registerInterceptor(
        object : StatementInterceptor {
            override fun afterCommit(transaction: Transaction) = files.remove(key)
        },
    )
}
