package ru.nsu.photoflow.solver

import ru.nsu.photoflow.core.artifact_types.AnyFile
import ru.nsu.photoflow.core.artifact_types.ArtifactPattern
import ru.nsu.photoflow.core.artifact_types.ListType
import ru.nsu.photoflow.core.block_types.BlockType
import ru.nsu.photoflow.core.block_types.BlockTypeId
import ru.nsu.photoflow.core.block_types.BuiltinBlockTypeId
import ru.nsu.photoflow.core.block_types.builtin.ImportBlockType
import ru.nsu.photoflow.core.parameters.EnumValue
import ru.nsu.photoflow.core.pipeline.Pipeline
import ru.nsu.photoflow.core.signature.TypeTag
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue

class PipelineSolverTest {
    private val solver = StubCatalog.solver()

    @Test
    fun rawToJpegSharpened() {
        val catalog =
            listOf(
                StubCatalog.import,
                StubCatalog.rawConverterA,
                StubCatalog.colorCorrect,
                StubCatalog.formatConverter,
                StubCatalog.sharpen,
            )
        val (_, pipeline) =
            findAndBuild(
                input = StubCatalog.RAW,
                output = StubCatalog.JPEG,
                outputTags = setOf(StubCatalog.TAG_SHARPENED),
                catalog = catalog,
            )
        val names = blockNames(pipeline, catalog)
        assertTrue("RawConverterA" in names)
        assertTrue("ColorCorrect" in names)
        assertTrue("FormatConverter" in names)
        assertTrue("Sharpen" in names)
        assertEquals(
            BlockTypeId.Builtin(BuiltinBlockTypeId.IMPORT),
            pipeline.data.blocks
                .first()
                .typeId,
        )
    }

    @Test
    fun listRawToListJpegWithTags() {
        val catalog =
            listOf(
                StubCatalog.import,
                StubCatalog.importGroup,
                StubCatalog.split,
                StubCatalog.collect,
                StubCatalog.rawConverterA,
                StubCatalog.denoise,
                StubCatalog.sharpen,
                StubCatalog.colorCorrect,
                StubCatalog.formatConverter,
            )
        val (_, pipeline) =
            findAndBuild(
                input = ListType(StubCatalog.RAW),
                output = ListType(StubCatalog.JPEG),
                outputTags = setOf(StubCatalog.TAG_DENOISED, StubCatalog.TAG_SHARPENED),
                catalog = catalog,
            )
        val names = blockNames(pipeline, catalog)
        assertTrue("Split" in names)
        assertTrue("Collect" in names)
        assertTrue("RawConverterA" in names)
        assertTrue("Denoise" in names)
        assertTrue("Sharpen" in names)
    }

    @Test
    fun nestedListPreservesStructure() {
        val nested = ListType(ListType(StubCatalog.RAW))
        val catalog =
            listOf(
                StubCatalog.import,
                StubCatalog.importGroup,
                StubCatalog.split,
                StubCatalog.collect,
                StubCatalog.rawConverterA,
            )
        val (_, pipeline) =
            findAndBuild(
                input = nested,
                output = ListType(ListType(StubCatalog.TIFF)),
                catalog = catalog,
            )
        val names = blockNames(pipeline, catalog)
        assertEquals(2, names.count { it == "Split" })
        assertEquals(2, names.count { it == "Collect" })
    }

    @Test
    fun listJpegToPdfUsesNamedPorts() {
        val catalog = listOf(StubCatalog.import, StubCatalog.importGroup, StubCatalog.contactSheet)
        val (_, pipeline) =
            findAndBuild(
                input = ListType(StubCatalog.JPEG),
                output = StubCatalog.PDF,
                catalog = catalog,
            )
        val sheet = pipeline.data.blocks.first { it.typeId == StubCatalog.contactSheet.id }
        val incoming = pipeline.data.connections.first { it.toId == sheet.id }
        assertEquals("images", incoming.toPort)
        assertTrue(pipeline.data.connections.none { it.fromId == sheet.id })
    }

    @Test
    fun graphUsesNamedPortsAndFormatParam() {
        val catalog =
            listOf(
                StubCatalog.import,
                StubCatalog.colorCorrect,
                StubCatalog.formatConverter,
            )
        val (_, pipeline) =
            findAndBuild(
                input = StubCatalog.TIFF,
                output = StubCatalog.JPEG,
                outputTags = setOf(StubCatalog.TAG_COLOR),
                catalog = catalog,
            )
        val names = blockNames(pipeline, catalog)
        assertTrue("FormatConverter" in names, "blocks=$names")
        val converter = pipeline.data.blocks.first { it.typeId == StubCatalog.formatConverter.id }
        assertEquals(EnumValue("JPEG"), converter.params["format"])
        val toConverter = pipeline.data.connections.first { it.toId == converter.id }
        assertEquals("input", toConverter.toPort)
        assertEquals(
            "output",
            StubCatalog.formatConverter
                .getSignature()
                .outputs
                .single()
                .key,
        )
    }

    @Test
    fun inputTagsSkipDenoise() {
        val catalog = listOf(StubCatalog.import, StubCatalog.denoise)
        val (_, pipeline) =
            findAndBuild(
                input = StubCatalog.JPEG,
                output = StubCatalog.JPEG,
                outputTags = setOf(StubCatalog.TAG_DENOISED),
                inputTags = setOf(StubCatalog.TAG_DENOISED),
                catalog = catalog,
            )
        assertTrue("Denoise" !in blockNames(pipeline, catalog))
    }

    @Test
    fun splitPreservesGroupTags() =
        with(StubCatalog) {
            val catalog = listOf(importGroup, split, rawToJpeg, collect)
            val (_, graph) =
                findAndBuild(
                    input = ListType(RAW),
                    output = ListType(JPEG),
                    outputTags = setOf(TAG_DENOISED),
                    inputTags = setOf(TAG_DENOISED),
                    catalog = catalog,
                )
            assertEquals(listOf("ImportGroup", "Split", "RawToJpeg", "Collect"), blockNames(graph, catalog))
        }

    @Test
    fun removesRedundantRoundTripPair() {
        val catalog =
            listOf(
                StubCatalog.import,
                StubCatalog.split,
                StubCatalog.collect,
                StubCatalog.rawConverterA,
                StubCatalog.tiffToRawRoundTrip,
                StubCatalog.sharpen,
            )
        val (result, pipeline) =
            findAndBuild(
                input = StubCatalog.RAW,
                output = StubCatalog.TIFF,
                outputTags = setOf(StubCatalog.TAG_SHARPENED),
                catalog = catalog,
            )
        val names = blockNames(pipeline, catalog)
        assertTrue(names.count { it == "RawConverterA" } <= 1)
        assertTrue("TiffToRaw" !in names)
        assertTrue(
            result.plan.segments
                .flatten()
                .flatten()
                .none { it.typeId == StubCatalog.tiffToRawRoundTrip.id },
        )
    }

    @Test
    fun acceptsUsesIsSuperNotEquality() {
        val catalog = listOf(StubCatalog.import, StubCatalog.wideJpegIn)
        val (_, pipeline) =
            findAndBuild(
                input = StubCatalog.RAW,
                output = StubCatalog.JPEG,
                catalog = catalog,
            )
        assertTrue("AcceptAnyFileAsJpegOut" in blockNames(pipeline, catalog))
    }

    @Test
    fun nonexistentTagExplained() {
        val result =
            solver.findPipelines(
                inputType = StubCatalog.JPEG,
                outputType = StubCatalog.JPEG,
                outputTags = setOf(TypeTag("does-not-exist")),
            )
        val impossible = assertIs<FindPipelinesResult.Impossible>(result)
        assertTrue(impossible.reason.contains("does-not-exist"))
    }

    @Test
    fun impossibleReturnsReason() {
        val result =
            StubCatalog
                .solver(listOf(StubCatalog.import, StubCatalog.denoise))
                .findPipelines(
                    inputType = StubCatalog.JPEG,
                    outputType = StubCatalog.PDF,
                    outputTags = emptySet(),
                )
        val impossible = assertIs<FindPipelinesResult.Impossible>(result)
        assertTrue(impossible.reason.isNotBlank())
    }

    @Test
    fun stateLimitDoesNotLookLikeImpossible() {
        val result =
            PipelineSolver(
                catalog = StubCatalog.blocks,
                maxStates = 1,
                maxLen = 14,
                maxChains = 200,
            ).findPipelines(
                inputType = StubCatalog.RAW,
                outputType = StubCatalog.JPEG,
                outputTags = setOf(StubCatalog.TAG_SHARPENED),
            )
        assertIs<FindPipelinesResult.Truncated>(result)
    }

    @Test
    fun fullCatalogSkipsUselessTagsInEveryAlternative() {
        val (result, pipeline) =
            findAndBuild(
                input = StubCatalog.RAW,
                output = StubCatalog.JPEG,
                outputTags = setOf(StubCatalog.TAG_SHARPENED),
                catalog = StubCatalog.blocks,
            )
        val names = blockNames(pipeline)
        assertTrue(names.any { it.startsWith("RawConverter") })
        assertTrue("Sharpen" in names)
        assertTrue("FormatConverter" in names)
        assertTrue("Denoise" !in names)
        assertTrue("Watermark" !in names)
        assertTrue(
            result.plan.segments.flatten().flatten().none {
                it.typeId == StubCatalog.denoise.id || it.typeId == StubCatalog.watermark.id
            },
        )
    }

    @Test
    fun lowMaxChainsStillReturnsShortestLayer() {
        val result =
            PipelineSolver(
                catalog = StubCatalog.blocks,
                maxChains = 3,
            ).findPipelines(
                inputType = StubCatalog.RAW,
                outputType = StubCatalog.JPEG,
                outputTags = setOf(StubCatalog.TAG_SHARPENED),
            )
        assertIs<FindPipelinesResult.Success>(result)
    }

    @Test
    fun twoConverterAlternativesRemainSelectable() {
        val catalog =
            listOf(
                StubCatalog.import,
                StubCatalog.rawConverterA,
                StubCatalog.rawConverterB,
                StubCatalog.colorCorrect,
                StubCatalog.formatConverter,
                StubCatalog.sharpen,
            )
        val result =
            PipelineSolver(catalog = catalog, maxChains = 2).findPipelines(
                inputType = StubCatalog.RAW,
                outputType = StubCatalog.JPEG,
                outputTags = setOf(StubCatalog.TAG_SHARPENED),
            )
        val success = assertIs<FindPipelinesResult.Success>(result)
        val typeNames =
            success.plan.segments
                .flatten()
                .flatten()
                .map { it.typeName }
                .toSet()
        assertTrue("RawConverterA" in typeNames, "strategies=$typeNames")
        assertTrue("RawConverterB" in typeNames, "strategies=$typeNames")
    }

    @Test
    fun bothTagOrdersBuildDistinctLinearGraphs() =
        with(StubCatalog) {
            val catalog = listOf(import, sharpen, denoise)
            val local = PipelineSolver(catalog)
            val result =
                assertIs<FindPipelinesResult.Success>(
                    local.findPipelines(JPEG, JPEG, setOf(TAG_DENOISED, TAG_SHARPENED)),
                )
            val orders =
                result.choices.single().options.map { option ->
                    val graph = local.createPipeline(result.plan, listOf(option))
                    val pairs = graph.data.blocks.zipWithNext { a, b -> a.id to b.id }
                    assertEquals(
                        pairs.toSet(),
                        graph.data.connections
                            .map { it.fromId to it.toId }
                            .toSet(),
                    )
                    blockNames(graph, catalog)
                }
            assertEquals(
                setOf(
                    listOf("Import", "Cast", "Sharpen", "Denoise", "Export"),
                    listOf("Import", "Cast", "Denoise", "Sharpen", "Export"),
                ),
                orders.toSet(),
            )
        }

    @Test
    fun openScopeCannotProduceStandaloneFile(): Unit =
        with(StubCatalog) {
            assertIs<FindPipelinesResult.Impossible>(
                PipelineSolver(listOf(importGroup, split, collect))
                    .findPipelines(ListType(JPEG), JPEG, emptySet()),
            )
        }

    @Test
    fun collectBeforeContactSheet() =
        with(StubCatalog) {
            val catalog = listOf(importGroup, split, collect, wideJpegIn, contactSheet)
            val (_, graph) = findAndBuild(ListType(RAW), PDF, catalog = catalog)
            assertEquals(
                listOf("ImportGroup", "Split", "AcceptAnyFileAsJpegOut", "Collect", "ContactSheet"),
                blockNames(graph, catalog),
            )
        }

    @Test
    fun builtinImportStartsAnIdentityChainWithoutExecutionRootFlag() {
        val source =
            object : CatalogBlock, BlockType by ImportBlockType {
                override val id = BuiltinIds.IMPORT
            }
        assertIs<FindPipelinesResult.Success>(
            PipelineSolver(listOf(source)).findPipelines(StubCatalog.PNG, StubCatalog.PNG, emptySet()),
        )
    }

    @Test
    fun goalUsesExactTypeAndAcceptsExtraTags() =
        with(StubCatalog) {
            val state = State(JPEG, setOf(TAG_DENOISED, TAG_COLOR), 0)
            assertTrue(state.matchesGoal(JPEG, setOf(TAG_COLOR)))
            assertTrue(!state.matchesGoal(AnyFile, setOf(TAG_COLOR)))
        }

    @Test
    fun directAndIndirectConversionsBothReachJpeg() =
        with(StubCatalog) {
            val catalog = listOf(import, rawConverterA, tiffToJpeg, rawToJpeg, denoise)
            val local = PipelineSolver(catalog)
            val result = assertIs<FindPipelinesResult.Success>(local.findPipelines(RAW, JPEG, emptySet()))
            val routes =
                result.choices.single().options.map { option ->
                    blockNames(local.createPipeline(result.plan, listOf(option)), catalog)
                }
            assertEquals(
                listOf(
                    listOf("Import", "Cast", "RawToJpeg", "Export"),
                    listOf("Import", "Cast", "RawConverterA", "TiffToJpeg", "Export"),
                ),
                routes,
            )
            assertTrue(!result.truncated)
        }

    @Test
    fun chainLimitKeepsDirectRouteFirst() =
        with(StubCatalog) {
            val catalog = listOf(import, rawConverterA, tiffToJpeg, rawToJpeg)
            val local = PipelineSolver(catalog, maxChains = 1)
            val result = assertIs<FindPipelinesResult.Success>(local.findPipelines(RAW, JPEG, emptySet()))
            assertTrue(result.truncated)
            val graph = local.createPipeline(result.plan, emptyList())
            assertEquals(listOf("Import", "Cast", "RawToJpeg", "Export"), blockNames(graph, catalog))
        }

    @Test
    fun limitsDoNotHideIncompleteEnumeration(): Unit =
        with(StubCatalog) {
            val catalog = listOf(import, rawConverterA, tiffToJpeg, rawToJpeg)
            val partial = PipelineSolver(catalog, maxLen = 1).findPipelines(RAW, JPEG, emptySet())
            assertTrue(assertIs<FindPipelinesResult.Success>(partial).truncated)
            val stopped = PipelineSolver(catalog, maxExpansions = 1).findPipelines(RAW, JPEG, emptySet())
            assertIs<FindPipelinesResult.Truncated>(stopped)
        }

    @Test
    fun incompleteProductCannotInventFourthCombination() =
        with(StubCatalog) {
            val catalog = listOf(import, rawConverterA, rawConverterB, tiffToJpeg, tiffToJpegB)
            val full = PipelineSolver(catalog).findPipelines(RAW, JPEG, emptySet())
            val choices = assertIs<FindPipelinesResult.Success>(full).choices
            assertEquals(listOf(2, 2), choices.map { it.options.size })

            val local = PipelineSolver(catalog, maxChains = 3)
            val result = assertIs<FindPipelinesResult.Success>(local.findPipelines(RAW, JPEG, emptySet()))
            assertTrue(result.truncated)
            val options = result.choices.single().options
            assertEquals(3, options.size)
            val routes =
                options.map { option ->
                    val pipeline = local.createPipeline(result.plan, listOf(option))
                    pipeline.data.blocks.map { it.typeId }
                }
            assertEquals(3, routes.distinct().size)
        }

    @Test
    fun assemblyRejectsStalePortAndWrongGoal(): Unit =
        with(StubCatalog) {
            val local = PipelineSolver(listOf(import, rawToJpeg))
            val result = assertIs<FindPipelinesResult.Success>(local.findPipelines(RAW, JPEG, emptySet()))
            val plan = result.plan
            val move =
                plan.segments
                    .single()
                    .single()
                    .single()
            val invalid = plan.copy(segments = listOf(listOf(listOf(move.copy(portTo = "missing")))))
            assertFailsWith<IllegalArgumentException> { local.createPipeline(invalid, emptyList()) }
            assertFailsWith<IllegalArgumentException> {
                local.createPipeline(plan.copy(goal = SearchGoal(PNG, emptySet())), emptyList())
            }
        }

    private fun findAndBuild(
        input: ArtifactPattern,
        output: ArtifactPattern,
        outputTags: Set<TypeTag> = emptySet(),
        inputTags: Set<TypeTag> = emptySet(),
        catalog: List<CatalogBlock> = StubCatalog.blocks,
    ): Pair<FindPipelinesResult.Success, Pipeline> {
        val local = StubCatalog.solver(catalog)
        val result =
            assertIs<FindPipelinesResult.Success>(
                local.findPipelines(input, output, outputTags, inputTags),
            )
        val selected = result.choices.map { it.options.first() }
        return result to local.createPipeline(result.plan, selected)
    }

    private fun blockNames(
        pipeline: Pipeline,
        catalog: List<CatalogBlock> = StubCatalog.blocks,
    ): List<String> =
        pipeline.data.blocks.map { block ->
            catalog.firstOrNull { it.id == block.typeId }?.getSignature()?.name
                ?: (block.typeId as BlockTypeId.Builtin)
                    .builtinId.name
                    .lowercase()
                    .replaceFirstChar { it.uppercase() }
        }
}
