package ru.nsu.photoflow.presentation.route

import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.post
import ru.nsu.photoflow.application.service.InferenceService
import ru.nsu.photoflow.presentation.dto.InferBlockTypeRequest
import ru.nsu.photoflow.presentation.mapper.toResponse

fun Route.inferenceRoutes(service: InferenceService) {
    post("/api/v1/block-types/infer") {
        val request = call.receiveModel<InferBlockTypeRequest>()
        val signature = service.infer(request.blockTypeId, request.parameters, request.inputs, request.blockId)
        call.respond(signature.toResponse())
    }
}
