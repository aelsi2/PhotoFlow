package ru.nsu.photoflow.core.artifact_types

import kotlinx.serialization.Serializable

/**
 * Built-in file types.
 */
@Serializable
enum class BuiltinType(val suffixes: Set<String>) {
    JPEG("jpeg", "jpg"),
    PNG("png"),
    WEBP("webp"),
    GIF("gif"),
    MP4("mp4"),
    RAW("raw"),
    BMP("bmp"),
    TIFF("tiff", "tif"),
    SVG("svg"),
    PSD("psd"),
    KRA("kra"),
    XCF("xcf");

    constructor(vararg suffixes: String) : this(suffixes.toSet())
}