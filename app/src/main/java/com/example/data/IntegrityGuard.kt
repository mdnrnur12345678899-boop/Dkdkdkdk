package com.example.data

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Debug
import android.os.Process
import com.example.BuildConfig
import org.json.JSONObject
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.zip.ZipFile
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

internal object IntegrityGuard {

    private const val APK_SIG_BLOCK_V2_ID = 0x7109871a

    @Volatile
    private var fullDigestVerified = false

    fun verifyQuickOrCrash(context: Context) {
        verifyInternal(context, forceFullCheck = !fullDigestVerified)
    }

    fun verifyBackgroundArtifactsOrCrash(context: Context) {
        verifyInternal(context, forceFullCheck = !fullDigestVerified)
    }

    fun verifyOrCrash(context: Context) {
        verifyInternal(context, forceFullCheck = !fullDigestVerified)
    }

    private fun verifyInternal(context: Context, forceFullCheck: Boolean) {
        if (isRobolectric()) return
        val appCtx = context.applicationContext ?: context

        if (appCtx.packageName != K.expectedPkg) {
            killAndCrash()
        }

        if (BuildConfig.DEBUG) {
            // In debug builds we only enforce lock seal when an explicitly sealed agent_lock.json is present.
            if (forceFullCheck) {
                verifyDebugAgentLockSealIfPresent(appCtx)
                fullDigestVerified = true
            }
            return
        }

        val appInfo = appCtx.applicationInfo
        if ((appInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
            killAndCrash()
        }
        if (Debug.isDebuggerConnected() || Debug.waitingForDebugger()) {
            killAndCrash()
        }
        val label = try {
            appInfo.loadLabel(appCtx.packageManager)?.toString()?.trim().orEmpty()
        } catch (_: Throwable) {
            ""
        }
        if (label != K.expectedAppLabel) {
            killAndCrash()
        }
        if (!forceFullCheck) return

        val apkPath = appInfo.sourceDir
        if (apkPath.isNullOrBlank()) {
            killAndCrash()
        }
        val apkFile = File(apkPath)
        if (!apkFile.isFile) {
            killAndCrash()
        }

        val pmCertSha = readPackageManagerCertSha256(appCtx) ?: killAndCrash()
        val diskV2CertBytes = extractApkV2FirstCertBytes(apkFile) ?: killAndCrash()
        val diskV2CertSha = sha256Hex(diskV2CertBytes)
        if (!constantTimeEquals(pmCertSha, diskV2CertSha)) {
            killAndCrash()
        }
        verifyApkZipAndSeal(appCtx, apkFile, diskV2CertSha)
        fullDigestVerified = true
    }

    private fun verifyDebugAgentLockSealIfPresent(context: Context) {
        val apkPath = context.applicationInfo?.sourceDir ?: return
        val apkFile = File(apkPath)
        if (!apkFile.isFile) return
        val lockRaw = try {
            context.assets.open(K.lockFileName).use { it.readBytes() }
        } catch (_: Throwable) {
            return
        }
        val json = try {
            JSONObject(String(lockRaw, Charsets.UTF_8))
        } catch (_: Throwable) {
            killAndCrash()
        }
        if (!json.optBoolean(K.lockKeyLocked, false)) return
        val seal = json.optString(K.lockKeySeal, "").trim().lowercase()
        if (seal.isEmpty()) return
        val pmCertSha = readPackageManagerCertSha256(context) ?: killAndCrash()
        val diskV2CertBytes = extractApkV2FirstCertBytes(apkFile) ?: killAndCrash()
        val diskV2CertSha = sha256Hex(diskV2CertBytes)
        if (!constantTimeEquals(pmCertSha, diskV2CertSha)) {
            killAndCrash()
        }
        verifyApkZipAndSeal(context, apkFile, diskV2CertSha)
    }

    internal fun verifyApkZipAndSeal(context: Context, apkFile: File, certShaHex: String) {
        val hashes = computeApkArtifactHashes(apkFile) ?: killAndCrash()
        val assetLockBytes = try {
            context.assets.open(K.lockFileName).use { it.readBytes() }
        } catch (_: Throwable) {
            null
        }
        val lockJson = hashes.lockBytes?.let { bytes ->
            try {
                JSONObject(String(bytes, Charsets.UTF_8))
            } catch (_: Throwable) {
                killAndCrash()
            }
        }
        val locked = lockJson?.optBoolean(K.lockKeyLocked, false) == true
        if (locked) {
            if (assetLockBytes == null || hashes.lockBytes == null || !assetLockBytes.contentEquals(hashes.lockBytes)) {
                killAndCrash()
            }
            val agentId = lockJson!!.optString(K.lockKeyAgentId, "").trim()
            val adminUid = lockJson.optString(K.lockKeyAdminUid, "").trim()
            val agentName = lockJson.optString(K.lockKeyAgentName, "").trim()
            val payload = lockJson.optString(K.lockKeyPayload, "").trim()
            val seal = lockJson.optString(K.lockKeySeal, "").trim().lowercase()
            if (agentId.isEmpty() || adminUid.isEmpty() || agentName.isEmpty() || seal.length != 64) {
                killAndCrash()
            }
            val expectedSeal = computeAgentHmacSeal(
                agentId = agentId,
                adminUid = adminUid,
                agentName = agentName,
                payload = payload,
                certShaHex = certShaHex,
                dexShaHex = hashes.dexShaHex,
                manifestShaHex = hashes.manifestShaHex,
                resShaHex = hashes.resShaHex
            )
            if (!constantTimeEquals(expectedSeal, seal)) {
                killAndCrash()
            }
        } else {
            if ((assetLockBytes != null) != (hashes.lockBytes != null)) {
                killAndCrash()
            }
            if (assetLockBytes != null && hashes.lockBytes != null && !assetLockBytes.contentEquals(hashes.lockBytes)) {
                killAndCrash()
            }
            val computedReleaseSeal = computeReleaseCertSeal(certShaHex)
            if (!constantTimeEquals(computedReleaseSeal, BuildConfig.BUILD_CERT_SEAL.lowercase())) {
                killAndCrash()
            }
            val assetSelfSeal = try {
                val entryName = K.selfSealEntry.removePrefix("assets/")
                context.assets.open(entryName).use { String(it.readBytes(), Charsets.UTF_8).trim().lowercase() }
            } catch (_: Throwable) {
                null
            }
            val zipSelfSeal = hashes.selfSealBytes?.let {
                String(it, Charsets.UTF_8).trim().lowercase()
            }
            if (assetSelfSeal == null || zipSelfSeal == null || assetSelfSeal != zipSelfSeal || zipSelfSeal.length != 64) {
                killAndCrash()
            }
            val expectedSelfSeal = computeSelfHmacSeal(
                certShaHex = certShaHex,
                dexShaHex = hashes.dexShaHex,
                manifestShaHex = hashes.manifestShaHex,
                resShaHex = hashes.resShaHex
            )
            if (!constantTimeEquals(expectedSelfSeal, zipSelfSeal)) {
                killAndCrash()
            }
        }
    }

    internal data class ApkArtifactHashes(
        val dexShaHex: String,
        val manifestShaHex: String,
        val resShaHex: String,
        val lockBytes: ByteArray?,
        val selfSealBytes: ByteArray? = null
    )

    internal fun computeApkArtifactHashes(apkFile: File): ApkArtifactHashes? {
        return try {
            ZipFile(apkFile).use { zip ->
                val dexEntries = mutableListOf<String>()
                val resEntries = mutableListOf<String>()
                var hasManifest = false
                var hasResourcesArsc = false

                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    if (entry.isDirectory) continue
                    val name = entry.name
                    when {
                        name == K.entryManifest -> hasManifest = true
                        name == K.entryResources -> hasResourcesArsc = true
                        name.startsWith(K.prefixClasses) && name.endsWith(K.suffixDex) && !name.contains('/') -> {
                            dexEntries.add(name)
                        }
                        name.startsWith(K.prefixRes) -> {
                            resEntries.add(name)
                        }
                    }
                }

                if (!hasManifest || !hasResourcesArsc || dexEntries.isEmpty()) {
                    return null
                }

                dexEntries.sort()
                resEntries.sort()

                val buf = ByteArray(16 * 1024)
                val dexMd = MessageDigest.getInstance(K.sha256)
                for (dexName in dexEntries) {
                    dexMd.update(dexName.toByteArray(Charsets.UTF_8))
                    val entry = zip.getEntry(dexName) ?: return null
                    zip.getInputStream(entry).use { input ->
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            dexMd.update(buf, 0, read)
                        }
                    }
                }
                val dexShaHex = bytesToHex(dexMd.digest())

                val manifestMd = MessageDigest.getInstance(K.sha256)
                val manifestEntry = zip.getEntry(K.entryManifest) ?: return null
                zip.getInputStream(manifestEntry).use { input ->
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        manifestMd.update(buf, 0, read)
                    }
                }
                val manifestShaHex = bytesToHex(manifestMd.digest())

                val resMd = MessageDigest.getInstance(K.sha256)
                val arscEntry = zip.getEntry(K.entryResources) ?: return null
                zip.getInputStream(arscEntry).use { input ->
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        resMd.update(buf, 0, read)
                    }
                }
                for (resName in resEntries) {
                    resMd.update(resName.toByteArray(Charsets.UTF_8))
                    val entry = zip.getEntry(resName) ?: return null
                    zip.getInputStream(entry).use { input ->
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            resMd.update(buf, 0, read)
                        }
                    }
                }
                val resShaHex = bytesToHex(resMd.digest())

                val lockBytes = zip.getEntry(K.prefixAssetsLock)?.let { entry ->
                    zip.getInputStream(entry).use { it.readBytes() }
                }
                val selfSealBytes = zip.getEntry(K.selfSealEntry)?.let { entry ->
                    zip.getInputStream(entry).use { it.readBytes() }
                }

                ApkArtifactHashes(
                    dexShaHex = dexShaHex,
                    manifestShaHex = manifestShaHex,
                    resShaHex = resShaHex,
                    lockBytes = lockBytes,
                    selfSealBytes = selfSealBytes
                )
            }
        } catch (_: Throwable) {
            null
        }
    }

    internal fun computeAgentHmacSeal(
        agentId: String,
        adminUid: String,
        agentName: String,
        payload: String,
        certShaHex: String,
        dexShaHex: String,
        manifestShaHex: String,
        resShaHex: String
    ): String {
        val keySeed = "${K.sealHmacKeyPrefix}|$agentId|$certShaHex".toByteArray(Charsets.UTF_8)
        val hmacKey = MessageDigest.getInstance(K.sha256).digest(keySeed)
        val msg = "$agentId|$adminUid|$agentName|$payload|$certShaHex|$dexShaHex|$manifestShaHex|$resShaHex"
        val mac = Mac.getInstance(K.hmacSha256)
        mac.init(SecretKeySpec(hmacKey, K.hmacSha256))
        return bytesToHex(mac.doFinal(msg.toByteArray(Charsets.UTF_8)))
    }

    internal fun computeSelfHmacSeal(
        certShaHex: String,
        dexShaHex: String,
        manifestShaHex: String,
        resShaHex: String
    ): String {
        val keySeed = "${K.selfSealHmacPrefix}|${K.expectedPkg}|$certShaHex".toByteArray(Charsets.UTF_8)
        val hmacKey = MessageDigest.getInstance(K.sha256).digest(keySeed)
        val msg = "${K.expectedPkg}|${K.expectedAppLabel}|$certShaHex|$dexShaHex|$manifestShaHex|$resShaHex"
        val mac = Mac.getInstance(K.hmacSha256)
        mac.init(SecretKeySpec(hmacKey, K.hmacSha256))
        return bytesToHex(mac.doFinal(msg.toByteArray(Charsets.UTF_8)))
    }

    private fun computeReleaseCertSeal(certShaHex: String): String {
        val certBytes = hexToBytes(certShaHex) ?: return ""
        val pkgSeed = MessageDigest.getInstance(K.sha256)
            .digest("${K.expectedPkg}|${K.expectedAppLabel}".toByteArray(Charsets.UTF_8))
        val out = ByteArray(32)
        for (i in 0 until 32) {
            val mask = (0xA9 + i * 53) and 0xFF
            out[i] = ((pkgSeed[i].toInt() and 0xFF) xor (certBytes[i].toInt() and 0xFF) xor mask).toByte()
        }
        return bytesToHex(out)
    }

    @Suppress("DEPRECATION")
    private fun readPackageManagerCertSha256(context: Context): String? {
        return try {
            val pm = context.packageManager
            val certBytes: ByteArray? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                val signingInfo = info.signingInfo ?: return null
                val signers = if (signingInfo.hasMultipleSigners()) {
                    signingInfo.apkContentsSigners
                } else {
                    signingInfo.signingCertificateHistory
                }
                signers?.firstOrNull()?.toByteArray()
            } else {
                val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
                info.signatures?.firstOrNull()?.toByteArray()
            }
            certBytes?.let { sha256Hex(it) }
        } catch (_: Throwable) {
            null
        }
    }

    internal fun getApkSigningCertSha256(context: Context): String? =
        readPackageManagerCertSha256(context.applicationContext ?: context)

    internal fun extractApkV2FirstCertBytes(apkFile: File): ByteArray? {
        return try {
            RandomAccessFile(apkFile, "r").use { raf ->
                val fileLen = raf.length()
                if (fileLen < 64L) return null
                val searchWindow = minOf(65536L + 22L, fileLen).toInt()
                val tailStart = fileLen - searchWindow
                val tail = ByteArray(searchWindow)
                raf.seek(tailStart)
                raf.readFully(tail)

                var eocdRel = -1
                for (i in (searchWindow - 22) downTo 0) {
                    if (tail[i] == 0x50.toByte() &&
                        tail[i + 1] == 0x4B.toByte() &&
                        tail[i + 2] == 0x05.toByte() &&
                        tail[i + 3] == 0x06.toByte()
                    ) {
                        val commentLen = ByteBuffer.wrap(tail, i + 20, 2)
                            .order(ByteOrder.LITTLE_ENDIAN).short.toInt() and 0xFFFF
                        if (i + 22 + commentLen == searchWindow) {
                            eocdRel = i
                            break
                        }
                    }
                }
                if (eocdRel < 0) return null

                val cdOffset = ByteBuffer.wrap(tail, eocdRel + 16, 4)
                    .order(ByteOrder.LITTLE_ENDIAN).int.toLong() and 0xFFFFFFFFL
                if (cdOffset < 32L || cdOffset > fileLen) return null

                val footer = ByteArray(24)
                raf.seek(cdOffset - 24L)
                raf.readFully(footer)
                val magic = K.apkSigMagic.toByteArray(Charsets.US_ASCII)
                for (i in magic.indices) {
                    if (footer[8 + i] != magic[i]) return null
                }

                val sizeOfBlockFooter = ByteBuffer.wrap(footer, 0, 8)
                    .order(ByteOrder.LITTLE_ENDIAN).long
                if (sizeOfBlockFooter < 24L || sizeOfBlockFooter > 8L * 1024L * 1024L) return null

                val blockStart = cdOffset - 8L - sizeOfBlockFooter
                if (blockStart < 0L) return null
                val blockSizeInt = (cdOffset - blockStart).toInt()
                val block = ByteArray(blockSizeInt)
                raf.seek(blockStart)
                raf.readFully(block)

                val bb = ByteBuffer.wrap(block).order(ByteOrder.LITTLE_ENDIAN)
                val sizeOfBlockHeader = bb.long
                if (sizeOfBlockHeader != sizeOfBlockFooter) return null

                val pairsEnd = block.size - 24
                while (bb.position() + 12 <= pairsEnd) {
                    val pairLen = bb.long
                    if (pairLen < 4L || bb.position() + pairLen > pairsEnd) return null
                    val id = bb.int
                    val valueLen = (pairLen - 4L).toInt()
                    if (id == APK_SIG_BLOCK_V2_ID) {
                        val valueEnd = bb.position() + valueLen
                        if (valueEnd > pairsEnd) return null
                        // signers length-prefixed sequence
                        val signersLen = bb.int
                        if (signersLen < 4 || bb.position() + signersLen > valueEnd) return null
                        // first signer
                        val firstSignerLen = bb.int
                        val signerEnd = bb.position() + firstSignerLen
                        if (firstSignerLen < 4 || signerEnd > valueEnd) return null
                        // signedData
                        val signedDataLen = bb.int
                        val signedDataEnd = bb.position() + signedDataLen
                        if (signedDataLen < 4 || signedDataEnd > signerEnd) return null
                        // digests (skip)
                        val digestsLen = bb.int
                        if (digestsLen < 0 || bb.position() + digestsLen > signedDataEnd) return null
                        bb.position(bb.position() + digestsLen)
                        // certificates
                        val certsLen = bb.int
                        val certsEnd = bb.position() + certsLen
                        if (certsLen < 4 || certsEnd > signedDataEnd) return null
                        // first cert
                        val firstCertLen = bb.int
                        if (firstCertLen <= 0 || bb.position() + firstCertLen > certsEnd) return null
                        val cert = ByteArray(firstCertLen)
                        bb.get(cert)
                        return cert
                    } else {
                        bb.position(bb.position() + valueLen)
                    }
                }
                null
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun sha256Hex(bytes: ByteArray): String {
        return bytesToHex(MessageDigest.getInstance(K.sha256).digest(bytes))
    }

    private fun bytesToHex(bytes: ByteArray): String {
        val hex = CharArray(bytes.size * 2)
        val chars = "0123456789abcdef"
        for (i in bytes.indices) {
            val v = bytes[i].toInt() and 0xFF
            hex[i * 2] = chars[v ushr 4]
            hex[i * 2 + 1] = chars[v and 0x0F]
        }
        return String(hex)
    }

    private fun hexToBytes(hex: String): ByteArray? {
        if (hex.length % 2 != 0) return null
        val out = ByteArray(hex.length / 2)
        for (i in out.indices) {
            val hi = hex[i * 2].digitToIntOrNull(16) ?: return null
            val lo = hex[i * 2 + 1].digitToIntOrNull(16) ?: return null
            out[i] = ((hi shl 4) or lo).toByte()
        }
        return out
    }

    private fun constantTimeEquals(a: String, b: String): Boolean {
        if (a.length != b.length) return false
        var diff = 0
        for (i in a.indices) {
            diff = diff or (a[i].code xor b[i].code)
        }
        return diff == 0
    }

    private fun isRobolectric(): Boolean {
        return Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
    }

    private fun killAndCrash(): Nothing {
        try {
            Process.killProcess(Process.myPid())
        } catch (_: Throwable) {}
        try {
            Runtime.getRuntime().halt(1)
        } catch (_: Throwable) {}
        throw SecurityException()
    }
}
