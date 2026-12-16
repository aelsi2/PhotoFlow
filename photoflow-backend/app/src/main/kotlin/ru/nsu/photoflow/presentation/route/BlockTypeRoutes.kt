package ru.nsu.photoflow.presentation.route

import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.request.receive
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route
import kotlinx.serialization.Serializable
import ru.nsu.photoflow.application.exception.ConflictException
import ru.nsu.photoflow.application.service.BlockTypeService
import ru.nsu.photoflow.core.block_types.BlockInputState
import ru.nsu.photoflow.core.block_types.BlockTypeId
import ru.nsu.photoflow.core.block_types.BuiltinBlockTypeId
import ru.nsu.photoflow.core.parameters.ParamValueSet
import ru.nsu.photoflow.core.signature.BlockSignature
import ru.nsu.photoflow.presentation.mapper.toResponse

@Serializable
private data class CreateBlockTypeRequest(
    val name: String,
)

@Serializable
private data class SaveBlockTypeRequest(
    val version: Int,
    val signature: BlockSignature,
    val action: String,
    val confirm: Boolean = false,
)

@Serializable
private data class InferBlockTypeRequest(
    val blockTypeId: BlockTypeId,
    val blockId: UInt = 0u,
    val inputs: BlockInputState = emptyMap(),
    val parameters: ParamValueSet = ParamValueSet(),
)

private fun ApplicationCall.typeId(): BlockTypeId {
    val key = parameters["id"] ?: throw BadRequestException("Missing id")
    val number = key.toIntOrNull()
    if (number != null && number > 0) return BlockTypeId.User(number.toUInt())
    val builtin = BuiltinBlockTypeId.entries.find { it.name == key } ?: throw BadRequestException("Invalid id")
    return BlockTypeId.Builtin(builtin)
}

private fun ApplicationCall.userId() =
    typeId() as? BlockTypeId.User
        ?: throw ConflictException("Built-in types are read-only")

fun Route.blockTypeRoutes(service: BlockTypeService) {
    route("/api/v1/block-types") {
        get { call.respond(service.getAll().map { it.toResponse() }) }
        get("/{id}") { call.respond(service.get(call.typeId()).toResponse()) }
        post {
            val result = service.create(call.receive<CreateBlockTypeRequest>().name)
            call.response.header(HttpHeaders.Location, "/api/v1/block-types/${result.id.id}")
            call.respond(HttpStatusCode.Created, result.toResponse())
        }
        put("/{id}") {
            val id = call.userId()
            val request = call.receive<SaveBlockTypeRequest>()
            val saved = service.save(id, request.version, request.signature, request.action, request.confirm)
            call.respond(saved.toResponse())
        }
        delete("/{id}") {
            service.delete(call.userId())
            call.respond(HttpStatusCode.NoContent)
        }
        post("/infer") {
            val request = call.receive<InferBlockTypeRequest>()
            call.respond(service.infer(request.blockTypeId, request.blockId, request.parameters, request.inputs))
        }
    }
}
