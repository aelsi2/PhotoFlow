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
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import ru.nsu.photoflow.application.service.ScriptInference
import ru.nsu.photoflow.core.serialization.ModelSerializer
import ru.nsu.photoflow.presentation.dto.BlockTypeResponse
import ru.nsu.photoflow.presentation.dto.ErrorResponse
import ru.nsu.photoflow.presentation.dto.InferBlockTypeResponse
import java.nio.file.Path

class BlockTypeTest {
    @TempDir
    lateinit var directory: Path
    private val path = "/api/v1/block-types"
    private val json = ModelSerializer.NETWORK
    private val scripts get() = directory.resolve("test.db.block-types").toFile()
    private val script =
        """
        blockType { name 'Custom' }
        params { string('key').defaultValue('out') }
        outputs { output(params.key ?: 'out').display('Out') }
        run { throw new RuntimeException() }
        """.trimIndent() + "\r\n"

    private fun http(test: suspend ApplicationTestBuilder.() -> Unit) =
        testApplication {
            application { module("jdbc:sqlite:$directory/test.db") }
            test()
        }

    private suspend fun ApplicationTestBuilder.create(name: String = "Custom") =
        client.post(path) {
            contentType(ContentType.Application.Json)
            setBody("""{"name":"$name"}""")
        }

    private suspend fun ApplicationTestBuilder.save(
        version: Int = 1,
        source: String = script,
        confirm: Boolean = false,
    ) = client.put("$path/1") {
        contentType(ContentType.Application.Json)
        setBody("""{"version":$version,"script":${json.encodeToString(source)},"confirm":$confirm}""")
    }

    @Test
    fun protectsBuiltinsAndChecksNames() =
        http {
            assertEquals(HttpStatusCode.OK, client.get("$path/CAST").status)
            assertEquals(HttpStatusCode.Conflict, client.delete("$path/CAST").status)
            assertEquals(HttpStatusCode.Conflict, client.put("$path/CAST").status)
            val duplicate = create("Cast")
            assertEquals(HttpStatusCode.Conflict, duplicate.status)
            assertEquals("""{"message":"Block type name already in use"}""", duplicate.bodyAsText())
            assertEquals(HttpStatusCode.BadRequest, create(" ").status)
            val created = create()
            assertEquals(HttpStatusCode.Created, created.status)
            assertEquals("$path/1", created.headers[HttpHeaders.Location])
            assertEquals(HttpStatusCode.Conflict, create().status)
            val types = json.decodeFromString<List<BlockTypeResponse>>(client.get(path).bodyAsText())
            assertTrue(types.any { it.signature.name == "Custom" && it.script != null })
            assertTrue(types.any { it.signature.name == "Cast" })
        }

    @Test
    fun updatesInfersAndDeletesCustomType() =
        http {
            create()
            val saved = save()
            assertEquals(HttpStatusCode.OK, saved.status)
            assertEquals(2, json.decodeFromString<BlockTypeResponse>(saved.bodyAsText()).version)
            assertEquals(script, scripts.listFiles()!!.single().readText())
            assertEquals(HttpStatusCode.Conflict, save().status)
            assertEquals(saved.bodyAsText(), client.get("$path/1").bodyAsText())
            val inferred =
                client.post("$path/infer") {
                    contentType(ContentType.Application.Json)
                    setBody(
                        """
                        {"blockTypeId":{"type":"user","id":1},
                         "parameters":{"key":{"type":"string","value":"result"}},
                         "inputs":{"in":{"pattern":{"type":"any"},"scope":[3]}}}
                        """.trimIndent(),
                    )
                }
            assertEquals(HttpStatusCode.OK, inferred.status)
            val result = json.decodeFromString<InferBlockTypeResponse>(inferred.bodyAsText())
            assertEquals(
                listOf(3u),
                result.outputs
                    .getValue("result")
                    .scope.blockIds,
            )
            assertEquals(HttpStatusCode.NoContent, client.delete("$path/1").status)
            assertTrue(scripts.listFiles()!!.isEmpty())
            assertEquals(HttpStatusCode.NotFound, client.get("$path/1").status)
            assertEquals(HttpStatusCode.NotFound, client.delete("$path/1").status)
        }

    @Test
    fun rejectsInvalidScriptsWithoutChangingDraft() =
        http {
            val draft = create().bodyAsText()
            val broken = save(source = "def x =")
            assertEquals(HttpStatusCode.BadRequest, broken.status)
            assertTrue(broken.bodyAsText().contains("Line 1, column"))
            for (bad in listOf(
                " ",
                "throw new IllegalStateException()",
                "blockType { name 'Incomplete' }",
                "run {}\nrun {}",
            )) {
                assertEquals(HttpStatusCode.BadRequest, save(source = bad, confirm = true).status)
            }
            assertEquals(draft, client.get("$path/1").bodyAsText())
            assertEquals(1, scripts.listFiles()!!.size)
        }

    @Test
    fun evaluatesOnAnotherThreadInTheSameJvm() {
        val caller = Thread.currentThread().threadId()
        val pid = ProcessHandle.current().pid()
        ScriptInference().use { evaluator ->
            val signature =
                evaluator.evaluate(
                    """
                    assert ProcessHandle.current().pid() == $pid
                    assert Thread.currentThread().threadId() != $caller
                    blockType { name 'Custom' }
                    """.trimIndent(),
                )
            assertEquals("Custom", signature.name)
        }
    }

    @Test
    fun timesOutWithoutReplacingTheDraftAndAcceptsFurtherRequests() =
        http {
            val draft = create().bodyAsText()
            val slow = save(source = "Thread.sleep(15000)\n$script")
            assertEquals(HttpStatusCode.ServiceUnavailable, slow.status)
            assertTrue(slow.bodyAsText().contains("timed out"))
            assertEquals(draft, client.get("$path/1").bodyAsText())
            assertEquals(HttpStatusCode.OK, save().status)
        }

    @Test
    fun reloadsSourceAfterRestart() {
        http {
            create()
            assertEquals(HttpStatusCode.OK, save().status)
        }
        http {
            val stored = json.decodeFromString<BlockTypeResponse>(client.get("$path/1").bodyAsText())
            assertEquals(script, stored.script)
            assertEquals(2, stored.version)
        }
    }

    @Test
    fun warnsOnlyForBrokenGraphsAndRollsBackUntilConfirmed() =
        http {
            create()
            assertEquals(HttpStatusCode.OK, save().status)
            val block = """{"id":1,"position":{"x":0,"y":0},"typeId":{"type":"user","id":1},"params":{}}"""
            val created =
                client.post("/api/v1/pipelines") {
                    contentType(ContentType.Application.Json)
                    setBody("""{"name":"Example","blocks":[$block]}""")
                }
            assertEquals(HttpStatusCode.Created, created.status)
            val safe = save(2, script.replace("Out", "Result"))
            assertEquals(HttpStatusCode.OK, safe.status)
            val breaking = "blockType { name 'Custom' }\nparams { string('p') }\nrun {}"
            val warning = save(3, breaking)
            assertEquals(HttpStatusCode.Conflict, warning.status)
            val conflict = json.decodeFromString<ErrorResponse>(warning.bodyAsText())
            assertEquals(listOf(1u), conflict.affectedPipelineIds)
            assertEquals(script.replace("Out", "Result"), scripts.listFiles()!!.single().readText())
            assertEquals(safe.bodyAsText(), client.get("$path/1").bodyAsText())
            assertEquals(HttpStatusCode.OK, save(3, breaking, confirm = true).status)
            assertEquals(HttpStatusCode.Conflict, client.delete("$path/1").status)
            assertEquals(HttpStatusCode.OK, client.get("/api/v1/pipelines/1").status)
        }
}
