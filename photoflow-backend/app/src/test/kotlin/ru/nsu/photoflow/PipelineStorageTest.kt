package ru.nsu.photoflow

import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.routing.routing
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.koin.core.KoinApplication
import org.koin.dsl.koinApplication
import ru.nsu.photoflow.application.exception.ConflictException
import ru.nsu.photoflow.application.service.PipelineService
import ru.nsu.photoflow.core.serialization.ModelSerializer
import ru.nsu.photoflow.di.appModule
import ru.nsu.photoflow.infrastructure.db.emptyPipelineData
import ru.nsu.photoflow.presentation.plugin.configureSerialization
import ru.nsu.photoflow.presentation.plugin.configureStatusPages
import ru.nsu.photoflow.presentation.route.pipelineRoutes
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.sql.DriverManager
import java.sql.SQLException

class PipelineStorageTest {
    @TempDir
    lateinit var directory: Path
    private lateinit var app: KoinApplication
    private val url get() = "jdbc:sqlite:$directory/test.db"
    private val files get() = directory.resolve("test.db.pipelines")
    private val service get() = app.koin.get<PipelineService>()
    private val path = "/api/v1/pipelines"

    private fun sql(statement: String) {
        DriverManager.getConnection(url).use { db ->
            db.createStatement().use { it.execute(statement) }
        }
    }

    @BeforeEach
    fun setup() {
        sql("CREATE TABLE pipelines(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL)")
        sql("INSERT INTO pipelines(name) VALUES ('Original'), ('Other')")
        start()
    }

    private fun start() {
        app = koinApplication { modules(appModule(url)) }
    }

    @AfterEach
    fun close() {
        app.close()
    }

    private fun http(test: suspend ApplicationTestBuilder.() -> Unit) =
        testApplication {
            application {
                configureSerialization()
                configureStatusPages()
                routing {
                    pipelineRoutes(service)
                }
            }
            test()
        }

    @Test
    fun migratesLegacyRowsOnce() {
        val pipeline = service.getById(1u)
        assertEquals("Original", pipeline.data.name)
        assertEquals("Other", service.getById(2u).data.name)
        assertTrue(Files.exists(files.resolve("1-1.json")))
        close()
        start()
        assertEquals(pipeline, service.getById(1u))
        assertThrows(ConflictException::class.java) { service.create(emptyPipelineData("Original")) }
    }

    @Test
    fun sqliteEnforcesUniqueNamesAfterMigration() {
        assertThrows(SQLException::class.java) { sql("UPDATE pipelines SET name='Original' WHERE id=2") }
        assertEquals("Other", service.getById(2u).data.name)
    }

    @Test
    fun rollsBackVersionAndNameWhenPublicationFails() {
        val original = service.getById(1u)
        Files.createDirectory(files.resolve("1-2.json"))
        assertThrows(IOException::class.java) { service.save(original.copy(data = original.data.copy(name = "New"))) }
        assertEquals(original, service.getById(1u))
        assertThrows(ConflictException::class.java) { service.create(emptyPipelineData("Original")) }
        service.create(emptyPipelineData("New"))
        Files.list(files).use { entries -> assertTrue(entries.noneMatch { it.toString().endsWith(".tmp") }) }
    }

    @Test
    fun failsIncompleteReadsButAllowsUnrelatedWrites() =
        http {
            Files.writeString(files.resolve("1-1.json"), "invalid")
            close()
            start()
            val list = client.get(path)
            assertEquals(HttpStatusCode.InternalServerError, list.status)
            assertEquals(HttpStatusCode.OK, client.get("$path/2").status)
            assertEquals(HttpStatusCode.InternalServerError, client.get("$path/1").status)
            assertThrows(ConflictException::class.java) { service.create(emptyPipelineData("Original")) }
            val other = service.getById(2u)
            service.save(other.copy(data = other.data.copy(name = "Healthy")))
            service.create(emptyPipelineData("New"))
            assertEquals("invalid", Files.readString(files.resolve("1-1.json")))
        }

    @Test
    fun missingFileCannotBeOverwrittenAndDeletionReleasesName() {
        val pipeline = service.getById(1u)
        Files.delete(files.resolve("1-1.json"))
        assertThrows(IOException::class.java) { service.save(pipeline) }
        assertThrows(ConflictException::class.java) { service.create(emptyPipelineData("Original")) }
        service.delete(2u)
        assertTrue(Files.notExists(files.resolve("2-1.json")))
        service.create(emptyPipelineData("Other"))
    }

    @Test
    fun rejectsUnsupportedMediaAndMalformedJson() =
        http {
            val plain = client.post(path) { setBody("text") }
            assertEquals(HttpStatusCode.UnsupportedMediaType, plain.status)
            val malformed =
                client.post(path) {
                    contentType(ContentType.Application.Json)
                    setBody("{")
                }
            assertEquals(HttpStatusCode.BadRequest, malformed.status)
        }

    @Test
    fun requiresCompleteReplacementAndRejectsStaleVersion() =
        http {
            val json = ModelSerializer.NETWORK

            suspend fun put(body: String) =
                client
                    .put("$path/1") {
                        contentType(ContentType.Application.Json)
                        setBody(body)
                    }.status

            val initial = json.parseToJsonElement(client.get("$path/1").bodyAsText()).jsonObject - "id"
            val block =
                json.parseToJsonElement(
                    """
                    {"id":1,"position":{"x":0,"y":1},"typeId":{"type":"builtin","builtinId":"CAST"},"params":{}}
                    """.trimIndent(),
                )
            val graph = JsonObject(initial + ("blocks" to JsonArray(listOf(block))))
            assertEquals(HttpStatusCode.OK, put(graph.toString()))
            val original = service.getById(1u)
            assertEquals(1, original.data.blocks.size)
            val fields = json.parseToJsonElement(client.get("$path/1").bodyAsText()).jsonObject - "id"
            for (key in fields.keys) {
                assertEquals(HttpStatusCode.BadRequest, put(JsonObject(fields - key).toString()), key)
            }
            val param = """{"key":"flag","label":"Flag","type":{"type":"bool"}}"""
            val invalid = JsonObject(fields + ("parameters" to json.parseToJsonElement("[$param]")))
            val full = JsonObject(fields).toString()
            assertEquals(HttpStatusCode.BadRequest, put(invalid.toString()))
            assertEquals(original, service.getById(1u))
            assertEquals(HttpStatusCode.OK, put(full))
            val saved = service.getById(1u)
            assertEquals(HttpStatusCode.Conflict, put(full))
            assertEquals(saved, service.getById(1u))
        }
}
