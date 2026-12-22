package ru.nsu.photoflow.presentation.route

import io.ktor.server.application.ApplicationCall
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.request.receive

internal suspend inline fun <reified T : Any> ApplicationCall.receiveModel(): T =
    try {
        receive<T>()
    } catch (e: IllegalArgumentException) {
        throw BadRequestException("Invalid request model", e)
    }
