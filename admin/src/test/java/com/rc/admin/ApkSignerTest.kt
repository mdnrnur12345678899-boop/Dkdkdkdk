package com.rc.admin

import com.rc.admin.apk.AgentApkBuilder
import com.rc.admin.apk.ApkV2Signer
import com.rc.admin.apk.X509SelfSignedCert
import com.rc.admin.data.AdminAgentDoc
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Base64
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class ApkSignerTest {

    @Test
    fun payloadEncodeAndDecodeMatchesAgentContract() {
        val agentId = "ag_1234567890"
        val encoded = AgentApkBuilder.encodePayload(
            stex = "stex_secret_1",
            mk = "mk_secret_2",
            sl = "sl_secret_3",
            arzen = "arzen_secret_4",
            agentId = agentId,
            channelMode = AdminAgentDoc.CHANNEL_MODE_CUSTOM,
            channelUrl = "https://t.me/agent_custom_ch"
        )

        val cipherBytes = Base64.getDecoder().decode(encoded)
        val keyBytes = "rc_agent_lock_$agentId".toByteArray(Charsets.UTF_8)
        val out = ByteArray(cipherBytes.size)
        for (i in cipherBytes.indices) {
            val k = keyBytes[i % keyBytes.size].toInt() and 0xFF
            val mix = (i * 41 + 0x5D) and 0xFF
            out[i] = ((cipherBytes[i].toInt() and 0xFF) xor k xor mix).toByte()
        }
        val decoded = String(out, Charsets.UTF_8)
        assertTrue(decoded.contains("stex_secret_1"))
        assertTrue(decoded.contains("mk_secret_2"))
        assertTrue(decoded.contains("sl_secret_3"))
        assertTrue(decoded.contains("arzen_secret_4"))
        assertTrue(decoded.contains("CUSTOM"))
        assertTrue(decoded.contains("https://t.me/agent_custom_ch"))
    }

    @Test
    fun v2SignedApkPassesAndroidSdkApksignerVerify() {
        val apksigner = File("/opt/android/sdk/build-tools/36.0.0/apksigner")
        if (!apksigner.exists()) return

        val tempBaseApk = File.createTempFile("unit_base_", ".apk")
        val tempApk = File.createTempFile("agent_signed_test_", ".apk")
        try {
            ZipOutputStream(tempBaseApk.outputStream()).use { zos ->
                zos.putNextEntry(ZipEntry("AndroidManifest.xml"))
                zos.write("manifest-placeholder".toByteArray())
                zos.closeEntry()

                zos.putNextEntry(ZipEntry("classes.dex"))
                zos.write("dex-placeholder-v1".toByteArray())
                zos.closeEntry()

                val arscData = "resources-placeholder".toByteArray()
                val arscEntry = ZipEntry("resources.arsc").apply {
                    method = ZipEntry.STORED
                    size = arscData.size.toLong()
                    compressedSize = arscData.size.toLong()
                    crc = java.util.zip.CRC32().apply { update(arscData) }.value
                }
                zos.putNextEntry(arscEntry)
                zos.write(arscData)
                zos.closeEntry()
            }

            val doc = AdminAgentDoc(
                id = "ag_unit_test_1",
                adminUid = "admin_1",
                agentName = "Rahim Agent",
                stexApiKey = "k1",
                mkApiKey = "k2",
                slApiKey = "k3",
                arzenApiKey = "k4",
                channelMode = AdminAgentDoc.CHANNEL_MODE_NONE
            )
            val identity = X509SelfSignedCert.generateInMemory("CN=UnitTestSigner")
            val lockBytes = AgentApkBuilder.buildAgentLockJsonBytes(
                agent = doc,
                baseApkFile = tempBaseApk,
                certDerBytes = identity.certificate.encoded
            )

            tempBaseApk.inputStream().use { baseIn ->
                tempApk.outputStream().use { out ->
                    ApkV2Signer.repackageAndSign(
                        baseApkStream = baseIn,
                        extraEntries = mapOf(AgentApkBuilder.AGENT_LOCK_ENTRY to lockBytes),
                        identity = identity,
                        output = out
                    )
                }
            }

            val proc = ProcessBuilder(
                apksigner.absolutePath,
                "verify",
                "--min-sdk-version", "24",
                "--verbose",
                tempApk.absolutePath
            ).redirectErrorStream(true).start()

            val output = proc.inputStream.bufferedReader().readText()
            val code = proc.waitFor()
            assertEquals("apksigner verify failed:\n$output", 0, code)
            assertTrue(output.contains("Verified using v2 scheme (APK Signature Scheme v2): true"))

            ZipInputStream(tempApk.inputStream()).use { zis ->
                var foundLock = false
                var e = zis.nextEntry
                while (e != null) {
                    if (e.name == AgentApkBuilder.AGENT_LOCK_ENTRY) {
                        val content = String(zis.readBytes(), Charsets.UTF_8)
                        assertTrue(content.contains("Rahim Agent"))
                        assertTrue(content.contains("\"seal\":\""))
                        foundLock = true
                    }
                    zis.closeEntry()
                    e = zis.nextEntry
                }
                assertTrue(foundLock)
            }
        } finally {
            tempBaseApk.delete()
            tempApk.delete()
        }
    }

    @Test
    fun realAgentBaseApkRepackagePassesApksignerVerify() {
        val apksigner = File("/opt/android/sdk/build-tools/36.0.0/apksigner")
        val baseApk = File("src/main/assets/agent_base.apk")
        if (!apksigner.exists() || !baseApk.exists()) return

        val doc = AdminAgentDoc(
            id = "ag_real_base_test",
            adminUid = "admin_real",
            agentName = "Real Agent Test",
            stexApiKey = "stex-key-123",
            mkApiKey = "mk-key-456",
            slApiKey = "",
            arzenApiKey = "arzen-key-789",
            channelMode = AdminAgentDoc.CHANNEL_MODE_CUSTOM,
            channelUrl = "https://t.me/real_agent_chan"
        )
        val identity = X509SelfSignedCert.generateInMemory("CN=RealBaseSigner")
        val lockBytes = AgentApkBuilder.buildAgentLockJsonBytes(
            agent = doc,
            baseApkFile = baseApk,
            certDerBytes = identity.certificate.encoded
        )
        assertTrue(String(lockBytes, Charsets.UTF_8).contains("\"seal\":\""))

        val tempApk = File.createTempFile("real_agent_signed_", ".apk")
        try {
            baseApk.inputStream().buffered().use { baseIn ->
                tempApk.outputStream().buffered().use { out ->
                    ApkV2Signer.repackageAndSign(
                        baseApkStream = baseIn,
                        extraEntries = mapOf(AgentApkBuilder.AGENT_LOCK_ENTRY to lockBytes),
                        identity = identity,
                        output = out
                    )
                }
            }

            val proc = ProcessBuilder(
                apksigner.absolutePath,
                "verify",
                "--min-sdk-version", "24",
                "--verbose",
                tempApk.absolutePath
            ).redirectErrorStream(true).start()

            val output = proc.inputStream.bufferedReader().readText()
            val code = proc.waitFor()
            assertEquals("Real agent APK apksigner verify failed:\n$output", 0, code)
            assertTrue(output.contains("Verified using v2 scheme (APK Signature Scheme v2): true"))
        } finally {
            tempApk.delete()
        }
    }

    @Test
    fun hmacSealDetectsDexModificationAndBaseApkHidesSensitiveStrings() {
        val apkA = File.createTempFile("seal_a_", ".apk")
        val apkB = File.createTempFile("seal_b_", ".apk")
        try {
            fun writeSyntheticApk(dst: File, dexBytes: ByteArray) {
                ZipOutputStream(dst.outputStream()).use { zos ->
                    zos.putNextEntry(ZipEntry("AndroidManifest.xml"))
                    zos.write("manifest".toByteArray())
                    zos.closeEntry()
                    zos.putNextEntry(ZipEntry("resources.arsc"))
                    zos.write("arsc".toByteArray())
                    zos.closeEntry()
                    zos.putNextEntry(ZipEntry("classes.dex"))
                    zos.write(dexBytes)
                    zos.closeEntry()
                }
            }
            writeSyntheticApk(apkA, "dex-content-original".toByteArray())
            writeSyntheticApk(apkB, "dex-content-tampered".toByteArray())

            val doc = AdminAgentDoc(id = "ag_1", adminUid = "adm_1", agentName = "Agent")
            val identity = X509SelfSignedCert.generateInMemory("CN=SealCheck")
            val lockA = String(AgentApkBuilder.buildAgentLockJsonBytes(doc, apkA, identity.certificate.encoded), Charsets.UTF_8)
            val lockB = String(AgentApkBuilder.buildAgentLockJsonBytes(doc, apkB, identity.certificate.encoded), Charsets.UTF_8)
            assertTrue(lockA != lockB)
        } finally {
            apkA.delete()
            apkB.delete()
        }

        val realBaseApk = File("src/main/assets/agent_base.apk")
        if (realBaseApk.exists()) {
            java.util.zip.ZipFile(realBaseApk).use { zip ->
                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    if (entry.name.startsWith("classes") && entry.name.endsWith(".dex")) {
                        val dexLatin = String(zip.getInputStream(entry).use { it.readBytes() }, Charsets.ISO_8859_1)
                        org.junit.Assert.assertFalse(dexLatin.contains("agent_locks"))
                        org.junit.Assert.assertFalse(dexLatin.contains("broadcast_notices"))
                        org.junit.Assert.assertFalse(dexLatin.contains("RcSeal#9fA2!vQ8_AgentGuard_2026"))
                    }
                }
            }
        }
    }

    @Test
    fun passwordHasherVerifiesValidAndRejectsInvalidPasswords() {
        val hashed = com.rc.admin.data.PasswordHasher.hashNewPassword("TestPass@123")
        assertTrue(hashed.saltBase64.length >= 16)
        assertTrue(hashed.hashBase64.length >= 32)
        assertTrue(
            com.rc.admin.data.PasswordHasher.verifyPassword(
                "TestPass@123",
                hashed.saltBase64,
                hashed.hashBase64
            )
        )
        org.junit.Assert.assertFalse(
            com.rc.admin.data.PasswordHasher.verifyPassword(
                "WrongPass@123",
                hashed.saltBase64,
                hashed.hashBase64
            )
        )
    }

    @Test
    fun payloadEncodesPanelActiveFlagsAndUniversalUpdateBuildsEmptyPayload() {
        val agentId = "ag_panel_flags_1"
        val encoded = AgentApkBuilder.encodePayload(
            stex = "s1",
            mk = "m2",
            sl = "l3",
            arzen = "a4",
            agentId = agentId,
            channelMode = AdminAgentDoc.CHANNEL_MODE_GLOBAL,
            channelUrl = "",
            withdrawEnabled = true,
            stexOn = true,
            mkOn = false,
            slOn = true,
            arzenOn = false
        )
        val cipherBytes = Base64.getDecoder().decode(encoded)
        val keyBytes = "rc_agent_lock_$agentId".toByteArray(Charsets.UTF_8)
        val out = ByteArray(cipherBytes.size)
        for (i in cipherBytes.indices) {
            val k = keyBytes[i % keyBytes.size].toInt() and 0xFF
            val mix = (i * 41 + 0x5D) and 0xFF
            out[i] = ((cipherBytes[i].toInt() and 0xFF) xor k xor mix).toByte()
        }
        val decoded = String(out, Charsets.UTF_8)
        assertTrue(decoded.contains("\"stexOn\":true"))
        assertTrue(decoded.contains("\"mkOn\":false"))
        assertTrue(decoded.contains("\"slOn\":true"))
        assertTrue(decoded.contains("\"arzenOn\":false"))

        val tempBaseApk = File.createTempFile("univ_base_", ".apk")
        try {
            ZipOutputStream(tempBaseApk.outputStream()).use { zos ->
                zos.putNextEntry(ZipEntry("AndroidManifest.xml"))
                zos.write("manifest".toByteArray())
                zos.closeEntry()
                zos.putNextEntry(ZipEntry("resources.arsc"))
                zos.write("arsc".toByteArray())
                zos.closeEntry()
                zos.putNextEntry(ZipEntry("classes.dex"))
                zos.write("dex".toByteArray())
                zos.closeEntry()
            }
            val univDoc = AdminAgentDoc(
                id = "__UNIVERSAL__",
                adminUid = "adm_univ",
                agentName = "Universal Update"
            )
            val identity = X509SelfSignedCert.generateInMemory("CN=UnivCheck")
            val lockJson = String(
                AgentApkBuilder.buildAgentLockJsonBytes(univDoc, tempBaseApk, identity.certificate.encoded),
                Charsets.UTF_8
            )
            assertTrue(lockJson.contains("\"agentId\":\"__UNIVERSAL__\""))
            assertTrue(lockJson.contains("\"payload\":\"\""))
            assertTrue(lockJson.contains("\"seal\":\""))
        } finally {
            tempBaseApk.delete()
        }
    }
}
