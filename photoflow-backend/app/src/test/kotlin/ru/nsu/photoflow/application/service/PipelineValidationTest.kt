package ru.nsu.photoflow.application.service

import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.koin.core.KoinApplication
import org.koin.dsl.koinApplication
import ru.nsu.photoflow.application.exception.InvalidPipelineException
import ru.nsu.photoflow.core.block_types.BlockTypeId
import ru.nsu.photoflow.core.block_types.BuiltinBlockTypeId
import ru.nsu.photoflow.core.parameters.ParamBinding
import ru.nsu.photoflow.core.parameters.ParamValueSet
import ru.nsu.photoflow.core.pipeline.Block
import ru.nsu.photoflow.core.pipeline.BlockPosition
import ru.nsu.photoflow.core.pipeline.BlockSet
import ru.nsu.photoflow.core.pipeline.Connection
import ru.nsu.photoflow.core.pipeline.Pipeline
import ru.nsu.photoflow.di.appModule
import ru.nsu.photoflow.infrastructure.db.emptyPipelineData
import java.nio.file.Path

class PipelineValidationTest {
    private lateinit var app: KoinApplication
    private lateinit var service: PipelineService
    private lateinit var original: Pipeline
    private val cast = Block(1u, BlockPosition(0.0, 0.0), BlockTypeId.Builtin(BuiltinBlockTypeId.CAST), ParamValueSet())

    @BeforeEach
    fun setup(
        @TempDir directory: Path,
    ) {
        app = koinApplication { modules(appModule("jdbc:sqlite:$directory/test.db")) }
        service = app.koin.get()
        original = service.create(emptyPipelineData("Test"))
    }

    @AfterEach
    fun close() {
        app.close()
    }

    @Test
    fun savesGraphWithoutPersistingInferredDefaults() {
        val blocks = BlockSet(cast.copy(id = 2u), cast)
        val data = original.data.copy(blocks = blocks, connections = setOf(Connection(1u, 2u, "out", "in")))
        val saved = service.save(original.copy(data = data))
        assertEquals(data, service.getById(saved.key.id).data)
    }

    @Test
    fun rejectsMissingOutput() {
        val blocks = BlockSet(cast, cast.copy(id = 2u))
        val data = original.data.copy(blocks = blocks, connections = setOf(Connection(1u, 2u, "missing", "in")))
        val error = assertThrows(InvalidPipelineException::class.java) { service.save(original.copy(data = data)) }
        assertTrue(error.message.orEmpty().contains("missing"), error.message)
        assertEquals(original, service.getById(original.key.id))
    }

    @Test
    fun rejectsCycle() {
        reject("cycle", connection = Connection(1u, 1u, "out", "in"))
    }

    @Test
    fun rejectsMissingDestination() {
        reject("99", connection = Connection(1u, 99u, "out", "in"))
    }

    @Test
    fun rejectsUnknownUserType() {
        reject("unknown type", cast.copy(typeId = BlockTypeId.User(99u)))
    }

    @Test
    fun rejectsUnresolvedParameterBinding() {
        reject("invalid binding", cast.copy(params = ParamValueSet("type" to ParamBinding("missing"))))
    }

    private fun reject(
        reason: String,
        block: Block = cast,
        connection: Connection? = null,
    ) {
        val data = original.data.copy(blocks = BlockSet(block), connections = setOfNotNull(connection))
        val error = assertThrows(InvalidPipelineException::class.java) { service.save(original.copy(data = data)) }
        assertTrue(error.message.orEmpty().contains(reason), error.message)
        assertEquals(original, service.getById(original.key.id))
    }
}
