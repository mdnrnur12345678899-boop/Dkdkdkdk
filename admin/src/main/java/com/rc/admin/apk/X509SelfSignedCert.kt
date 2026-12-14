package com.rc.admin.apk

import android.content.Context
import java.io.ByteArrayOutputStream
import java.io.File
import java.math.BigInteger
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.PublicKey
import java.security.SecureRandom
import java.security.Signature
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.spec.PKCS8EncodedKeySpec
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class SigningIdentity(
    val privateKey: PrivateKey,
    val publicKey: PublicKey,
    val certificate: X509Certificate
)

object X509SelfSignedCert {

    private const val PRIV_FILE = "admin_apk_signer_v2.pk8"
    private const val CERT_FILE = "admin_apk_signer_v2.der"

    fun loadOrCreate(context: Context): SigningIdentity {
        val dir = context.noBackupFilesDir ?: context.filesDir
        val privFile = File(dir, PRIV_FILE)
        val certFile = File(dir, CERT_FILE)

        if (privFile.exists() && certFile.exists()) {
            try {
                val privSpec = PKCS8EncodedKeySpec(privFile.readBytes())
                val privateKey = KeyFactory.getInstance("RSA").generatePrivate(privSpec)
                val cert = CertificateFactory.getInstance("X.509")
                    .generateCertificate(certFile.inputStream()) as X509Certificate
                return SigningIdentity(privateKey, cert.publicKey, cert)
            } catch (_: Exception) {
                privFile.delete()
                certFile.delete()
            }
        }

        val generated = generateInMemory("CN=RC Admin Agent Builder, O=RC Tools")
        privFile.writeBytes(generated.privateKey.encoded)
        certFile.writeBytes(generated.certificate.encoded)
        return generated
    }

    fun generateInMemory(commonName: String = "CN=RC Admin"): SigningIdentity {
        val kpg = KeyPairGenerator.getInstance("RSA")
        kpg.initialize(2048, SecureRandom())
        val kp = kpg.generateKeyPair()

        val now = System.currentTimeMillis()
        val notBefore = Date(now - 24L * 60L * 60L * 1000L)
        val notAfter = Date(now + 25L * 365L * 24L * 60L * 60L * 1000L)
        val serial = BigInteger(63, SecureRandom()).abs().add(BigInteger.ONE)

        val cnValue = commonName.removePrefix("CN=").substringBefore(",").trim().ifEmpty { "RC Admin" }
        val subjectDn = derSequence(
            derSet(
                derSequence(
                    derOid(intArrayOf(2, 5, 4, 3)),
                    derUtf8String(cnValue)
                )
            )
        )

        val sha256WithRsaAlgId = derSequence(
            derOid(intArrayOf(1, 2, 840, 113549, 1, 1, 11)),
            derNull()
        )

        val validity = derSequence(
            derUtcTime(notBefore),
            derUtcTime(notAfter)
        )

        val versionExplicit0 = derTagged(0xA0, derInteger(BigInteger.valueOf(2)))

        val tbsCert = derSequence(
            versionExplicit0,
            derInteger(serial),
            sha256WithRsaAlgId,
            subjectDn,
            validity,
            subjectDn,
            kp.public.encoded
        )

        val sig = Signature.getInstance("SHA256withRSA").apply {
            initSign(kp.private)
            update(tbsCert)
        }.sign()

        val fullCertDer = derSequence(
            tbsCert,
            sha256WithRsaAlgId,
            derBitString(sig)
        )

        val cert = CertificateFactory.getInstance("X.509")
            .generateCertificate(fullCertDer.inputStream()) as X509Certificate

        return SigningIdentity(kp.private, kp.public, cert)
    }

    private fun derLength(len: Int): ByteArray {
        if (len < 0x80) return byteArrayOf(len.toByte())
        val bytes = ByteArrayOutputStream()
        var v = len
        val stack = ArrayDeque<Byte>()
        while (v > 0) {
            stack.addFirst((v and 0xFF).toByte())
            v = v ushr 8
        }
        bytes.write(0x80 or stack.size)
        stack.forEach { bytes.write(it.toInt()) }
        return bytes.toByteArray()
    }

    private fun derTlv(tag: Int, content: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(tag)
        out.write(derLength(content.size))
        out.write(content)
        return out.toByteArray()
    }

    private fun derSequence(vararg items: ByteArray): ByteArray {
        val body = ByteArrayOutputStream()
        items.forEach { body.write(it) }
        return derTlv(0x30, body.toByteArray())
    }

    private fun derSet(vararg items: ByteArray): ByteArray {
        val body = ByteArrayOutputStream()
        items.forEach { body.write(it) }
        return derTlv(0x31, body.toByteArray())
    }

    private fun derTagged(tag: Int, inner: ByteArray): ByteArray = derTlv(tag, inner)

    private fun derNull(): ByteArray = byteArrayOf(0x05, 0x00)

    private fun derInteger(value: BigInteger): ByteArray = derTlv(0x02, value.toByteArray())

    private fun derUtf8String(text: String): ByteArray = derTlv(0x0C, text.toByteArray(Charsets.UTF_8))

    private fun derBitString(bytes: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(0x00)
        out.write(bytes)
        return derTlv(0x03, out.toByteArray())
    }

    private fun derUtcTime(date: Date): ByteArray {
        val fmt = SimpleDateFormat("yyMMddHHmmss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return derTlv(0x17, fmt.format(date).toByteArray(Charsets.US_ASCII))
    }

    private fun derOid(arcs: IntArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(arcs[0] * 40 + arcs[1])
        for (i in 2 until arcs.size) {
            var v = arcs[i]
            val stack = ArrayDeque<Int>()
            stack.addFirst(v and 0x7F)
            v = v ushr 7
            while (v > 0) {
                stack.addFirst((v and 0x7F) or 0x80)
                v = v ushr 7
            }
            stack.forEach { out.write(it) }
        }
        return derTlv(0x06, out.toByteArray())
    }
}
