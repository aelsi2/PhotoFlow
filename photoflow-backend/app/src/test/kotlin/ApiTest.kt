package ru.nsu.photoflow

import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import java.nio.file.Files
import java.sql.DriverManager
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

class ApiTest {
    @Test
    fun editorWorkflow() {
        val file = Files.createTempFile("photoflow", ".db")
        val url = "jdbc:sqlite:$file"
        try {
            DriverManager.getConnection(url).use {
                it.createStatement().execute("CREATE TABLE pipelines(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL)")
                it.createStatement().execute("INSERT INTO pipelines(name) VALUES ('old')")
            }
            testApplication {
                application { module(url) }

                suspend fun api(
                    method: String,
                    path: String,
                    status: Int,
                    json: String? = null,
                ): String {
                    val response =
                        client.request("/api/v1/$path") {
                            this.method = HttpMethod.parse(method)
                            if (json != null) {
                                contentType(ContentType.Application.Json)
                                setBody(json)
                            }
                        }
                    val body = response.bodyAsText()
                    assertEquals(status, response.status.value, "$path $body")
                    return body
                }
                assertContains(api("GET", "pipelines/1", 200), "\"version\":1")
                api("POST", "pipelines", 400, """{"name":"  "}""")
                api("PUT", "pipelines/1", 400, """{"name":" ","version":1}""")
                api("PUT", "pipelines/1", 400, """{"name":"old","version":-1}""")
                api("GET", "pipelines/-1", 400)
                api("POST", "pipelines", 409, """{"name":"old"}""")
                api("POST", "pipelines", 201, """{"name":"new"}""")
                assertContains(api("GET", "block-types", 200), "IMPORT")
                api("DELETE", "block-types/IMPORT", 409)
                api("POST", "block-types", 201, """{"name":"Custom"}""")
                val save = """{"version":1,"signature":{"name":"Custom"},"action":"return 1"}"""
                api("PUT", "block-types/1", 200, save)
                api("PUT", "block-types/1", 409, save)
                val block = """{"id":7,"typeId":{"type":"user","id":1},"params":{},"position":{"x":1,"y":2}}"""
                val graph = """{"name":"changed","version":1,"blocks":[$block]}"""
                assertContains(api("PUT", "pipelines/2", 200, graph), "\"version\":2")
                assertContains(api("GET", "pipelines/2", 200), "\"name\":\"changed\"")
                api("PUT", "pipelines/2", 409, graph)
                api("PUT", "pipelines/2", 400, """{"version":2,"name":"bad","blocks":[$block,$block]}""")
                assertContains(api("GET", "pipelines/2", 200), "\"id\":7")
                api("DELETE", "block-types/1", 409)
                val infer = """{"blockTypeId":{"type":"builtin","builtinId":"SPLIT"}}"""
                assertContains(api("POST", "block-types/infer", 200, infer), "element")
                val change = save.replace("Custom", "Updated").replace("version\":1", "version\":2")
                api("PUT", "block-types/1", 409, change)
                api("PUT", "block-types/1", 200, change.dropLast(1) + ""","confirm":true}""")

                fun builtin(
                    id: Int,
                    name: String,
                ) = """{"id":$id,"typeId":{"type":"builtin","builtinId":"$name"},"params":{},"position":{"x":1,"y":2}}"""
                val blocks = """[${builtin(1, "IMPORT")},${builtin(2, "EXPORT")}]"""
                val edge = """{"fromId":1,"toId":2,"fromPort":"file","toPort":"file"}"""
                val connected = """{"name":"old","version":1,"blocks":$blocks,"connections":[$edge]}"""
                api("PUT", "pipelines/1", 400, connected.replace("file", "missing"))
                api("PUT", "pipelines/1", 400, connected.replace("toId\":2", "toId\":1"))
                api("PUT", "pipelines/1", 200, connected)
                assertContains(api("GET", "pipelines/1", 200), "fromPort")
                api("DELETE", "pipelines/2", 204)
                api("DELETE", "block-types/1", 204)
                api("GET", "block-types/1", 404)
            }
        } finally {
            Files.deleteIfExists(file)
        }
    }
}
