package ru.nsu.photoflow.infrastructure.db

import org.jetbrains.exposed.v1.core.dao.id.IntIdTable

object BlockTypesTable : IntIdTable("block_types") {
    val name = text("name").uniqueIndex()
    val version = integer("version").default(1)
    val signature = text("signature")
    val action = text("action").nullable()
}
