package ru.nsu.photoflow.core.artifact_types

import kotlinx.serialization.Serializable

/**
 * Built-in file types.
 */
@Serializable
enum class BuiltinType(val suffixes: Set<String>) {
    JPEG("JPEG", "JPG"),
    PNG("PNG"),
    WEBP("WEBP"),
    GIF("GIF"),
    MP4("MP4"),
    RAW("RAW"),
    BMP("BMP"),
    TIFF("TIFF", "TIF"),
    SVG("SVG"),
    PSD("PSD"),
    KRA("KRA"),
    XCF("XCF");

    constructor(vararg suffixes: String) : this(suffixes.toSet())
}