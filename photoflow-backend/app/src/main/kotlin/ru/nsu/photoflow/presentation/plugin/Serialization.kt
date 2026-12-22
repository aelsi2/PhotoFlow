package ru.nsu.photoflow.presentation.plugin

import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import ru.nsu.photoflow.core.serialization.ModelSerializer

fun Application.configureSerialization() {
    install(ContentNegotiation) {
        json(ModelSerializer.NETWORK)
    }
}
