package ru.nsu.photoflow.core.serialization

import kotlinx.serialization.json.Json

/**
 * Standard serializers for model objects.
 */
object ModelSerializer {
    /**
     * Serializer used for saving/loading pipelines to and from disk.
     */
    val FILE = Json {
        encodeDefaults = true
        explicitNulls = true
        ignoreUnknownKeys = false
        isLenient = false
        prettyPrint = true
        prettyPrintIndent = " ".repeat(4)
        coerceInputValues = false
        classDiscriminator = "type"
        useAlternativeNames = true
        namingStrategy = null
        decodeEnumsCaseInsensitive = false
    }

    /**
     * Serializer used for sending pipelines and other objects over the network.
     */
    val NETWORK = Json(FILE) {
        prettyPrint = false
    }
}