package com.rc.agent

import com.rc.agent.data.IntegrityGuard
import com.rc.agent.data.PasswordHasher
import com.rc.agent.data.V
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class AgentSecurityAndVaultTest {

    @Test
    fun agentVaultV_decodesAllFirestoreAndSecurityConstantsAccurately() {
        assertEquals("agent_locks", V.colAgentLocks)
        assertEquals("agents", V.colAgents)
        assertEquals("users", V.colUsers)
        assertEquals("rates", V.colRates)
        assertEquals("stats", V.colStats)
        assertEquals("withdraw_requests", V.colWithdrawRequests)
        assertEquals("notices", V.colNotices)

        assertEquals("current", V.docCurrent)
        assertEquals("withdraw_settings", V.docWithdrawSettings)
        assertEquals("payment_methods", V.docPaymentMethods)

        assertEquals("agentId", V.fldAgentId)
        assertEquals("agentName", V.fldAgentName)
        assertEquals("username", V.fldUsername)
        assertEquals("adminUid", V.fldAdminUid)
        assertEquals("status", V.fldStatus)
        assertEquals("portalStatus", V.fldPortalStatus)
        assertEquals("withdrawEnabled", V.fldWithdrawEnabled)
        assertEquals("minWithdraw", V.fldMinWithdraw)
        assertEquals("stexActive", V.fldStexActive)
        assertEquals("mkActive", V.fldMkActive)
        assertEquals("slActive", V.fldSlActive)
        assertEquals("arzenActive", V.fldArzenActive)
        assertEquals("channelUrl", V.fldChannelUrl)
        assertEquals("passwordSalt", V.fldPasswordSalt)
        assertEquals("passwordHash", V.fldPasswordHash)
        assertEquals("globalRate", V.fldGlobalRate)
        assertEquals("rangeRates", V.fldRangeRates)
        assertEquals("userUid", V.fldUserUid)
        assertEquals("userName", V.fldUserName)
        assertEquals("paymentMethod", V.fldPaymentMethod)
        assertEquals("accountNumber", V.fldAccountNumber)
        assertEquals("amount", V.fldAmount)
        assertEquals("balance", V.fldBalance)
        assertEquals("totalEarned", V.fldTotalEarned)
        assertEquals("totalWithdrawn", V.fldTotalWithdrawn)
        assertEquals("totalOtps", V.fldTotalOtps)
        assertEquals("customRate", V.fldCustomRate)
        assertEquals("isBlocked", V.fldIsBlocked)
        assertEquals("methods", V.fldMethods)
        assertEquals("noticeSeqId", V.fldNoticeSeqId)
        assertEquals("title", V.fldTitle)
        assertEquals("message", V.fldMessage)
        assertEquals("createdAt", V.fldCreatedAt)
        assertEquals("updatedAt", V.fldUpdatedAt)

        assertEquals("ACTIVE", V.statusActive)
        assertEquals("BLOCKED", V.statusBlocked)

        assertEquals("rc_agent_auth_prefs", V.prefAuth)
        assertEquals("agent_id", V.keyAgentId)
        assertEquals("agent_name", V.keyAgentName)
        assertEquals("username", V.keyUsername)
        assertEquals("admin_uid", V.keyAdminUid)
        assertEquals("status", V.keyStatus)
        assertEquals("portal_status", V.keyPortalStatus)
        assertEquals("withdraw_enabled", V.keyWithdrawEnabled)
        assertEquals("min_withdraw", V.keyMinWithdraw)
        assertEquals("stex_active", V.keyStexActive)
        assertEquals("mk_active", V.keyMkActive)
        assertEquals("sl_active", V.keySlActive)
        assertEquals("arzen_active", V.keyArzenActive)
        assertEquals("channel_url", V.keyChannelUrl)

        assertEquals("SHA-256", V.sha256)
        assertEquals("HmacSHA256", V.hmacSha256)
        assertEquals("AndroidManifest.xml", V.entryManifest)
        assertEquals("resources.arsc", V.entryResources)
        assertEquals("classes", V.prefixClasses)
        assertEquals(".dex", V.suffixDex)
        assertEquals("res/", V.prefixRes)
        assertEquals("com.rc.ajent", V.expectedPkg)
        assertEquals("RC AJENT", V.expectedAppLabel)
        assertEquals("APK Sig Block 42", V.apkSigMagic)
        assertEquals("assets/ag_seal.bin", V.selfSealEntry)
        assertEquals("agent_notices", V.docAgentNoticesFallback)
        assertEquals("items", V.fldNoticeItems)
        assertEquals("id", V.fldNoticeId)
    }

    @Test
    fun passwordHasher_verifiesCorrectAndRejectsWrongPassword() {
        val salt = ByteArray(16) { (it + 1).toByte() }
        val mac = javax.crypto.Mac.getInstance("HmacSHA256")
        mac.init(javax.crypto.spec.SecretKeySpec("AgentPass@99".toByteArray(Charsets.UTF_8), "HmacSHA256"))
        mac.update(salt)
        mac.update(byteArrayOf(0, 0, 0, 1))
        var u = mac.doFinal()
        val t = u.copyOf()
        for (i in 2..60_000) {
            u = mac.doFinal(u)
            for (j in t.indices) t[j] = (t[j].toInt() xor u[j].toInt()).toByte()
        }
        val saltB64 = java.util.Base64.getEncoder().encodeToString(salt)
        val hashB64 = java.util.Base64.getEncoder().encodeToString(t)
        assertTrue(PasswordHasher.verifyPassword("AgentPass@99", saltB64, hashB64))
        assertFalse(PasswordHasher.verifyPassword("WrongPass@99", saltB64, hashB64))
    }

    @Test
    fun integrityGuard_computesReleaseCertSealAndDetectsArtifactTamper() {
        val uploadCertSha = "2acd21df97a1697f436822b94d859e2c6d10987429b34525db5418964b336cdf"
        assertEquals(
            "bd808ecd952a9387a9d6f553fc1534f68333e9cee30a69a731a17154be8a7103",
            IntegrityGuard.computeReleaseCertSeal(uploadCertSha)
        )

        val apkA = File.createTempFile("agent_apk_a_", ".apk")
        val apkB = File.createTempFile("agent_apk_b_", ".apk")
        try {
            fun writeZip(dst: File, dexData: String) {
                ZipOutputStream(dst.outputStream()).use { zos ->
                    zos.putNextEntry(ZipEntry("AndroidManifest.xml"))
                    zos.write("manifest-v1".toByteArray())
                    zos.closeEntry()
                    zos.putNextEntry(ZipEntry("resources.arsc"))
                    zos.write("arsc-v1".toByteArray())
                    zos.closeEntry()
                    zos.putNextEntry(ZipEntry("classes.dex"))
                    zos.write(dexData.toByteArray())
                    zos.closeEntry()
                }
            }
            writeZip(apkA, "dex-bytes-clean")
            writeZip(apkB, "dex-bytes-cleao") // 1-char tamper

            val hA = IntegrityGuard.computeApkArtifactHashes(apkA)!!
            val hB = IntegrityGuard.computeApkArtifactHashes(apkB)!!
            val sealA = IntegrityGuard.computeSelfHmacSeal(uploadCertSha, hA.dexShaHex, hA.manifestShaHex, hA.resShaHex)
            val sealB = IntegrityGuard.computeSelfHmacSeal(uploadCertSha, hB.dexShaHex, hB.manifestShaHex, hB.resShaHex)
            assertEquals(64, sealA.length)
            assertNotEquals(sealA, sealB)
        } finally {
            apkA.delete()
            apkB.delete()
        }
    }
}
