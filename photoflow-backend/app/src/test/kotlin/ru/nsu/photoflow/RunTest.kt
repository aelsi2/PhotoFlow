package ru.nsu.photoflow

import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.koin.dsl.koinApplication
import ru.nsu.photoflow.application.model.RunState
import ru.nsu.photoflow.application.model.RunSummary
import ru.nsu.photoflow.application.model.RunTask
import ru.nsu.photoflow.application.repository.RunRepository
import ru.nsu.photoflow.application.service.PipelineService
import ru.nsu.photoflow.core.parameters.ParamValueSet
import ru.nsu.photoflow.core.runs.events.BlockStatusUpdate
import ru.nsu.photoflow.core.runs.events.RunEvent
import ru.nsu.photoflow.core.runs.events.RunStatusUpdate
import ru.nsu.photoflow.core.serialization.ModelSerializer
import ru.nsu.photoflow.di.appModule
import ru.nsu.photoflow.infrastructure.execution.RunSnapshots
import ru.nsu.photoflow.presentation.dto.PlanResponse
import ru.nsu.photoflow.presentation.dto.RunResponse
import java.awt.image.BufferedImage
import java.nio.file.Files
import java.nio.file.Path
import javax.imageio.ImageIO

class RunTest {
    @TempDir
    lateinit var directory: Path
    private val pipelines = "/api/v1/pipelines"
    private val history = "$pipelines/1/runs"
    private val runs = "/api/v1/runs"
    private val types = "/api/v1/block-types"
    private val json = ModelSerializer.NETWORK

    private fun http(test: suspend ApplicationTestBuilder.() -> Unit) =
        testApplication {
            application { module("jdbc:sqlite:$directory/test.db") }
            test()
        }

    private suspend fun ApplicationTestBuilder.send(
        path: String,
        body: String = "{}",
    ) = client.post(path) {
        contentType(ContentType.Application.Json)
        setBody(body)
    }

    private suspend fun ApplicationTestBuilder.createGraph(action: String) {
        assertEquals(HttpStatusCode.Created, send(types, """{"name":"Test"}""").status)
        saveScript(1, action)
        val block = """{"id":7,"position":{"x":0,"y":0},"typeId":{"type":"user","id":1},"params":{}}"""
        val response = send(pipelines, """{"name":"Test","blocks":[$block]}""")
        assertEquals(HttpStatusCode.Created, response.status, response.bodyAsText())
    }

    private suspend fun ApplicationTestBuilder.saveScript(
        version: Int,
        action: String,
    ) {
        val script = "blockType { name 'Test'; root(true) }\nrun { $action }"
        storeScript(version, script)
    }

    private suspend fun ApplicationTestBuilder.storeScript(
        version: Int,
        script: String,
    ) {
        val saved =
            client.put("$types/1") {
                contentType(ContentType.Application.Json)
                setBody("""{"version":$version,"script":${json.encodeToString(script)}}""")
            }
        assertEquals(HttpStatusCode.OK, saved.status, saved.bodyAsText())
    }

    private suspend fun ApplicationTestBuilder.details(id: Int): RunResponse {
        val body = client.get("$runs/$id").bodyAsText()
        return json.decodeFromString(body)
    }

    private suspend fun ApplicationTestBuilder.finished(id: Int): RunResponse =
        withTimeout(20000L) {
            var result = details(id)
            while (result.run.finishedAt == null) {
                delay(100)
                result = details(id)
            }
            result
        }

    private fun workers() =
        ProcessHandle
            .current()
            .children()
            .filter {
                it
                    .info()
                    .commandLine()
                    .orElse("")
                    .contains("ru.nsu.photoflow.executor.AppKt")
            }.toList()

    @Test
    fun executesAndReplaysAcrossRestarts() {
        val existing = workers()
        http {
            createGraph("err.write('hello')")
            assertEquals("[]", client.get(history).bodyAsText())
            val created = send(history)
            assertEquals(HttpStatusCode.Accepted, created.status, created.bodyAsText())
            assertEquals("$runs/1", created.headers[HttpHeaders.Location])
            val result = finished(1)
            assertEquals(RunState.FINISHED, result.run.status)
            assertEquals(1, result.blocks.getValue(7u).numFinished)
            assertTrue(client.get("$runs/1/logs?blockId=7").bodyAsText().contains("hello"))
            assertEquals("[]", client.get("$runs/1/logs?blockId=8").bodyAsText())
            assertEquals(HttpStatusCode.Conflict, send("$runs/1/cancel").status)
        }
        kotlinx.coroutines.runBlocking {
            withTimeout(7000L) {
                while ((workers() - existing.toSet()).isNotEmpty()) delay(100)
            }
        }
        http {
            assertEquals(RunState.FINISHED, details(1).run.status)
            val events = client.get("$runs/1/events").bodyAsText()
            assertTrue(events.contains("hello"))
            assertTrue(events.contains("FINISHED"))
            val last = events.lines().last { it.startsWith("id: ") }.substringAfter("id: ")
            val first = events.lines().first { it.startsWith("id: ") }.substringAfter("id: ")
            val replay = client.get("$runs/1/events") { header("Last-Event-ID", first) }.bodyAsText()
            assertTrue(replay.contains("FINISHED"))
            assertTrue("id: $first\n" !in replay)
            val end = client.get("$runs/1/events") { header("Last-Event-ID", last) }
            assertEquals(HttpStatusCode.NoContent, end.status)
        }
    }

    @Test
    fun marksInterruptedRunsAsFailedOnStartup() {
        http {
            assertEquals(HttpStatusCode.Created, send(pipelines, """{"name":"Interrupted"}""").status)
        }
        val app = koinApplication { modules(appModule("jdbc:sqlite:$directory/test.db")) }
        try {
            val pipeline = app.koin.get<PipelineService>().getById(1u)
            val run = app.koin.get<RunRepository>().create(pipeline, ParamValueSet())
            val command = app.koin.get<RunSnapshots>().prepare(RunTask(run, emptyMap()))
            assertTrue(Files.exists(Path.of(command.pipeline)))
        } finally {
            app.close()
        }
        val root = directory.resolve("test.db.run-snapshots")
        val unrelated = Files.createDirectory(root.resolve("run-other"))
        http {
            val result = details(1)
            assertEquals(listOf(unrelated), Files.list(root).use { it.toList() })
            assertEquals(RunState.ERROR, result.run.status)
            assertTrue(result.run.finishedAt != null)
            assertTrue(client.get("$runs/1/events").bodyAsText().contains("ERROR"))
        }
    }

    @Test
    fun failsRunWhenSnapshotStorageIsUnavailable() =
        http {
            assertEquals(HttpStatusCode.Created, send(pipelines, """{"name":"Test"}""").status)
            val root = Files.createFile(directory.resolve("test.db.run-snapshots"))
            assertEquals(HttpStatusCode.InternalServerError, send(history).status)
            assertEquals(RunState.ERROR, details(1).run.status)
            assertTrue(Files.isRegularFile(root))
            assertEquals(HttpStatusCode.NoContent, client.delete("$pipelines/1").status)
        }

    @Test
    fun usesParameterDefaults() =
        http {
            val value = """{"type":"bool","value":true}"""
            val param = """{"key":"p","label":"P","type":{"type":"bool"},"bindable":false,"defaultValue":$value}"""
            val body = """{"name":"Test","parameters":[$param]}"""
            assertEquals(HttpStatusCode.Created, send(pipelines, body).status)
            assertEquals(HttpStatusCode.Accepted, send(history).status)
            val result = finished(1)
            assertEquals(RunState.FINISHED, result.run.status)
            assertEquals(value, json.encodeToString(result.parameters.getValue("p")))
        }

    private suspend fun ApplicationTestBuilder.checkFinalCounters(result: RunResponse) {
        val block = result.blocks.getValue(7u)
        assertEquals(0, block.numRunning)
        assertEquals(0, block.numQueued)
        val events =
            client
                .get("$runs/1/events")
                .bodyAsText()
                .lines()
                .filter { it.startsWith("data: ") }
                .map { json.decodeFromString<RunEvent>(it.removePrefix("data: ")) }
        assertEquals(result.run.status.name, (events.last() as RunStatusUpdate).status.name)
        assertEquals(block, events.filterIsInstance<BlockStatusUpdate>().last().blockStatus)
    }

    @Test
    fun recordsFailedBlockAndLog() =
        http {
            createGraph("throw new IllegalStateException('failed step')")
            assertEquals(HttpStatusCode.Accepted, send(history).status)
            val result = finished(1)
            assertEquals(RunState.ERROR, result.run.status)
            assertTrue(result.blocks.getValue(7u).errored)
            checkFinalCounters(result)
            assertTrue(client.get("$runs/1/logs").bodyAsText().contains("failed step"))
        }

    @Test
    fun cancelsRun() =
        http {
            createGraph("Thread.sleep(15000)")
            assertEquals(HttpStatusCode.Accepted, send(history).status)
            withTimeout(10000L) {
                while (details(1).blocks.getValue(7u).numRunning == 0) delay(50)
            }
            assertEquals(HttpStatusCode.Conflict, client.delete("$pipelines/1").status)
            assertEquals(HttpStatusCode.Accepted, send("$runs/1/cancel").status)
            val result = finished(1)
            assertEquals(RunState.CANCELLED, result.run.status)
            checkFinalCounters(result)
            assertEquals(HttpStatusCode.NoContent, client.delete("$pipelines/1").status)
            assertEquals("Test", details(1).pipeline.name)
        }

    private suspend fun ApplicationTestBuilder.ids(path: String) =
        json.decodeFromString<List<RunSummary>>(client.get(path).bodyAsText()).map { it.id }

    private suspend fun ApplicationTestBuilder.occupyWorkers() {
        createGraph("Thread.sleep(30000)")
        repeat(4) { assertEquals(HttpStatusCode.Accepted, send(history).status) }
        withTimeout(15000L) {
            while ((1..4).any { details(it).run.status != RunState.RUNNING }) delay(100)
        }
    }

    @Test
    fun queuedRunUsesOriginalGraphAndScript() =
        http {
            occupyWorkers()
            saveScript(2, "err.write('original')")
            assertEquals(HttpStatusCode.Accepted, send(history).status)
            saveScript(3, "err.write('changed')")
            val updated =
                client.put("$pipelines/1") {
                    contentType(ContentType.Application.Json)
                    setBody(
                        """
                        {"name":"Changed","version":1,"directory":null,"parameters":[],"blocks":[],"connections":[]}
                        """.trimIndent(),
                    )
                }
            assertEquals(HttpStatusCode.OK, updated.status)
            assertEquals(RunState.PENDING, details(5).run.status)
            assertEquals(HttpStatusCode.Accepted, send("$runs/1/cancel").status)
            val result = finished(5)
            assertEquals(RunState.FINISHED, result.run.status)
            assertEquals("Test", result.pipeline.name)
            assertTrue(client.get("$runs/5/logs").bodyAsText().contains("original"))
        }

    @Test
    fun cancelsQueuedRunAndKeepsActiveRunsFirst() =
        http {
            occupyWorkers()
            assertEquals(HttpStatusCode.Accepted, send(history).status)
            assertEquals(RunState.PENDING, details(5).run.status)
            assertEquals(HttpStatusCode.Accepted, send("$runs/5/cancel").status)
            assertEquals(HttpStatusCode.Accepted, send("$runs/1/cancel").status)
            assertEquals(RunState.CANCELLED, finished(5).run.status)
            assertEquals(null, details(5).run.startedAt)
            val active = listOf(4u, 3u, 2u)
            val terminal = listOf(5u, 1u)
            assertEquals(active + terminal, ids(history))
            assertEquals(active + terminal, ids(runs))
            assertEquals(active, ids("$runs?active=true"))
            assertEquals(terminal, ids("$runs?active=false"))
            assertEquals(HttpStatusCode.BadRequest, client.get("$runs?active=unknown").status)
        }

    @Test
    fun validatesParametersAndListsNewestFirst() =
        http {
            assertEquals(HttpStatusCode.NotFound, send(history).status)
            assertEquals(HttpStatusCode.NotFound, client.get("$runs/1").status)
            assertEquals(HttpStatusCode.BadRequest, client.get("$runs/0").status)
            val param = """{"key":"p","label":"P","type":{"type":"bool"},"bindable":false}"""
            assertEquals(HttpStatusCode.Created, send(pipelines, """{"name":"Test","parameters":[$param]}""").status)
            assertEquals(HttpStatusCode.BadRequest, send(history).status)
            val wrong = """{"parameters":{"p":{"type":"string","value":"x"}}}"""
            assertEquals(HttpStatusCode.BadRequest, send(history, wrong).status)
            repeat(2) {
                val request = """{"parameters":{"p":{"type":"bool","value":true}}}"""
                assertEquals(HttpStatusCode.Accepted, send(history, request).status)
            }
            for (id in 1..2) assertEquals(RunState.FINISHED, finished(id).run.status)
            val list = json.decodeFromString<List<RunSummary>>(client.get(history).bodyAsText())
            assertEquals(listOf(2u, 1u), list.map { it.id })
            assertEquals(client.get(history).bodyAsText(), client.get(runs).bodyAsText())
        }

    @Test
    fun solverDraftCanBeSavedAndExecuted() =
        http {
            val png = """{"type":"builtin","builtinId":"PNG"}"""
            val search = send("/api/v1/solver/find", """{"inputType":$png,"outputType":$png}""")
            val plan = json.decodeFromString<PlanResponse>(search.bodyAsText())
            assertTrue(plan.choices.isEmpty())
            val source = Files.writeString(directory.resolve("in.png"), "original")
            val target = directory.resolve("out.png")
            assertEquals(RunState.FINISHED, executePlan(plan, source, target).run.status)
            assertEquals("original", Files.readString(target))
        }

    @Test
    fun solverRunsDynamicGroovyWithDefaultFormat() =
        http {
            assertEquals(HttpStatusCode.Created, send(types, """{"name":"Convert"}""").status)
            storeScript(
                1,
                """
                blockType { name 'Convert' }
                params { string('format').defaultValue('BMP') }
                inputs { input('source').type(Types.PNG).required(true) }
                outputs {
                    if (inputs.source.isConnected) {
                        output('result').type(params.format == 'BMP' ? Types.BMP : Types.JPEG)
                    }
                }
                run {
                    def image = javax.imageio.ImageIO.read(inputs.source.path.toFile())
                    javax.imageio.ImageIO.write(image, params.format, outputs.result.path.toFile())
                }
                """.trimIndent(),
            )
            val png = """{"type":"builtin","builtinId":"PNG"}"""

            suspend fun find(format: String) =
                send(
                    "/api/v1/solver/find",
                    """{"inputType":$png,"outputType":{"type":"builtin","builtinId":"$format"}}""",
                )
            assertTrue(find("JPEG").bodyAsText().contains("impossible"))
            val result = find("BMP")
            assertEquals(HttpStatusCode.OK, result.status, result.bodyAsText())
            val plan = json.decodeFromString<PlanResponse>(result.bodyAsText())
            val source = directory.resolve("in.png")
            val target = directory.resolve("out.bmp")
            val image = BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB)
            image.setRGB(1, 1, 0x123456)
            ImageIO.write(image, "png", source.toFile())
            val completed = executePlan(plan, source, target)
            assertEquals(RunState.FINISHED, completed.run.status, client.get("$runs/1/logs").bodyAsText())
            assertEquals(4, completed.blocks.size)
            assertEquals("BM", Files.newInputStream(target).use { String(it.readNBytes(2)) })
            assertEquals(image.getRGB(1, 1), ImageIO.read(target.toFile()).getRGB(1, 1))
        }

    private suspend fun ApplicationTestBuilder.executePlan(
        plan: PlanResponse,
        source: Path,
        target: Path,
    ): RunResponse {
        val draft = send("/api/v1/solver/build", """{"planId":"${plan.planId}"}""")
        assertEquals(HttpStatusCode.OK, draft.status, draft.bodyAsText())
        assertEquals("[]", client.get(pipelines).bodyAsText())
        val graph = draft.bodyAsText().removePrefix("{")
        val saved = send(pipelines, """{"name":"Convert",$graph""")
        assertEquals(HttpStatusCode.Created, saved.status, saved.bodyAsText())
        val run =
            send(
                history,
                """
                {"parameters":{
                    "path":{"type":"filePath","value":"$source"},
                    "outputPath":{"type":"filePath","value":"$target"}
                }}
                """.trimIndent(),
            )
        assertEquals(HttpStatusCode.Accepted, run.status, run.bodyAsText())
        return finished(1)
    }
}
