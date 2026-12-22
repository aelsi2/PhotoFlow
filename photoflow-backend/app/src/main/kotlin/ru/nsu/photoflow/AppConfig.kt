package ru.nsu.photoflow

import kotlinx.serialization.Serializable

@Serializable
data class AppConfig(
    val server: ServerConfig = ServerConfig(),
    val database: DbConfig = DbConfig(),
)

private const val MAX_PORT = 65_535

@Serializable
data class ServerConfig(
    val host: String = "0.0.0.0",
    val port: Int = 8080,
) {
    init {
        require(port in 1..MAX_PORT) { "Port must be in 1..$MAX_PORT, got $port" }
    }
}

@Serializable
data class DbConfig(
    val url: String = "jdbc:sqlite:pipelines.db",
)
