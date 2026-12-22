package ru.nsu.photoflow.executor.cache

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import ru.nsu.photoflow.core.artifact_types.FileType
import ru.nsu.photoflow.core.artifact_types.FileType.Companion.toExtension
import ru.nsu.photoflow.core.block_types.BuiltinBlockTypeId
import ru.nsu.photoflow.core.block_types.groovy.BlockScriptHost
import ru.nsu.photoflow.core.parameters.*
import ru.nsu.photoflow.executor.model.Artifact
import java.io.OutputStream
import java.nio.file.Path
import java.security.DigestInputStream
import java.security.MessageDigest
import kotlin.io.encoding.Base64
import kotlin.io.path.extension
import kotlin.io.path.inputStream

@Serializable
data class CacheKey(
    @Serializable(with = Base64ByteArraySerializer::class)
    val sha256: ByteArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false

        other as CacheKey

        if (!sha256.contentEquals(other.sha256)) return false

        return true
    }

    override fun hashCode(): Int {
        return sha256.contentHashCode()
    }

    fun toHex(): String = sha256.toHexString()

    companion object {
        private const val FILE_MAGIC: Int = 0xDEAD
        private const val SEQ_MAGIC: Int = 0xBEEF
        private const val OUT_MAGIC: Int = 0xDEEF

        private fun makeDigest() = MessageDigest.getInstance("SHA-256")

        fun fromFile(path: Path): CacheKey {
            val extension = path.extension
            val normalizedExtension = FileType.fromExtension(extension).toExtension()
            val digest = makeDigest()
            digest.updateInt(FILE_MAGIC)
            digest.updateString(normalizedExtension)
            DigestInputStream(path.inputStream(), digest).use { dis ->
                dis.transferTo(OutputStream.nullOutputStream())
            }
            return CacheKey(digest.digest())
        }

        fun fromSequence(artifacts: List<Artifact>): CacheKey {
            val digest = makeDigest()
            digest.updateInt(SEQ_MAGIC)
            for (artifact in artifacts) {
                digest.update(artifact.cacheKey.sha256)
            }
            return CacheKey(digest.digest())
        }

        fun forOutput(
            outputKey: String,
            blockHash: ByteArray,
            blockId: UInt,
            params: ParamValueSet,
            inputs: Map<String, CacheKey>
        ): CacheKey {
            val digest = makeDigest()

            digest.updateInt(OUT_MAGIC)
            digest.updateInt(blockHash.size)
            digest.update(blockHash)
            digest.updateInt(blockId.toInt())
            digest.updateString(outputKey)

            digest.updateInt(params.size)
            for ((key, value) in params.entries.sortedBy { it.key }) {
                digest.updateString(key)
                digest.updateParam(value)
            }

            digest.updateInt(inputs.size)
            for ((portKey, inputKey) in inputs.entries.sortedBy { it.key }) {
                digest.updateString(portKey)
                digest.update(inputKey.sha256)
            }

            return CacheKey(digest.digest())
        }

        fun BuiltinBlockTypeId.sha256(version: Int = 1): ByteArray =
            makeDigest().digest("builtin:$name:v$version".toByteArray(Charsets.UTF_8))

        fun BlockScriptHost.CompiledScript.sha256(): ByteArray =
            makeDigest().digest("user:$sourceCode".toByteArray(Charsets.UTF_8))

        private fun MessageDigest.updateInt(value: Int) {
            update(
                byteArrayOf(
                    value.toByte(),
                    (value ushr 8).toByte(),
                    (value ushr 16).toByte(),
                    (value ushr 24).toByte(),
                )
            )
        }

        private fun MessageDigest.updateDouble(value: Double) {
            val rawBits = value.toRawBits()
            updateInt(rawBits.toInt())
            updateInt((rawBits ushr 32).toInt())
        }

        private fun MessageDigest.updateString(value: String) {
            val bytes = value.toByteArray(Charsets.UTF_8)
            updateInt(bytes.size)
            update(bytes)
        }

        private fun MessageDigest.updateParam(param: ParamValue) {
            when (param) {
                is ListValue -> {
                    updateInt(1)
                    updateInt(param.value.size)
                    for (element in param.value) {
                        updateParam(element)
                    }
                }

                is BoolValue -> {
                    updateInt(2)
                    updateInt(if (param.value) 1 else 0)
                }

                is EnumValue -> {
                    updateInt(3)
                    updateString(param.value)
                }

                is FilePathValue -> {
                    updateInt(4)
                    updateString(param.value)
                }

                is NumberValue -> {
                    updateInt(5)
                    updateDouble(param.value)
                }

                is StringValue -> {
                    updateInt(6)
                    updateString(param.value)
                }

                else -> updateInt(7)
            }
        }
    }

    object Base64ByteArraySerializer : KSerializer<ByteArray> {
        override val descriptor = PrimitiveSerialDescriptor("Base64Bytes", PrimitiveKind.STRING)
        override fun serialize(encoder: Encoder, value: ByteArray) = encoder.encodeString(Base64.encode(value))
        override fun deserialize(decoder: Decoder): ByteArray = Base64.decode(decoder.decodeString())
    }
}
