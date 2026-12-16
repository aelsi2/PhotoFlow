package ru.nsu.photoflow.infrastructure.db

import org.jetbrains.exposed.v1.core.dao.id.IntIdTable

object PipelinesTable : IntIdTable("pipelines") {
    val version = integer("version").default(1)
}
