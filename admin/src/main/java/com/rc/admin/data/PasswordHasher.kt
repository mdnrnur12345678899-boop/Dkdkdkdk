package com.rc.admin.data

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

data class HashedPassword(
    val saltBase64: String,
    val hashBase64: String
)

object PasswordHasher {

    private const val ITERATIONS = 60_000
    private const val SALT_BYTES = 16
    private const val KEY_BYTES = 32

    fun hashNewPassword(password: String): HashedPassword {
        val salt = ByteArray(SALT_BYTES)
        SecureRandom().nextBytes(salt)
        val hash = pbkdf2HmacSha256(password.toCharArray(), salt, ITERATIONS, KEY_BYTES)
        return HashedPassword(
            saltBase64 = encodeBase64(salt),
            hashBase64 = encodeBase64(hash)
        )
    }

    fun verifyPassword(password: String, saltBase64: String, expectedHashBase64: String): Boolean {
        return try {
            val salt = decodeBase64(saltBase64)
            val expectedHash = decodeBase64(expectedHashBase64)
            if (salt.isEmpty() || expectedHash.isEmpty()) return false
            val actualHash = pbkdf2HmacSha256(password.toCharArray(), salt, ITERATIONS, expectedHash.size)
            MessageDigest.isEqual(expectedHash, actualHash)
        } catch (_: Exception) {
            false
        }
    }

    private fun pbkdf2HmacSha256(
        password: CharArray,
        salt: ByteArray,
        iterations: Int,
        outputBytes: Int
    ): ByteArray {
        val passBytes = String(password).toByteArray(Charsets.UTF_8)
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(passBytes, "HmacSHA256"))

        val blockCount = (outputBytes + 31) / 32
        val result = ByteArray(blockCount * 32)
        val intBlock = ByteArray(4)

        for (blockIdx in 1..blockCount) {
            intBlock[0] = (blockIdx ushr 24).toByte()
            intBlock[1] = (blockIdx ushr 16).toByte()
            intBlock[2] = (blockIdx ushr 8).toByte()
            intBlock[3] = blockIdx.toByte()

            mac.update(salt)
            mac.update(intBlock)
            var u = mac.doFinal()
            val t = u.copyOf()

            for (i in 2..iterations) {
                u = mac.doFinal(u)
                for (j in t.indices) {
                    t[j] = (t[j].toInt() xor u[j].toInt()).toByte()
                }
            }
            System.arraycopy(t, 0, result, (blockIdx - 1) * 32, 32)
        }

        return result.copyOf(outputBytes)
    }

    private fun encodeBase64(bytes: ByteArray): String {
        val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
        val sb = StringBuilder(((bytes.size + 2) / 3) * 4)
        var i = 0
        while (i < bytes.size) {
            val b0 = bytes[i].toInt() and 0xFF
            val hasB1 = i + 1 < bytes.size
            val hasB2 = i + 2 < bytes.size
            val b1 = if (hasB1) bytes[i + 1].toInt() and 0xFF else 0
            val b2 = if (hasB2) bytes[i + 2].toInt() and 0xFF else 0
            val triple = (b0 shl 16) or (b1 shl 8) or b2

            sb.append(alphabet[(triple ushr 18) and 0x3F])
            sb.append(alphabet[(triple ushr 12) and 0x3F])
            sb.append(if (hasB1) alphabet[(triple ushr 6) and 0x3F] else '=')
            sb.append(if (hasB2) alphabet[triple and 0x3F] else '=')
            i += 3
        }
        return sb.toString()
    }

    private fun decodeBase64(input: String): ByteArray {
        val clean = input.trim().replace("\n", "").replace("\r", "")
        if (clean.length % 4 != 0) return ByteArray(0)
        val table = IntArray(128) { -1 }
        val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
        for (idx in alphabet.indices) {
            table[alphabet[idx].code] = idx
        }
        val out = java.io.ByteArrayOutputStream((clean.length * 3) / 4)
        var i = 0
        while (i < clean.length) {
            val c0 = clean[i].code
            val c1 = clean[i + 1].code
            val c2 = clean[i + 2]
            val c3 = clean[i + 3]
            if (c0 >= 128 || c1 >= 128 || table[c0] < 0 || table[c1] < 0) return ByteArray(0)
            val v0 = table[c0]
            val v1 = table[c1]
            val v2 = if (c2 == '=') 0 else if (c2.code < 128 && table[c2.code] >= 0) table[c2.code] else return ByteArray(0)
            val v3 = if (c3 == '=') 0 else if (c3.code < 128 && table[c3.code] >= 0) table[c3.code] else return ByteArray(0)

            val triple = (v0 shl 18) or (v1 shl 12) or (v2 shl 6) or v3
            out.write((triple ushr 16) and 0xFF)
            if (c2 != '=') out.write((triple ushr 8) and 0xFF)
            if (c3 != '=') out.write(triple and 0xFF)
            i += 4
        }
        return out.toByteArray()
    }
}
