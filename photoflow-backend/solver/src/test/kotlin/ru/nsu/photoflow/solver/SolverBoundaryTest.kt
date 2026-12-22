package ru.nsu.photoflow.solver

import ru.nsu.photoflow.core.artifact_types.AnyFile
import ru.nsu.photoflow.core.artifact_types.ArtifactPattern
import ru.nsu.photoflow.core.artifact_types.FileType
import ru.nsu.photoflow.core.artifact_types.ListType
import ru.nsu.photoflow.core.block_types.BlockInputState
import ru.nsu.photoflow.core.block_types.BlockType
import ru.nsu.photoflow.core.block_types.BlockTypeId
import ru.nsu.photoflow.core.block_types.BuiltinBlockTypeId
import ru.nsu.photoflow.core.block_types.builtin.CastBlockType
import ru.nsu.photoflow.core.parameters.EnumType
import ru.nsu.photoflow.core.parameters.EnumValue
import ru.nsu.photoflow.core.parameters.EnumVariantInfo
import ru.nsu.photoflow.core.parameters.FilePathType
import ru.nsu.photoflow.core.parameters.ParamValueSet
import ru.nsu.photoflow.core.signature.BlockSignature
import ru.nsu.photoflow.core.signature.InputConstraint
import ru.nsu.photoflow.core.signature.OutputPortDefinition
import ru.nsu.photoflow.core.signature.OutputPortSet
import ru.nsu.photoflow.core.signature.OutputType
import ru.nsu.photoflow.core.signature.ParamDefinition
import ru.nsu.photoflow.core.signature.ParamSchema
import ru.nsu.photoflow.core.signature.TypeTag
import ru.nsu.photoflow.core.signature.ValueScope
import ru.nsu.photoflow.solver.FindPipelinesResult.Impossible
import ru.nsu.photoflow.solver.FindPipelinesResult.Success
import ru.nsu.photoflow.solver.FindPipelinesResult.Truncated
import java.util.concurrent.CancellationException
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class SolverBoundaryTest {
    private val source = StubCatalog.import
    private val raw = StubCatalog.RAW
    private val jpeg = StubCatalog.JPEG
    private val direct = StubCatalog.rawToJpeg
    private val alternatives = listOf(source, direct, StubCatalog.rawConverterA, StubCatalog.tiffToJpeg)

    private fun PipelineSolver.find() = findPipelines(raw, jpeg, emptySet())

    @Test
    fun identityAtZeroLengthExportsWithoutCast() {
        val solver = PipelineSolver(listOf(source, direct), maxLen = 0, maxStates = 1)
        val result = assertIs<Success>(solver.findPipelines(raw, raw, emptySet()))
        assertFalse(result.truncated)
        assertTrue(result.choices.isEmpty())
        val graph = solver.createPipeline(result.plan, emptyList())
        assertEquals(listOf(source.id, BuiltinIds.EXPORT), graph.data.blocks.map { it.typeId })
        assertEquals(
            "file",
            graph.data.connections
                .single()
                .toPort,
        )
        assertIs<Truncated>(solver.find())
    }

    @Test
    fun exactLimitsAreInclusive() {
        val solver =
            PipelineSolver(
                listOf(source, direct),
                maxDepth = 0,
                maxLen = 1,
                maxStates = 2,
                maxChains = 1,
                maxExpansions = 2,
                maxChecks = 3,
            )
        assertFalse(assertIs<Success>(solver.find()).truncated)
    }

    @Test
    fun depthLimitDistinguishesUnexploredFromImpossible() {
        val catalog = listOf(StubCatalog.importGroup, StubCatalog.split, direct, StubCatalog.collect)

        fun nested(type: ArtifactPattern) = ListType(ListType(type))

        fun search(depth: Int) =
            PipelineSolver(catalog, maxDepth = depth)
                .findPipelines(nested(raw), nested(jpeg), emptySet())
        assertIs<Truncated>(search(1))
        assertIs<Success>(search(2))
    }

    @Test
    fun invalidLimitsAndAmbiguousIdsFailEarly() {
        assertFailsWith<IllegalArgumentException> { PipelineSolver(alternatives, maxChecks = 0) }
        assertFailsWith<IllegalArgumentException> { PipelineSolver(alternatives, maxDepth = -1) }
        assertFailsWith<IllegalArgumentException> { PipelineSolver(alternatives, maxChains = 0) }
        assertFailsWith<IllegalArgumentException> { PipelineSolver(listOf(source, source)) }
        assertFailsWith<IllegalArgumentException> { PipelineSolver(alternatives, groupSplitId = BuiltinIds.COLLECT) }
        assertIs<Impossible>(PipelineSolver(emptyList()).find())
    }

    @Test
    fun catalogOrderAndSubsequentMutationDoNotChangePlans() {
        val catalog = alternatives.toMutableList()
        val solver = PipelineSolver(catalog)
        val expected = assertIs<Success>(solver.find())
        catalog.clear()
        assertEquals(expected, solver.find())
        assertEquals(expected, PipelineSolver(alternatives.reversed()).find())
        solver.createPipeline(
            expected.plan,
            listOf(
                expected.choices
                    .single()
                    .options
                    .last(),
            ),
        )
    }

    @Test
    fun selectionsMustBelongToTheirPlan() {
        val solver = PipelineSolver(alternatives)
        val result = assertIs<Success>(solver.find())
        val first =
            result.choices
                .single()
                .options
                .first()
        val foreign =
            assertIs<Success>(solver.find())
                .choices
                .single()
                .options
                .first()
        for (invalid in listOf(emptyList(), listOf(first, first), listOf(foreign), listOf(first.copy(id = -1)))) {
            assertFailsWith<IllegalArgumentException> { solver.createPipeline(result.plan, invalid) }
        }
    }

    @Test
    fun cancellationDoesNotPoisonNextSearch() {
        val solver = PipelineSolver(alternatives)
        var calls = 0
        assertFailsWith<CancellationException> {
            solver.findPipelines(raw, jpeg, emptySet()) { ++calls == 4 }
        }
        assertIs<Success>(solver.find())
    }

    @Test
    fun hugeEnumProductIsLazyAndBounded() {
        val binary = EnumType(EnumVariantInfo("b"), EnumVariantInfo("a"))
        val params = ParamSchema(List(40) { ParamDefinition("p$it", "Flag $it", binary) })
        val block =
            StubBlock(
                id = BlockTypeId.User(500u),
                name = "Configurable",
                constraint = InputConstraint(raw),
                outputPattern = { jpeg },
                params = params,
            )
        val solver = PipelineSolver(listOf(source, block), maxChecks = 5)
        val result = assertIs<Success>(solver.find())
        assertTrue(result.truncated)
        val options = result.choices.single().options
        assertEquals(2, options.size)
        val graph = solver.createPipeline(result.plan, listOf(options.first()))
        assertEquals(
            40,
            graph.data.blocks
                .single { it.typeId == block.id }
                .params.size,
        )
        assertTrue(
            graph.data.blocks
                .single { it.typeId == block.id }
                .params.values
                .all { it == EnumValue("a") },
        )
        assertIs<Truncated>(PipelineSolver(listOf(source, block), maxChecks = 2).find())
    }

    @Test
    fun executionRootDoesNotImplySource() {
        val sink =
            object : CatalogBlock by source {
                override val id = BlockTypeId.User(501u)
                override val isSource = false

                override fun getSignature() = source.getSignature().copy(isRoot = true)

                override fun getSignature(
                    blockId: UInt,
                    params: ParamValueSet,
                    inputs: BlockInputState,
                ) = getSignature()
            }
        assertIs<Impossible>(PipelineSolver(listOf(sink)).findPipelines(raw, raw, emptySet()))
    }

    @Test
    fun sourceTagsAndPathFiltersAreEnforced() {
        val tag = TypeTag("already-processed")
        val taggedSource =
            object : CatalogBlock {
                override val id = BlockTypeId.User(600u)
                override val isSource = true

                override fun getSignature(
                    blockId: UInt,
                    params: ParamValueSet,
                    inputs: BlockInputState,
                ) = BlockSignature(
                    name = "TaggedRaw",
                    isRoot = true,
                    outputs = OutputPortSet(OutputPortDefinition("file", "File", OutputType(AnyFile, setOf(tag)))),
                    params = ParamSchema(ParamDefinition("path", "Path", FilePathType(listOf(raw)))),
                )
            }
        val blocked =
            StubBlock(
                BlockTypeId.User(601u),
                "Only unprocessed",
                constraint = InputConstraint(raw, prohibitedTags = setOf(tag)),
                outputPattern = { jpeg },
            )
        val solver = PipelineSolver(listOf(taggedSource, blocked))
        assertIs<Impossible>(solver.findPipelines(jpeg, jpeg, emptySet()))
        assertIs<Impossible>(solver.find())
        val identity = assertIs<Success>(solver.findPipelines(raw, raw, setOf(tag)))
        assertEquals(
            taggedSource.id,
            solver
                .createPipeline(identity.plan, emptyList())
                .data.blocks
                .single()
                .typeId,
        )
        assertFailsWith<IllegalArgumentException> {
            PipelineSolver(listOf(source)).createPipeline(identity.plan, emptyList())
        }
    }

    @Test
    fun tagsAreSnapshottedBeforeAssembly() {
        val tags = mutableSetOf(StubCatalog.TAG_COLOR)
        val solver = PipelineSolver(listOf(source))
        val result = assertIs<Success>(solver.findPipelines(raw, raw, tags, tags))
        tags.clear()
        assertEquals(setOf(StubCatalog.TAG_COLOR), result.plan.start.tags)
        assertEquals(result.plan.start.tags, result.plan.goal.outputTags)
    }

    @Test
    fun castOnlyNarrowsTheImportedFile() {
        val cast =
            object : CatalogBlock, BlockType by CastBlockType {
                override val id = BlockTypeId.Builtin(BuiltinBlockTypeId.CAST)
            }
        assertEquals(
            FileType.Builtin(ru.nsu.photoflow.core.artifact_types.BuiltinType.JPEG),
            cast
                .getSignature()
                .outputs
                .single()
                .type.pattern,
        )
        val solver = PipelineSolver(listOf(source, cast), maxLen = 1)
        assertIs<Impossible>(solver.find())
        val withConverter = PipelineSolver(listOf(source, cast, direct))
        val result = assertIs<Success>(withConverter.find())
        val graph = withConverter.createPipeline(result.plan, emptyList())
        assertEquals(
            listOf(source.id, BuiltinIds.CAST, direct.id, BuiltinIds.EXPORT),
            graph.data.blocks.map { it.typeId },
        )
        assertEquals(
            EnumValue("RAW"),
            graph.data.blocks
                .elementAt(1)
                .params["type"],
        )
    }

    @Test
    fun manyParallelEdgesRespectChainLimitAndHaveDistinctLabels() {
        val catalog =
            List(2_000) { i ->
                StubBlock(
                    BlockTypeId.User(i.toUInt()),
                    "Same display name",
                    constraint = InputConstraint(raw),
                    outputPattern = { jpeg },
                )
            }
        val solver = PipelineSolver(catalog + source, maxChains = 8)
        val result = assertIs<Success>(solver.find())
        val options = result.choices.single().options
        assertTrue(result.truncated)
        assertEquals(8, options.map { it.description }.distinct().size)
        assertEquals(
            8,
            options
                .map {
                    solver
                        .createPipeline(result.plan, listOf(it))
                        .data.blocks
                        .single { block -> block.typeId is BlockTypeId.User }
                        .typeId
                }.distinct()
                .size,
        )
    }

    @Test
    fun longChainsDoNotUseTheJvmCallStack() {
        val length = 3_000

        fun file(i: Int) = FileType.User(setOf(i.toString()))
        val increment =
            StubBlock(
                BlockTypeId.User(900u),
                "Next",
                constraint = InputConstraint(AnyFile),
                outputPattern = { pattern ->
                    val key = (pattern as? FileType.User)?.suffixes?.single()?.toInt() ?: 0
                    file(key + 1)
                },
            )
        val solver = PipelineSolver(listOf(source, increment), maxLen = length)
        val result = assertIs<Success>(solver.findPipelines(file(0), file(length), emptySet()))
        assertFalse(result.truncated)
        assertEquals(
            length + 1,
            solver
                .createPipeline(result.plan, emptyList())
                .data.connections.size,
        )
    }

    @Test
    fun malformedSplitCannotOpenScopeWithWrongElementType() {
        val split =
            object : CatalogBlock {
                override val id = BuiltinIds.SPLIT

                override fun getSignature(
                    blockId: UInt,
                    params: ParamValueSet,
                    inputs: BlockInputState,
                ): BlockSignature {
                    val signature = StubCatalog.split.getSignature(blockId, params, inputs)
                    val output = signature.outputs.single()
                    return signature.copy(outputs = OutputPortSet(output.copy(type = output.type.copy(pattern = jpeg))))
                }
            }
        val solver = PipelineSolver(listOf(StubCatalog.importGroup, split, StubCatalog.collect))
        assertIs<Impossible>(solver.findPipelines(ListType(raw), ListType(jpeg), emptySet()))
    }

    @Test
    fun globalOnlyBlockCannotConsumeGroupElement() {
        val global =
            StubBlock(
                BlockTypeId.User(701u),
                "Global",
                constraint = InputConstraint(raw, scope = ValueScope.GLOBAL),
                outputPattern = { jpeg },
            )
        val catalog = listOf(source, StubCatalog.importGroup, StubCatalog.split, global, StubCatalog.collect)
        val solver = PipelineSolver(catalog)
        assertIs<Success>(solver.find())
        assertIs<Impossible>(solver.findPipelines(ListType(raw), ListType(jpeg), emptySet()))
    }

    @Test
    fun faultyCatalogEntryIsIdentified() {
        val broken =
            object : CatalogBlock {
                override val id = BlockTypeId.User(702u)

                override fun getSignature(
                    blockId: UInt,
                    params: ParamValueSet,
                    inputs: BlockInputState,
                ): BlockSignature = error("Invalid definition")
            }
        val error = assertFailsWith<IllegalArgumentException> { PipelineSolver(listOf(source, broken)) }
        assertTrue(error.message.orEmpty().contains(broken.id.toString()))
        assertIs<IllegalStateException>(error.cause)
    }

    @Test
    fun interruptedThreadRetainsInterruptFlag() {
        val solver = PipelineSolver(alternatives)
        val thread = Thread.currentThread()
        thread.interrupt()
        try {
            assertFailsWith<CancellationException> { solver.find() }
            assertTrue(thread.isInterrupted)
        } finally {
            Thread.interrupted()
        }
    }

    @Test
    fun smallRandomCatalogsMatchExhaustiveSimplePaths() {
        val random = Random(741)
        val types = List(5) { FileType.User(setOf("F$it")) }
        repeat(100) { sample ->
            val edges =
                buildList {
                    for (from in types.indices) {
                        for (to in types.indices) {
                            if (from != to && random.nextInt(100) < 40) add(from to to)
                        }
                    }
                }
            val blocks =
                edges.mapIndexed { i, (from, to) ->
                    StubBlock(
                        BlockTypeId.User(i.toUInt()),
                        "Block $i",
                        constraint = InputConstraint(types[from]),
                        outputPattern = { types[to] },
                    )
                }
            val expected = mutableSetOf<List<BlockTypeId>>()

            fun walk(
                node: Int,
                seen: Set<Int>,
                path: List<BlockTypeId>,
            ) {
                if (node == types.lastIndex) {
                    expected += path
                    return
                }
                edges.forEachIndexed { index, (from, to) ->
                    if (node == from && to !in seen) walk(to, seen + to, path + blocks[index].id)
                }
            }
            walk(0, setOf(0), emptyList())
            val solver = PipelineSolver(blocks.shuffled(random) + source)
            val result = solver.findPipelines(types.first(), types.last(), emptySet())
            if (expected.isEmpty()) {
                assertIs<Impossible>(result)
            } else {
                assertIs<Success>(result)
                assertFalse(result.truncated)
                val selections =
                    result.choices.fold(listOf(emptyList<ChoiceOption>())) { paths, choice ->
                        paths.flatMap { prefix -> choice.options.map { prefix + it } }
                    }
                val actual =
                    selections.map { selected ->
                        solver
                            .createPipeline(result.plan, selected)
                            .data.blocks
                            .filter { it.typeId is BlockTypeId.User }
                            .map { it.typeId }
                    }
                assertEquals(expected, actual.toSet(), "sample $sample")
                assertEquals(expected.size, actual.size)
            }
        }
    }
}
