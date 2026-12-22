package ru.nsu.photoflow.solver

import ru.nsu.photoflow.core.artifact_types.AnyFile
import ru.nsu.photoflow.core.artifact_types.AnyType
import ru.nsu.photoflow.core.artifact_types.ArtifactPattern
import ru.nsu.photoflow.core.artifact_types.BuiltinType
import ru.nsu.photoflow.core.artifact_types.FileType
import ru.nsu.photoflow.core.artifact_types.ListType
import ru.nsu.photoflow.core.block_types.BlockInputState
import ru.nsu.photoflow.core.block_types.BlockType
import ru.nsu.photoflow.core.block_types.BlockTypeId
import ru.nsu.photoflow.core.block_types.builtin.CollectBlockType
import ru.nsu.photoflow.core.block_types.builtin.ImportBlockType
import ru.nsu.photoflow.core.block_types.builtin.SplitBlockType
import ru.nsu.photoflow.core.parameters.EnumType
import ru.nsu.photoflow.core.parameters.EnumValue
import ru.nsu.photoflow.core.parameters.EnumVariantInfo
import ru.nsu.photoflow.core.parameters.FilePathType
import ru.nsu.photoflow.core.parameters.ParamValueSet
import ru.nsu.photoflow.core.signature.BlockSignature
import ru.nsu.photoflow.core.signature.InputConstraint
import ru.nsu.photoflow.core.signature.InputPortDefinition
import ru.nsu.photoflow.core.signature.InputPortSet
import ru.nsu.photoflow.core.signature.OutputPortDefinition
import ru.nsu.photoflow.core.signature.OutputPortSet
import ru.nsu.photoflow.core.signature.OutputType
import ru.nsu.photoflow.core.signature.ParamDefinition
import ru.nsu.photoflow.core.signature.ParamSchema
import ru.nsu.photoflow.core.signature.TypeTag
import ru.nsu.photoflow.core.signature.ValueScope

object StubCatalog {
    val RAW: FileType = FileType.Builtin(BuiltinType.RAW)
    val TIFF: FileType = FileType.Builtin(BuiltinType.TIFF)
    val JPEG: FileType = FileType.Builtin(BuiltinType.JPEG)
    val PNG: FileType = FileType.Builtin(BuiltinType.PNG)
    val PDF: FileType = FileType.User(setOf("PDF"))

    val TAG_DENOISED = TypeTag("denoised")
    val TAG_SHARPENED = TypeTag("sharpened")
    val TAG_COLOR = TypeTag("color-corrected")
    val TAG_WATERMARK = TypeTag("watermarked")

    private var nextUserId = 100u

    private fun userId(): BlockTypeId.User = BlockTypeId.User(nextUserId++)

    val rawToJpeg = transform("RawToJpeg", RAW, JPEG)
    val tiffToJpeg = transform("TiffToJpeg", TIFF, JPEG)
    val tiffToJpegB = transform("TiffToJpegB", TIFF, JPEG)
    val rawConverterA =
        transform(
            name = "RawConverterA",
            input = RAW,
            output = TIFF,
        )
    val rawConverterB =
        transform(
            name = "RawConverterB",
            input = RAW,
            output = TIFF,
        )
    val denoise =
        taggedTransform(
            name = "Denoise",
            input = AnyFile,
            addedTag = TAG_DENOISED,
        )
    val sharpen =
        taggedTransform(
            name = "Sharpen",
            input = AnyFile,
            addedTag = TAG_SHARPENED,
        )
    val colorCorrect =
        taggedTransform(
            name = "ColorCorrect",
            input = AnyFile,
            addedTag = TAG_COLOR,
        )
    val formatConverter = FormatConverterBlock(userId())
    val watermark =
        taggedTransform(
            name = "Watermark",
            input = JPEG,
            output = JPEG,
            addedTag = TAG_WATERMARK,
            requiredTags = setOf(TAG_COLOR),
        )
    val contactSheet =
        StubBlock(
            id = userId(),
            name = "ContactSheet",
            inputPort = "images",
            outputPort = "sheet",
            constraint = InputConstraint(pattern = ListType(JPEG)),
            outputPattern = { PDF },
        )
    val tiffToRawRoundTrip =
        transform(
            name = "TiffToRaw",
            input = TIFF,
            output = RAW,
        )
    val wideJpegIn =
        StubBlock(
            id = userId(),
            name = "AcceptAnyFileAsJpegOut",
            constraint = InputConstraint(pattern = AnyFile),
            outputPattern = { JPEG },
        )

    val import =
        object : CatalogBlock {
            override val id = BuiltinIds.IMPORT

            override fun getSignature(
                blockId: UInt,
                params: ParamValueSet,
                inputs: BlockInputState,
            ) = ImportBlockType.getSignature(blockId, params, inputs)
        }
    val importGroup =
        object : CatalogBlock {
            override val isSource = true
            override val id: BlockTypeId = userId()

            override fun getSignature(
                blockId: UInt,
                params: ParamValueSet,
                inputs: BlockInputState,
            ): BlockSignature =
                BlockSignature(
                    name = "ImportGroup",
                    isRoot = true,
                    inputs = InputPortSet(),
                    outputs =
                        OutputPortSet(
                            OutputPortDefinition(
                                key = "group",
                                label = "Group",
                                type = OutputType(pattern = ListType(AnyType)),
                            ),
                        ),
                    params =
                        ParamSchema(
                            ParamDefinition(
                                key = "path",
                                label = "Path",
                                type = FilePathType.DEFAULT,
                                defaultValue = null,
                                bindable = true,
                            ),
                        ),
                )
        }
    val split: CatalogBlock =
        object : CatalogBlock, BlockType by SplitBlockType {
            override val id = BuiltinIds.SPLIT
        }
    val collect: CatalogBlock =
        object : CatalogBlock, BlockType by CollectBlockType {
            override val id = BuiltinIds.COLLECT
        }

    val blocks: List<CatalogBlock> =
        listOf(
            import,
            importGroup,
            split,
            collect,
            rawConverterA,
            rawConverterB,
            denoise,
            sharpen,
            colorCorrect,
            formatConverter,
            watermark,
            contactSheet,
        )

    fun solver(
        catalog: List<CatalogBlock> = blocks,
        maxChains: Int = 2_000,
        maxStates: Int = 10_000,
        maxLen: Int = 16,
    ): PipelineSolver =
        PipelineSolver(
            catalog = catalog,
            maxDepth = 3,
            maxStates = maxStates,
            maxLen = maxLen,
            maxChains = maxChains,
        )

    private fun transform(
        name: String,
        input: ArtifactPattern,
        output: ArtifactPattern,
        requiredTags: Set<TypeTag> = emptySet(),
    ): CatalogBlock =
        StubBlock(
            id = userId(),
            name = name,
            constraint = InputConstraint(pattern = input, requiredTags = requiredTags),
            outputPattern = { output },
        )

    private fun taggedTransform(
        name: String,
        input: ArtifactPattern,
        addedTag: TypeTag,
        output: ArtifactPattern? = null,
        requiredTags: Set<TypeTag> = emptySet(),
    ): CatalogBlock =
        StubBlock(
            id = userId(),
            name = name,
            constraint = InputConstraint(pattern = input, requiredTags = requiredTags),
            outputPattern = { incoming -> output ?: incoming },
            addedTags = setOf(addedTag),
        )
}

class StubBlock(
    override val id: BlockTypeId,
    private val name: String,
    private val inputPort: String = "input",
    private val outputPort: String = "output",
    private val constraint: InputConstraint,
    private val outputPattern: (ArtifactPattern) -> ArtifactPattern,
    private val addedTags: Set<TypeTag> = emptySet(),
    private val params: ParamSchema = ParamSchema(),
) : CatalogBlock {
    override fun getSignature(
        blockId: UInt,
        params: ParamValueSet,
        inputs: BlockInputState,
    ): BlockSignature {
        val incoming = inputs[inputPort]
        return BlockSignature(
            name = name,
            isRoot = false,
            inputs =
                InputPortSet(
                    InputPortDefinition(
                        key = inputPort,
                        label = inputPort.replaceFirstChar { it.uppercase() },
                        constraint = constraint,
                        required = true,
                    ),
                ),
            outputs =
                OutputPortSet(
                    OutputPortDefinition(
                        key = outputPort,
                        label = outputPort.replaceFirstChar { it.uppercase() },
                        type =
                            OutputType(
                                pattern = outputPattern(incoming?.pattern ?: AnyFile),
                                tags = (incoming?.tags ?: emptySet()) + addedTags,
                                scope = incoming?.scope ?: ValueScope.GLOBAL,
                            ),
                    ),
                ),
            params = this.params,
        )
    }
}

class FormatConverterBlock(
    override val id: BlockTypeId,
) : CatalogBlock {
    private val jpeg = EnumValue("JPEG")
    private val png = EnumValue("PNG")
    private val formatEnum = EnumType(EnumVariantInfo.from(jpeg), EnumVariantInfo.from(png))

    override fun getSignature(
        blockId: UInt,
        params: ParamValueSet,
        inputs: BlockInputState,
    ): BlockSignature {
        val format = params["format"] as? EnumValue ?: jpeg
        val outPattern =
            when (format.value) {
                "PNG" -> StubCatalog.PNG
                else -> StubCatalog.JPEG
            }
        val incoming = inputs["input"]
        return BlockSignature(
            name = "FormatConverter",
            isRoot = false,
            inputs =
                InputPortSet(
                    InputPortDefinition(
                        key = "input",
                        label = "Input",
                        constraint =
                            InputConstraint(
                                pattern = StubCatalog.TIFF,
                                requiredTags = setOf(StubCatalog.TAG_COLOR),
                            ),
                        required = true,
                    ),
                ),
            outputs =
                OutputPortSet(
                    OutputPortDefinition(
                        key = "output",
                        label = "Output",
                        type =
                            OutputType(
                                pattern = outPattern,
                                tags = incoming?.tags ?: emptySet(),
                                scope = incoming?.scope ?: ValueScope.GLOBAL,
                            ),
                    ),
                ),
            params =
                ParamSchema(
                    ParamDefinition(
                        key = "format",
                        label = "Format",
                        type = formatEnum,
                        defaultValue = jpeg,
                        bindable = true,
                    ),
                ),
        )
    }
}
