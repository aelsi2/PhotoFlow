package ru.nsu.photoflow.presentation.plugin

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.application.log
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.CannotTransformContentToTypeException
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.response.respond
import ru.nsu.photoflow.application.exception.BlockTypeMissingException
import ru.nsu.photoflow.application.exception.ConflictException
import ru.nsu.photoflow.application.exception.InferenceUnavailableException
import ru.nsu.photoflow.application.exception.InvalidBlockTypeException
import ru.nsu.photoflow.application.exception.InvalidPipelineException
import ru.nsu.photoflow.application.exception.PipelineNotFoundException
import ru.nsu.photoflow.application.service.PlanNotFoundException
import ru.nsu.photoflow.application.service.RunNotFoundException
import ru.nsu.photoflow.presentation.dto.ErrorResponse

fun Application.configureStatusPages() {
    install(StatusPages) {
        exception<InferenceUnavailableException> { call, cause ->
            call.respond(HttpStatusCode.ServiceUnavailable, ErrorResponse(cause.message.orEmpty()))
        }
        exception<InvalidBlockTypeException> { call, cause ->
            call.respond(HttpStatusCode.BadRequest, ErrorResponse(cause.message.orEmpty()))
        }
        exception<InvalidPipelineException> { call, cause ->
            call.respond(HttpStatusCode.BadRequest, ErrorResponse(cause.message.orEmpty()))
        }
        exception<BlockTypeMissingException> { call, cause ->
            call.respond(HttpStatusCode.NotFound, ErrorResponse(cause.message.orEmpty()))
        }
        exception<ConflictException> { call, cause ->
            call.respond(HttpStatusCode.Conflict, ErrorResponse(cause.message.orEmpty(), cause.affectedPipelineIds))
        }
        exception<CannotTransformContentToTypeException> { call, _ ->
            call.respond(HttpStatusCode.UnsupportedMediaType, ErrorResponse("Expected application/json"))
        }
        exception<BadRequestException> { call, _ ->
            call.respond(HttpStatusCode.BadRequest, ErrorResponse("Invalid request"))
        }
        exception<PlanNotFoundException> { call, cause ->
            call.respond(HttpStatusCode.NotFound, ErrorResponse(cause.message.orEmpty()))
        }
        exception<RunNotFoundException> { call, cause ->
            call.respond(HttpStatusCode.NotFound, ErrorResponse(cause.message.orEmpty()))
        }
        exception<PipelineNotFoundException> { call, cause ->
            call.respond(HttpStatusCode.NotFound, ErrorResponse(cause.message.orEmpty()))
        }
        exception<Throwable> { call, cause ->
            call.application.log.error("Unhandled exception", cause)
            call.respond(HttpStatusCode.InternalServerError, ErrorResponse("Internal server error"))
        }
    }
}
