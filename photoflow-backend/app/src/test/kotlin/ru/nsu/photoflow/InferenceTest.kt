package ru.nsu.photoflow

import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.jsonObject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import ru.nsu.photoflow.core.serialization.ModelSerializer
import ru.nsu.photoflow.presentation.dto.InferBlockTypeResponse
import java.nio.file.Path

class InferenceTest {
    @TempDir
    lateinit var directory: Path

    @Test
    fun returnsOutputTypesByPortWithInstanceScope() =
        testApplication {
            application { module("jdbc:sqlite:$directory/test.db") }
            val response =
                client.post("/api/v1/block-types/infer") {
                    contentType(ContentType.Application.Json)
                    setBody(
                        """
                        {
                          "blockTypeId":{"type":"builtin","builtinId":"SPLIT"},
                          "blockId":7,
                          "inputs":{"group":{"pattern":{"type":"list","element":{"type":"any"}},"scope":[3]}}
                        }
                        """.trimIndent(),
                    )
                }
            assertEquals(HttpStatusCode.OK, response.status)
            val result = ModelSerializer.NETWORK.decodeFromString<InferBlockTypeResponse>(response.bodyAsText())
            assertEquals(setOf("element"), result.outputs.keys)
            assertEquals(
                listOf(3u, 7u),
                result.outputs
                    .getValue("element")
                    .scope.blockIds,
            )
        }

    @Test
    fun resolvesStoredTypesAndReportsMissingTypes() =
        testApplication {
            application { module("jdbc:sqlite:$directory/test.db") }
            val created =
                client.post("/api/v1/block-types") {
                    contentType(ContentType.Application.Json)
                    setBody("""{"name":"Custom"}""")
                }
            val json = ModelSerializer.NETWORK
            val id = json.parseToJsonElement(created.bodyAsText()).jsonObject.getValue("id")
            val result =
                client.post("/api/v1/block-types/infer") {
                    contentType(ContentType.Application.Json)
                    setBody("""{"blockTypeId":$id}""")
                }
            assertEquals(HttpStatusCode.OK, result.status)
            assertEquals("""{"outputs":{}}""", result.bodyAsText())
            val missing =
                client.post("/api/v1/block-types/infer") {
                    contentType(ContentType.Application.Json)
                    setBody("""{"blockTypeId":{"type":"user","id":999}}""")
                }
            assertEquals(HttpStatusCode.NotFound, missing.status)
        }
}
