package ru.nsu.photoflow.presentation.route

import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondTextWriter
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import kotlinx.coroutines.delay
import ru.nsu.photoflow.application.service.RunService
import ru.nsu.photoflow.core.runs.events.RunStatusUpdate
import ru.nsu.photoflow.core.serialization.ModelSerializer
import ru.nsu.photoflow.presentation.dto.CreateRunRequest
import ru.nsu.photoflow.presentation.dto.RunResponse
import ru.nsu.photoflow.presentation.mapper.toResponse

private const val RUNS_PATH = "/api/v1/runs"
private const val POLL_MS = 250L
private const val HEARTBEAT_POLLS = 40

fun Route.runRoutes(service: RunService) {
    route("/api/v1/pipelines/{id}/runs") {
        get { call.respond(service.getAllFor(call.pipelineId())) }
        post {
            val result = service.create(call.pipelineId(), call.receiveModel<CreateRunRequest>().parameters)
            call.response.header(HttpHeaders.Location, "$RUNS_PATH/${result.id}")
            call.respond(HttpStatusCode.Accepted, result)
        }
    }
    route(RUNS_PATH) {
        get {
            val active =
                call.request.queryParameters["active"]?.let {
                    it.toBooleanStrictOrNull() ?: throw BadRequestException("Invalid active flag")
                }
            call.respond(service.getAll(active))
        }
        get("/{id}") {
            val run = service.getById(call.runId())
            call.respond(RunResponse(run.summary, run.pipeline.toResponse(), run.parameters, run.blocks))
        }
        post("/{id}/cancel") {
            service.cancel(call.runId())
            call.respond(HttpStatusCode.Accepted)
        }
        get("/{id}/logs") {
            val blockId =
                call.request.queryParameters["blockId"]?.let {
                    it.toUIntOrNull() ?: throw BadRequestException("Invalid block ID")
                }
            call.respond(service.logs(call.runId(), blockId))
        }
        get("/{id}/events") { call.streamEvents(service) }
    }
}

private fun ApplicationCall.runId() =
    parameters["id"]?.toIntOrNull()?.takeIf { it > 0 }?.toUInt()
        ?: throw BadRequestException("Invalid run ID")

private suspend fun ApplicationCall.streamEvents(service: RunService) {
    val id = runId()
    val finished = service.getById(id).summary.finishedAt != null
    var cursor =
        request.headers["Last-Event-ID"]?.let { value ->
            value.toLongOrNull()?.takeIf { it >= 0 } ?: throw BadRequestException("Invalid event ID")
        } ?: 0L
    if (finished && service.events(id, cursor).isEmpty()) {
        respond(HttpStatusCode.NoContent)
        return
    }
    response.header(HttpHeaders.CacheControl, "no-cache")
    respondTextWriter(ContentType.Text.EventStream) {
        write(": connected\n\n")
        flush()
        var idle = 0
        while (true) {
            val batch = service.events(id, cursor)
            for ((sequence, event) in batch) {
                write("id: $sequence\ndata: ${ModelSerializer.NETWORK.encodeToString(event)}\n\n")
                cursor = sequence
                if (event is RunStatusUpdate && event.status.isTerminal) return@respondTextWriter
            }
            if (batch.isEmpty()) {
                delay(POLL_MS)
                if (++idle % HEARTBEAT_POLLS == 0) {
                    if (service.getById(id).summary.finishedAt != null && service.events(id, cursor).isEmpty()) {
                        return@respondTextWriter
                    }
                    write(": heartbeat\n\n")
                }
            }
            flush()
        }
    }
}
