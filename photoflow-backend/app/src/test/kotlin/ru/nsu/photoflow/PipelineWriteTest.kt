package ru.nsu.photoflow

import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import ru.nsu.photoflow.core.serialization.ModelSerializer
import ru.nsu.photoflow.presentation.dto.PipelineResponse
import java.nio.file.Path

class PipelineWriteTest {
    @TempDir
    lateinit var directory: Path
    private val path = "/api/v1/pipelines"
    private val json = ModelSerializer.NETWORK
    private val graph =
        """
        {
          "name":"Original",
          "directory":"photos",
          "parameters":[{"key":"flag","label":"Flag","type":{"type":"bool"},"bindable":false}],
          "blocks":[
            {"id":1,"position":{"x":2,"y":3},"typeId":{"type":"builtin","builtinId":"CAST"},"params":{}},
            {"id":2,"position":{"x":8,"y":5},"typeId":{"type":"builtin","builtinId":"CAST"},"params":{}}
          ],
          "connections":[{"fromId":1,"toId":2,"fromPort":"out","toPort":"in"}]
        }
        """.trimIndent()

    private suspend fun ApplicationTestBuilder.create(body: String) =
        client.post(path) {
            contentType(ContentType.Application.Json)
            setBody(body)
        }

    @Test
    fun createsEmptyPipelineByName() =
        testApplication {
            application { module("jdbc:sqlite:$directory/test.db") }
            val response = create("""{"name":"Empty"}""")
            assertEquals(HttpStatusCode.Created, response.status)
            val pipeline = json.decodeFromString<PipelineResponse>(response.bodyAsText())
            assertEquals(PipelineResponse(pipeline.id, "Empty", 1), pipeline)
            assertEquals(HttpStatusCode.Conflict, create("""{"name":"Empty"}""").status)
        }

    @Test
    fun listsAndDeletesPipelines() =
        testApplication {
            application { module("jdbc:sqlite:$directory/test.db") }
            val created = json.decodeFromString<PipelineResponse>(create(graph).bodyAsText())
            val url = "$path/${created.id}"
            val listed = json.decodeFromString<List<PipelineResponse>>(client.get(path).bodyAsText())
            assertEquals(listOf(created), listed)
            assertEquals(HttpStatusCode.NoContent, client.delete(url).status)
            assertEquals(HttpStatusCode.NotFound, client.get(url).status)
            assertEquals(HttpStatusCode.NotFound, client.delete(url).status)
            assertEquals("[]", client.get(path).bodyAsText())
        }

    @Test
    fun createsGraphInFirstRevisionAndChangesNameWithFullUpdate() =
        testApplication {
            application { module("jdbc:sqlite:$directory/test.db") }
            val response = create(graph)
            assertEquals(HttpStatusCode.Created, response.status)
            val original = json.decodeFromString<PipelineResponse>(response.bodyAsText())
            val url = "$path/${original.id}"
            assertEquals(url, response.headers[HttpHeaders.Location])
            assertEquals(1, original.version)
            assertEquals("photos", original.directory)
            assertEquals(2, original.blocks.size)
            assertEquals(1, original.connections.size)
            assertEquals(1, original.parameters.size)
            val fields = json.parseToJsonElement(response.bodyAsText()).jsonObject - "id"
            val saved =
                client.put(url) {
                    contentType(ContentType.Application.Json)
                    setBody(JsonObject(fields + ("name" to JsonPrimitive("New"))).toString())
                }
            assertEquals(HttpStatusCode.OK, saved.status)
            val expected = original.copy(name = "New", version = 2)
            assertEquals(expected, json.decodeFromString<PipelineResponse>(saved.bodyAsText()))
            assertEquals(expected, json.decodeFromString<PipelineResponse>(client.get(url).bodyAsText()))
        }

    @Test
    fun rejectsInvalidGraphsAndClientAssignedKeysWithoutCreatingRows() =
        testApplication {
            application { module("jdbc:sqlite:$directory/test.db") }
            val cycle = graph.replace(""""toId":2""", """"toId":1""")
            assertEquals(HttpStatusCode.BadRequest, create(cycle).status)
            assertEquals(HttpStatusCode.BadRequest, create("""{"name":"Invalid","version":1}""").status)
            assertEquals(HttpStatusCode.BadRequest, create("""{"name":"Invalid","id":3}""").status)
            assertEquals(HttpStatusCode.BadRequest, create("""{"name":" "}""").status)
            assertEquals("[]", client.get(path).bodyAsText())
            assertEquals(HttpStatusCode.Created, create(graph).status)
        }
}
