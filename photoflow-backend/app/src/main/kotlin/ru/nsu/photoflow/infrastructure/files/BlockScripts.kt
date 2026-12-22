package ru.nsu.photoflow.infrastructure.files

import org.jetbrains.exposed.v1.core.Transaction
import org.jetbrains.exposed.v1.core.statements.StatementInterceptor
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.slf4j.LoggerFactory
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardOpenOption.SYNC

internal class BlockScripts(
    private val directory: Path,
) {
    private fun path(
        id: Int,
        version: Int,
    ) = directory.resolve("$id-$version.groovy")

    fun read(
        id: Int,
        version: Int,
    ) = Files.readString(path(id, version))

    fun save(
        tx: JdbcTransaction,
        id: Int,
        version: Int,
        source: String,
    ) {
        Files.createDirectories(directory)
        val file = path(id, version)
        val temp = Files.createTempFile(directory, "block-", ".tmp")
        try {
            Files.writeString(temp, source, SYNC)
            Files.move(temp, file, ATOMIC_MOVE)
            tx.registerInterceptor(
                object : StatementInterceptor {
                    override fun beforeRollback(transaction: Transaction) = remove(file)
                },
            )
        } finally {
            remove(temp)
        }
    }

    fun retire(
        tx: JdbcTransaction,
        id: Int,
        version: Int,
    ) {
        tx.registerInterceptor(
            object : StatementInterceptor {
                override fun afterCommit(transaction: Transaction) = remove(path(id, version))
            },
        )
    }

    private fun remove(file: Path) {
        try {
            Files.deleteIfExists(file)
        } catch (e: IOException) {
            LoggerFactory.getLogger(javaClass).warn("Could not remove unused script {}", file, e)
        }
    }
}
