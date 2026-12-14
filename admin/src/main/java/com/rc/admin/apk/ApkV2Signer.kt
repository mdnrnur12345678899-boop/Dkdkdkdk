package com.rc.admin.apk

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.security.Signature
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream

object ApkV2Signer {

    private const val APK_SIG_BLOCK_V2_ID = 0x7109871a
    private const val SIG_ALG_RSA_PKCS1_V1_5_SHA256 = 0x0103
    private const val CHUNK_SIZE_BYTES = 1024 * 1024
    private val APK_SIG_MAGIC = "APK Sig Block 42".toByteArray(Charsets.US_ASCII)

    private data class WrittenCdRecord(
        val nameBytes: ByteArray,
        val method: Int,
        val crc32: Long,
        val compressedSize: Long,
        val uncompressedSize: Long,
        val localHeaderOffset: Long
    )

    fun repackageAndSign(
        baseApkStream: InputStream,
        extraEntries: Map<String, ByteArray>,
        identity: SigningIdentity,
        output: OutputStream
    ) {
        val section1Out = ByteArrayOutputStream()
        val cdRecords = mutableListOf<WrittenCdRecord>()
        var currentOffset = 0L

        fun writeEntry(name: String, rawBytes: ByteArray, forceStored: Boolean) {
            val nameBytes = name.toByteArray(Charsets.UTF_8)
            val crc = CRC32().apply { update(rawBytes) }.value
            val useStored = forceStored || name == "resources.arsc" || name.endsWith(".so", ignoreCase = true)
            val method = if (useStored) ZipEntry.STORED else ZipEntry.DEFLATED

            val payloadBytes = if (useStored) {
                rawBytes
            } else {
                deflateRaw(rawBytes)
            }

            val alignment = when {
                !useStored -> 1
                name.endsWith(".so", ignoreCase = true) -> 4096
                else -> 4
            }

            val headerBaseSize = 30 + nameBytes.size
            val extraLen = if (alignment > 1) {
                val rem = ((currentOffset + headerBaseSize) % alignment).toInt()
                if (rem == 0) 0 else (alignment - rem)
            } else {
                0
            }

            val localHeader = ByteBuffer.allocate(30 + nameBytes.size + extraLen)
                .order(ByteOrder.LITTLE_ENDIAN)
                .apply {
                    putInt(0x04034b50)
                    putShort(20)
                    putShort(0x0800) // UTF-8
                    putShort(method.toShort())
                    putShort(0) // modTime
                    putShort(0x5421.toShort()) // modDate
                    putInt(crc.toInt())
                    putInt(payloadBytes.size)
                    putInt(rawBytes.size)
                    putShort(nameBytes.size.toShort())
                    putShort(extraLen.toShort())
                    put(nameBytes)
                    repeat(extraLen) { put(0) }
                }
                .array()

            val localOffset = currentOffset
            section1Out.write(localHeader)
            section1Out.write(payloadBytes)
            currentOffset += localHeader.size + payloadBytes.size

            cdRecords += WrittenCdRecord(
                nameBytes = nameBytes,
                method = method,
                crc32 = crc,
                compressedSize = payloadBytes.size.toLong(),
                uncompressedSize = rawBytes.size.toLong(),
                localHeaderOffset = localOffset
            )
        }

        ZipInputStream(baseApkStream).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val name = entry.name
                val isSignatureArtifact = name.startsWith("META-INF/", ignoreCase = true) &&
                    (name.endsWith(".MF", ignoreCase = true) ||
                        name.endsWith(".SF", ignoreCase = true) ||
                        name.endsWith(".RSA", ignoreCase = true) ||
                        name.endsWith(".DSA", ignoreCase = true) ||
                        name.endsWith(".EC", ignoreCase = true))
                val isReplaced = extraEntries.containsKey(name)

                if (!entry.isDirectory && !isSignatureArtifact && !isReplaced) {
                    val data = zis.readBytes()
                    val wasStored = entry.method == ZipEntry.STORED
                    writeEntry(name, data, forceStored = wasStored)
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        for ((name, bytes) in extraEntries) {
            writeEntry(name, bytes, forceStored = false)
        }

        val section1Bytes = section1Out.toByteArray()
        val section3CdBytes = buildCentralDirectory(cdRecords)
        val originalCdOffset = section1Bytes.size.toLong()

        val eocdForDigest = buildEocd(
            entryCount = cdRecords.size,
            cdSize = section3CdBytes.size.toLong(),
            cdOffset = originalCdOffset
        )

        val contentDigest = computeChunkedSha256(section1Bytes, section3CdBytes, eocdForDigest)
        val v2Value = buildV2SignerBlockValue(contentDigest, identity)
        val signingBlock = wrapApkSigningBlock(APK_SIG_BLOCK_V2_ID, v2Value)

        val newCdOffset = originalCdOffset + signingBlock.size
        val eocdForOutput = buildEocd(
            entryCount = cdRecords.size,
            cdSize = section3CdBytes.size.toLong(),
            cdOffset = newCdOffset
        )

        output.write(section1Bytes)
        output.write(signingBlock)
        output.write(section3CdBytes)
        output.write(eocdForOutput)
        output.flush()
    }

    private fun deflateRaw(input: ByteArray): ByteArray {
        val deflater = Deflater(Deflater.DEFAULT_COMPRESSION, true)
        deflater.setInput(input)
        deflater.finish()
        val out = ByteArrayOutputStream(input.size)
        val buf = ByteArray(8192)
        while (!deflater.finished()) {
            val count = deflater.deflate(buf)
            if (count == 0 && deflater.needsInput()) break
            out.write(buf, 0, count)
        }
        deflater.end()
        return out.toByteArray()
    }

    private fun buildCentralDirectory(records: List<WrittenCdRecord>): ByteArray {
        val out = ByteArrayOutputStream()
        for (rec in records) {
            val header = ByteBuffer.allocate(46 + rec.nameBytes.size)
                .order(ByteOrder.LITTLE_ENDIAN)
                .apply {
                    putInt(0x02014b50)
                    putShort(20)
                    putShort(20)
                    putShort(0x0800)
                    putShort(rec.method.toShort())
                    putShort(0)
                    putShort(0x5421.toShort())
                    putInt(rec.crc32.toInt())
                    putInt(rec.compressedSize.toInt())
                    putInt(rec.uncompressedSize.toInt())
                    putShort(rec.nameBytes.size.toShort())
                    putShort(0)
                    putShort(0)
                    putShort(0)
                    putShort(0)
                    putInt(0)
                    putInt(rec.localHeaderOffset.toInt())
                    put(rec.nameBytes)
                }
                .array()
            out.write(header)
        }
        return out.toByteArray()
    }

    private fun buildEocd(entryCount: Int, cdSize: Long, cdOffset: Long): ByteArray {
        return ByteBuffer.allocate(22)
            .order(ByteOrder.LITTLE_ENDIAN)
            .apply {
                putInt(0x06054b50)
                putShort(0)
                putShort(0)
                putShort(entryCount.toShort())
                putShort(entryCount.toShort())
                putInt(cdSize.toInt())
                putInt(cdOffset.toInt())
                putShort(0)
            }
            .array()
    }

    private fun computeChunkedSha256(vararg sections: ByteArray): ByteArray {
        val chunkDigests = mutableListOf<ByteArray>()
        val md = MessageDigest.getInstance("SHA-256")
        val lenBuf = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN)

        for (section in sections) {
            var offset = 0
            while (offset < section.size) {
                val len = minOf(CHUNK_SIZE_BYTES, section.size - offset)
                md.reset()
                md.update(0xA5.toByte())
                lenBuf.clear()
                lenBuf.putInt(len)
                md.update(lenBuf.array())
                md.update(section, offset, len)
                chunkDigests += md.digest()
                offset += len
            }
        }

        md.reset()
        md.update(0x5A.toByte())
        lenBuf.clear()
        lenBuf.putInt(chunkDigests.size)
        md.update(lenBuf.array())
        for (digest in chunkDigests) {
            md.update(digest)
        }
        return md.digest()
    }

    private fun lengthPrefixed(data: ByteArray): ByteArray {
        return ByteBuffer.allocate(4 + data.size)
            .order(ByteOrder.LITTLE_ENDIAN)
            .putInt(data.size)
            .put(data)
            .array()
    }

    private fun buildV2SignerBlockValue(
        contentDigest: ByteArray,
        identity: SigningIdentity
    ): ByteArray {
        val digestRecord = ByteBuffer.allocate(4 + 4 + contentDigest.size)
            .order(ByteOrder.LITTLE_ENDIAN)
            .putInt(SIG_ALG_RSA_PKCS1_V1_5_SHA256)
            .putInt(contentDigest.size)
            .put(contentDigest)
            .array()
        val digestsSequence = lengthPrefixed(digestRecord)

        val certBytes = identity.certificate.encoded
        val certsSequence = lengthPrefixed(certBytes)
        val additionalAttrs = ByteArray(0)

        val signedData = ByteArrayOutputStream().apply {
            write(lengthPrefixed(digestsSequence))
            write(lengthPrefixed(certsSequence))
            write(lengthPrefixed(additionalAttrs))
        }.toByteArray()

        val sigBytes = Signature.getInstance("SHA256withRSA").apply {
            initSign(identity.privateKey)
            update(signedData)
        }.sign()

        val sigRecord = ByteBuffer.allocate(4 + 4 + sigBytes.size)
            .order(ByteOrder.LITTLE_ENDIAN)
            .putInt(SIG_ALG_RSA_PKCS1_V1_5_SHA256)
            .putInt(sigBytes.size)
            .put(sigBytes)
            .array()
        val signaturesSequence = lengthPrefixed(sigRecord)

        val publicKeyBytes = identity.publicKey.encoded

        val signer = ByteArrayOutputStream().apply {
            write(lengthPrefixed(signedData))
            write(lengthPrefixed(signaturesSequence))
            write(lengthPrefixed(publicKeyBytes))
        }.toByteArray()

        return lengthPrefixed(lengthPrefixed(signer))
    }

    private fun wrapApkSigningBlock(blockId: Int, blockValue: ByteArray): ByteArray {
        val pairLen = 4L + blockValue.size.toLong()
        val sizeOfBlock = 8L + pairLen + 8L + APK_SIG_MAGIC.size.toLong()
        val totalSize = (8L + sizeOfBlock).toInt()

        return ByteBuffer.allocate(totalSize)
            .order(ByteOrder.LITTLE_ENDIAN)
            .apply {
                putLong(sizeOfBlock)
                putLong(pairLen)
                putInt(blockId)
                put(blockValue)
                putLong(sizeOfBlock)
                put(APK_SIG_MAGIC)
            }
            .array()
    }
}
