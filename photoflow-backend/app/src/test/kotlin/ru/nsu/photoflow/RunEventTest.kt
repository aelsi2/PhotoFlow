package ru.nsu.photoflow

import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.jetbrains.exposed.v1.jdbc.Database
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import ru.nsu.photoflow.application.model.RunState
import ru.nsu.photoflow.core.parameters.ParamValueSet
import ru.nsu.photoflow.core.pipeline.Pipeline
import ru.nsu.photoflow.core.pipeline.PipelineKey
import ru.nsu.photoflow.core.runs.events.BlockStatus
import ru.nsu.photoflow.core.runs.events.BlockStatusUpdate
import ru.nsu.photoflow.core.runs.events.Log
import ru.nsu.photoflow.core.runs.events.LogSeverity
import ru.nsu.photoflow.core.runs.events.RunStatus
import ru.nsu.photoflow.core.runs.events.RunStatusUpdate
import ru.nsu.photoflow.infrastructure.db.emptyPipelineData
import ru.nsu.photoflow.infrastructure.execution.RunEventWriter
import ru.nsu.photoflow.infrastructure.repository.SqliteRunRepository
import java.nio.file.Path
import java.sql.DriverManager

class RunEventTest {
    @TempDir
    lateinit var directory: Path
    private val url get() = "jdbc:sqlite:$directory/events.db"
    private val pipeline = Pipeline(PipelineKey(1u, 1u), emptyPipelineData("Test"))
    private val active = BlockStatusUpdate(1u, 7u, BlockStatus(3, 5, 2, 1, true))
    private val terminal = RunStatusUpdate(1u, RunStatus.ERROR)
    private val finalBlock =
        active.copy(
            blockStatus = active.blockStatus.copy(numRunning = 0, numQueued = 0),
            timestampMs = terminal.timestampMs,
        )

    private fun repository() = SqliteRunRepository(Database.connect(url, "org.sqlite.JDBC"))

    private fun sql(statement: String) {
        DriverManager.getConnection(url).use { db -> db.createStatement().use { it.execute(statement) } }
    }

    private fun reject(condition: String) {
        sql(
            """
            CREATE TRIGGER reject_event BEFORE INSERT ON run_events WHEN $condition
            BEGIN SELECT RAISE(ABORT, 'Test write failure'); END
            """.trimIndent(),
        )
    }

    private fun awaitTerminal(runs: SqliteRunRepository) =
        runBlocking {
            withTimeout(5000L) {
                while (runs.find(1u)!!.summary.finishedAt == null) delay(50)
            }
        }

    @Test
    fun retriesTerminalWriteAtomicallyWithoutDuplicateEvents() {
        val runs = repository()
        runs.create(pipeline, ParamValueSet())
        runs.record(active)
        RunEventWriter(runs).use { writer ->
            reject("NEW.payload LIKE '%pipelineStatus%'")
            writer.record(terminal)
            val before = runs.find(1u)!!
            assertEquals(null, before.summary.finishedAt)
            assertEquals(active.blockStatus, before.blocks[7u])
            assertEquals(listOf(active), runs.events(1u, 0).map { it.event })
            sql("DROP TRIGGER reject_event")
            awaitTerminal(runs)
            writer.record(terminal)
            writer.record(active)
        }
        val after = runs.find(1u)!!
        assertEquals(RunState.ERROR, after.summary.status)
        assertEquals(terminal.timestampMs, after.summary.finishedAt)
        assertEquals(finalBlock.blockStatus, after.blocks[7u])
        assertEquals(listOf(active, finalBlock, terminal), runs.events(1u, 0).map { it.event })
    }

    @Test
    fun preservesOrderDuringFailureAndAllowsOtherRunsToFinish() {
        val runs = repository()
        repeat(2) { runs.create(pipeline, ParamValueSet()) }
        val log = Log(1u, severity = LogSeverity.INFO, message = "hello")
        RunEventWriter(runs).use { writer ->
            reject("NEW.is_log = 1")
            writer.record(log)
            writer.record(active)
            writer.record(terminal)
            writer.record(RunStatusUpdate(2u, RunStatus.FINISHED))
            assertEquals(RunState.FINISHED, runs.find(2u)!!.summary.status)
            assertEquals(0, runs.events(1u, 0).size)
            sql("DROP TRIGGER reject_event")
            awaitTerminal(runs)
        }
        assertEquals(listOf(log, active, finalBlock, terminal), runs.events(1u, 0).map { it.event })
    }

    @Test
    fun permanentLogFailureDoesNotBlockCompletion() {
        val runs = repository()
        runs.create(pipeline, ParamValueSet())
        val finished = RunStatusUpdate(1u, RunStatus.FINISHED)
        val block = active.copy(blockStatus = active.blockStatus.copy(errored = false))
        RunEventWriter(runs).use { writer ->
            reject("NEW.is_log = 1")
            writer.record(Log(1u, severity = LogSeverity.INFO, message = "unwritable"))
            writer.record(block)
            writer.record(finished)
            awaitTerminal(runs)
            assertEquals(RunState.FINISHED, runs.find(1u)!!.summary.status)
            val events = runs.events(1u, 0).map { it.event }
            assertEquals(block, events.first())
            assertEquals(finished, events.last())
            assertEquals(0, (events[1] as BlockStatusUpdate).blockStatus.numRunning)
        }
    }

    @Test
    fun shutdownSkipsOnlyRejectedLogAndFlushesRemainingEvents() {
        val runs = repository()
        runs.create(pipeline, ParamValueSet())
        val valid = Log(1u, severity = LogSeverity.INFO, message = "valid")
        RunEventWriter(runs).use { writer ->
            reject("NEW.payload LIKE '%unwritable%'")
            writer.record(valid.copy(message = "unwritable"))
            writer.record(valid)
            writer.record(terminal)
        }
        assertEquals(listOf(valid, terminal), runs.events(1u, 0).map { it.event })
    }

    @Test
    fun largeBacklogRetainsLastBlockStateAndTerminalEvent() {
        val runs = repository()
        runs.create(pipeline, ParamValueSet())
        RunEventWriter(runs).use { writer ->
            reject("NEW.run_id = 1")
            repeat(256) {
                writer.record(Log(1u, severity = LogSeverity.DEBUG, message = "line $it"))
            }
            writer.record(active.copy(blockStatus = active.blockStatus.copy(errored = false)))
            writer.record(active)
            writer.record(terminal)
            sql("DROP TRIGGER reject_event")
        }
        val result = runs.find(1u)!!
        assertEquals(RunState.ERROR, result.summary.status)
        assertEquals(finalBlock.blockStatus, result.blocks[7u])
    }

    @Test
    fun recoveryClearsActiveCountersOnlyOnce() {
        val runs = repository()
        runs.create(pipeline, ParamValueSet())
        runs.record(active)
        val recovered = repository()
        assertEquals(finalBlock.blockStatus, recovered.find(1u)!!.blocks[7u])
        assertEquals(3, recovered.events(1u, 0).size)
        assertEquals(3, repository().events(1u, 0).size)
    }
}
