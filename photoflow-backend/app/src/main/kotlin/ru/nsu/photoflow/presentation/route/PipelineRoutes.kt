package ru.nsu.photoflow.presentation.route

import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route
import ru.nsu.photoflow.application.service.PipelineService
import ru.nsu.photoflow.presentation.dto.CreatePipelineRequest
import ru.nsu.photoflow.presentation.dto.SavePipelineRequest
import ru.nsu.photoflow.presentation.mapper.toPipeline
import ru.nsu.photoflow.presentation.mapper.toPipelineData
import ru.nsu.photoflow.presentation.mapper.toResponse

private const val PIPELINES_PATH = "/api/v1/pipelines"

fun Route.pipelineRoutes(service: PipelineService) {
    route(PIPELINES_PATH) {
        get {
            call.respond(service.getAll().map { it.toResponse() })
        }

        post {
            val request = call.receiveModel<CreatePipelineRequest>()
            val pipeline = service.create(request.toPipelineData())

            call.response.header(HttpHeaders.Location, "$PIPELINES_PATH/${pipeline.key.id}")
            call.respond(HttpStatusCode.Created, pipeline.toResponse())
        }

        get("/{id}") {
            val id = call.pipelineId()

            call.respond(service.getById(id).toResponse())
        }

        put("/{id}") {
            val id = call.pipelineId()
            val request = call.receiveModel<SavePipelineRequest>()
            val pipeline = service.save(request.toPipeline(id))

            call.respond(pipeline.toResponse())
        }

        delete("/{id}") {
            val id = call.pipelineId()

            service.delete(id)
            call.respond(HttpStatusCode.NoContent)
        }
    }
}

internal fun ApplicationCall.pipelineId(): UInt =
    parameters["id"]?.toIntOrNull()?.takeIf { it > 0 }?.toUInt()
        ?: throw BadRequestException("Pipeline id must be a positive integer")
