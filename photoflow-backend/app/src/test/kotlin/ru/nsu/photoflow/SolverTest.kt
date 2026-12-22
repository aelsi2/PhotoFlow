package ru.nsu.photoflow

import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.koin.dsl.koinApplication
import ru.nsu.photoflow.application.service.PlanNotFoundException
import ru.nsu.photoflow.application.service.SolverService
import ru.nsu.photoflow.core.artifact_types.BuiltinType
import ru.nsu.photoflow.core.artifact_types.FileType
import ru.nsu.photoflow.core.serialization.ModelSerializer
import ru.nsu.photoflow.di.appModule
import ru.nsu.photoflow.presentation.dto.PlanResponse
import java.nio.file.Path
import java.util.concurrent.TimeUnit

class SolverTest {
    @TempDir
    lateinit var directory: Path
    private val json = ModelSerializer.NETWORK
    private val find = "/api/v1/solver/find"
    private val build = "/api/v1/solver/build"
    private val types = "/api/v1/block-types"
    private val png = """{"type":"builtin","builtinId":"PNG"}"""
    private val jpeg = """{"type":"builtin","builtinId":"JPEG"}"""
    private val request = """{"inputType":$png,"outputType":$jpeg}"""

    private suspend fun ApplicationTestBuilder.send(
        path: String,
        body: String,
    ) = client.post(path) {
        contentType(ContentType.Application.Json)
        setBody(body)
    }

    private suspend fun ApplicationTestBuilder.converter(
        id: Int,
        extra: String = "",
    ) {
        val name = "Convert$id"
        send(types, """{"name":"$name"}""")
        val script =
            """
            blockType { name '$name' }
            $extra
            inputs { input('source').type(Types.PNG).required(true) }
            outputs { output('result').type(Types.JPEG) }
            run {}
            """.trimIndent()
        val saved =
            client.put("$types/$id") {
                contentType(ContentType.Application.Json)
                setBody("""{"version":1,"script":${json.encodeToString(script)}}""")
            }
        assertEquals(HttpStatusCode.OK, saved.status, saved.bodyAsText())
    }

    @Test
    fun castDoesNotConvertFiles() =
        testApplication {
            application { module("jdbc:sqlite:$directory/test.db") }
            val response = send(find, request)
            assertEquals(HttpStatusCode.OK, response.status)
            assertTrue(response.bodyAsText().contains("impossible"))
            assertEquals(HttpStatusCode.BadRequest, send(find, "{}").status)
            assertEquals(HttpStatusCode.NotFound, send(build, """{"planId":"missing"}""").status)
        }

    @Test
    fun rejectsIncompleteTransformationsAndUnsupportedGroups() =
        testApplication {
            application { module("jdbc:sqlite:$directory/test.db") }
            converter(1, "params { string('missing') }")
            val group = """{"type":"list","element":$png}"""
            val tagged = """{"inputType":$png,"outputType":$png,"outputTags":["edited"]}"""
            for (query in listOf(request, request.replace(png, group), tagged)) {
                val response = send(find, query)
                assertEquals(HttpStatusCode.OK, response.status, response.bodyAsText())
                assertTrue(response.bodyAsText().contains("impossible"))
            }
        }

    @Test
    fun bindsOnlyMatchingInputPaths() =
        testApplication {
            application { module("jdbc:sqlite:$directory/test.db") }
            val search = send(find, """{"inputType":$png,"outputType":$png}""")
            val plan = json.decodeFromString<PlanResponse>(search.bodyAsText())

            suspend fun draft(path: String) = send(build, """{"planId":"${plan.planId}","inputPath":"$path"}""")
            assertEquals(HttpStatusCode.BadRequest, draft("example.jpg").status)
            val response = draft("example.png")
            assertEquals(HttpStatusCode.OK, response.status, response.bodyAsText())
            assertTrue(response.bodyAsText().contains("example.png"))
        }

    @Test
    fun requiresOneChoiceAndDetectsStalePlans() =
        testApplication {
            application { module("jdbc:sqlite:$directory/test.db") }
            converter(1)
            converter(2)
            val response = send(find, request)
            assertEquals(HttpStatusCode.OK, response.status, response.bodyAsText())
            val plan = json.decodeFromString<PlanResponse>(response.bodyAsText())
            val options = plan.choices.single().options
            assertEquals(2, options.size)
            val id = options.first().id

            suspend fun select(ids: String) = send(build, """{"planId":"${plan.planId}","selectedOptionIds":[$ids]}""")
            for (invalid in listOf("", "999", "$id,$id")) {
                assertEquals(HttpStatusCode.BadRequest, select(invalid).status)
            }
            val draft = select("$id")
            assertEquals(HttpStatusCode.OK, draft.status, draft.bodyAsText())
            assertTrue(draft.bodyAsText().contains("result"))
            send(types, """{"name":"Extra"}""")
            assertEquals(HttpStatusCode.Conflict, select("$id").status)
        }

    @Test
    fun plansExpireAndOldestIsEvicted() {
        val app = koinApplication { modules(appModule("jdbc:sqlite:$directory/test.db")) }
        try {
            var now = 0L
            val solver = with(app.koin) { SolverService(get(), get(), get()) { now } }
            val type = FileType.Builtin(BuiltinType.PNG)
            runBlocking {
                val plans = List(65) { requireNotNull(solver.find(type, type, emptySet()).first) }

                suspend fun build(id: String) = solver.build(id, emptyList(), null)

                suspend fun assertMissing(id: String) {
                    val failure = runCatching { build(id) }.exceptionOrNull()
                    assertInstanceOf(PlanNotFoundException::class.java, failure)
                }
                assertMissing(plans.first())
                now = TimeUnit.MINUTES.toNanos(15) - 1
                build(plans[1])
                now++
                assertMissing(plans.last())
            }
        } finally {
            app.close()
        }
    }
}
