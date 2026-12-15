package com.rc.admin.apk

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.rc.admin.data.AdminAgentDoc
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipFile
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

data class BuiltAgentApk(
    val fileName: String,
    val cacheFile: File,
    val shareUri: Uri,
    val downloadsDisplayPath: String
)

object AgentApkBuilder {

    const val BASE_APK_ASSET = "agent_base.apk"
    const val AGENT_LOCK_ENTRY = "assets/agent_lock.json"
    private const val SEAL_KEY_PREFIX = "RcSeal#9fA2!vQ8_AgentGuard_2026"

    private fun jsonEscape(value: String): String = buildString(value.length + 4) {
        append('"')
        for (ch in value) {
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\b' -> append("\\b")
                '\u000C' -> append("\\f")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (ch < ' ') {
                    append(String.format("\\u%04x", ch.code))
                } else {
                    append(ch)
                }
            }
        }
        append('"')
    }

    internal data class BaseApkHashes(
        val dexShaHex: String,
        val manifestShaHex: String,
        val resShaHex: String
    )

    internal fun computeBaseApkHashes(baseApkFile: File): BaseApkHashes {
        ZipFile(baseApkFile).use { zip ->
            val dexEntries = mutableListOf<String>()
            val resEntries = mutableListOf<String>()
            var hasManifest = false
            var hasArsc = false

            val entries = zip.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                if (entry.isDirectory) continue
                val name = entry.name
                when {
                    name == "AndroidManifest.xml" -> hasManifest = true
                    name == "resources.arsc" -> hasArsc = true
                    name.startsWith("classes") && name.endsWith(".dex") && !name.contains('/') -> {
                        dexEntries.add(name)
                    }
                    name.startsWith("res/") -> {
                        resEntries.add(name)
                    }
                }
            }
            require(hasManifest && hasArsc && dexEntries.isNotEmpty()) {
                "Base APK missing required AndroidManifest/resources/dex artifacts."
            }

            dexEntries.sort()
            resEntries.sort()

            val buf = ByteArray(16 * 1024)
            val dexMd = MessageDigest.getInstance("SHA-256")
            for (dexName in dexEntries) {
                dexMd.update(dexName.toByteArray(Charsets.UTF_8))
                val entry = zip.getEntry(dexName)
                zip.getInputStream(entry).use { input ->
                    while (true) {
                        val r = input.read(buf)
                        if (r <= 0) break
                        dexMd.update(buf, 0, r)
                    }
                }
            }

            val manifestMd = MessageDigest.getInstance("SHA-256")
            zip.getInputStream(zip.getEntry("AndroidManifest.xml")).use { input ->
                while (true) {
                    val r = input.read(buf)
                    if (r <= 0) break
                    manifestMd.update(buf, 0, r)
                }
            }

            val resMd = MessageDigest.getInstance("SHA-256")
            zip.getInputStream(zip.getEntry("resources.arsc")).use { input ->
                while (true) {
                    val r = input.read(buf)
                    if (r <= 0) break
                    resMd.update(buf, 0, r)
                }
            }
            for (resName in resEntries) {
                resMd.update(resName.toByteArray(Charsets.UTF_8))
                val entry = zip.getEntry(resName)
                zip.getInputStream(entry).use { input ->
                    while (true) {
                        val r = input.read(buf)
                        if (r <= 0) break
                        resMd.update(buf, 0, r)
                    }
                }
            }

            return BaseApkHashes(
                dexShaHex = bytesToHex(dexMd.digest()),
                manifestShaHex = bytesToHex(manifestMd.digest()),
                resShaHex = bytesToHex(resMd.digest())
            )
        }
    }

    internal fun computeHmacSeal(
        agentId: String,
        adminUid: String,
        agentName: String,
        payload: String,
        certShaHex: String,
        dexShaHex: String,
        manifestShaHex: String,
        resShaHex: String
    ): String {
        val keySeed = "$SEAL_KEY_PREFIX|$agentId|$certShaHex".toByteArray(Charsets.UTF_8)
        val hmacKey = MessageDigest.getInstance("SHA-256").digest(keySeed)
        val msg = "$agentId|$adminUid|$agentName|$payload|$certShaHex|$dexShaHex|$manifestShaHex|$resShaHex"
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(hmacKey, "HmacSHA256"))
        return bytesToHex(mac.doFinal(msg.toByteArray(Charsets.UTF_8)))
    }

    fun buildAgentLockJsonBytes(
        agent: AdminAgentDoc,
        baseApkFile: File? = null,
        certDerBytes: ByteArray? = null
    ): ByteArray {
        val encodedPayload = if (agent.id == "__UNIVERSAL__") {
            ""
        } else {
            encodePayload(
                stex = agent.stexApiKey,
                mk = agent.mkApiKey,
                sl = agent.slApiKey,
                arzen = agent.arzenApiKey,
                agentId = agent.id,
                channelMode = agent.channelMode,
                channelUrl = agent.channelUrl,
                withdrawEnabled = agent.withdrawEnabled,
                stexOn = agent.stexActive,
                mkOn = agent.mkActive,
                slOn = agent.slActive,
                arzenOn = agent.arzenActive
            )
        }
        val sealHex = if (baseApkFile != null && certDerBytes != null) {
            val hashes = computeBaseApkHashes(baseApkFile)
            val certShaHex = bytesToHex(MessageDigest.getInstance("SHA-256").digest(certDerBytes))
            computeHmacSeal(
                agentId = agent.id,
                adminUid = agent.adminUid,
                agentName = agent.agentName,
                payload = encodedPayload,
                certShaHex = certShaHex,
                dexShaHex = hashes.dexShaHex,
                manifestShaHex = hashes.manifestShaHex,
                resShaHex = hashes.resShaHex
            )
        } else {
            ""
        }

        val json = buildString {
            append('{')
            append("\"locked\":true,")
            append("\"agentId\":").append(jsonEscape(agent.id)).append(',')
            append("\"agentName\":").append(jsonEscape(agent.agentName)).append(',')
            append("\"adminUid\":").append(jsonEscape(agent.adminUid)).append(',')
            append("\"payload\":").append(jsonEscape(encodedPayload))
            if (sealHex.isNotEmpty()) {
                append(",\"seal\":").append(jsonEscape(sealHex))
            }
            append('}')
        }
        return json.toByteArray(Charsets.UTF_8)
    }

    fun encodePayload(
        stex: String,
        mk: String,
        sl: String,
        arzen: String,
        agentId: String,
        channelMode: String = AdminAgentDoc.CHANNEL_MODE_GLOBAL,
        channelUrl: String = "",
        withdrawEnabled: Boolean = true,
        stexOn: Boolean = true,
        mkOn: Boolean = true,
        slOn: Boolean = true,
        arzenOn: Boolean = true
    ): String {
        val cleanMode = when (channelMode.trim().uppercase()) {
            AdminAgentDoc.CHANNEL_MODE_CUSTOM -> AdminAgentDoc.CHANNEL_MODE_CUSTOM
            AdminAgentDoc.CHANNEL_MODE_NONE -> AdminAgentDoc.CHANNEL_MODE_NONE
            else -> AdminAgentDoc.CHANNEL_MODE_GLOBAL
        }
        val plain = buildString {
            append('{')
            append("\"stex\":").append(jsonEscape(stex.trim())).append(',')
            append("\"mk\":").append(jsonEscape(mk.trim())).append(',')
            append("\"sl\":").append(jsonEscape(sl.trim())).append(',')
            append("\"arzen\":").append(jsonEscape(arzen.trim())).append(',')
            append("\"chMode\":").append(jsonEscape(cleanMode)).append(',')
            append("\"chUrl\":").append(jsonEscape(channelUrl.trim())).append(',')
            append("\"wEn\":").append(withdrawEnabled).append(',')
            append("\"stexOn\":").append(stexOn).append(',')
            append("\"mkOn\":").append(mkOn).append(',')
            append("\"slOn\":").append(slOn).append(',')
            append("\"arzenOn\":").append(arzenOn)
            append('}')
        }.toByteArray(Charsets.UTF_8)

        val keyBytes = ("rc_agent_lock_$agentId").toByteArray(Charsets.UTF_8)
        val out = ByteArray(plain.size)
        for (i in plain.indices) {
            val k = keyBytes[i % keyBytes.size].toInt() and 0xFF
            val mix = (i * 41 + 0x5D) and 0xFF
            out[i] = ((plain[i].toInt() and 0xFF) xor k xor mix).toByte()
        }
        return encodeBase64(out)
    }

    private fun bytesToHex(bytes: ByteArray): String {
        val chars = "0123456789abcdef"
        val out = CharArray(bytes.size * 2)
        for (i in bytes.indices) {
            val v = bytes[i].toInt() and 0xFF
            out[i * 2] = chars[v ushr 4]
            out[i * 2 + 1] = chars[v and 0x0F]
        }
        return String(out)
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

    suspend fun buildAndExportAgentApk(
        context: Context,
        agent: AdminAgentDoc
    ): Result<BuiltAgentApk> = withContext(Dispatchers.IO) {
        var tempBaseFile: File? = null
        try {
            val appCtx = context.applicationContext
            val safeName = agent.agentName.trim()
                .replace(Regex("[^a-zA-Z0-9._-]+"), "_")
                .trim('_')
                .ifBlank { "agent" }
                .take(28)
            val shortId = agent.id.takeLast(6)
            val fileName = "RCcreateFB_Agent_${safeName}_$shortId.apk"

            val outDir = File(appCtx.cacheDir, "apks").apply { mkdirs() }
            val outFile = File(outDir, fileName)
            tempBaseFile = File(outDir, "tmp_base_${System.currentTimeMillis()}.apk")

            appCtx.assets.open(BASE_APK_ASSET).use { assetIn ->
                tempBaseFile.outputStream().buffered().use { baseOut ->
                    assetIn.copyTo(baseOut)
                }
            }

            val identity = X509SelfSignedCert.loadOrCreate(appCtx)
            val lockBytes = buildAgentLockJsonBytes(
                agent = agent,
                baseApkFile = tempBaseFile,
                certDerBytes = identity.certificate.encoded
            )

            tempBaseFile.inputStream().buffered().use { baseIn ->
                outFile.outputStream().buffered().use { apkOut ->
                    ApkV2Signer.repackageAndSign(
                        baseApkStream = baseIn,
                        extraEntries = mapOf(AGENT_LOCK_ENTRY to lockBytes),
                        identity = identity,
                        output = apkOut
                    )
                }
            }

            val downloadsPath = saveToDownloads(appCtx, outFile, fileName)
            val shareUri = FileProvider.getUriForFile(
                appCtx,
                "${appCtx.packageName}.fileprovider",
                outFile
            )

            Result.success(
                BuiltAgentApk(
                    fileName = fileName,
                    cacheFile = outFile,
                    shareUri = shareUri,
                    downloadsDisplayPath = downloadsPath
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            try {
                tempBaseFile?.delete()
            } catch (_: Throwable) {}
        }
    }

    suspend fun buildUniversalUpdateApk(
        context: Context,
        adminUid: String,
        versionName: String = "2.0"
    ): Result<BuiltAgentApk> = withContext(Dispatchers.IO) {
        var tempBaseFile: File? = null
        try {
            val appCtx = context.applicationContext
            val safeVer = versionName.trim()
                .replace(Regex("[^a-zA-Z0-9._-]+"), "_")
                .trim('_')
                .ifBlank { "update" }
                .take(20)
            val fileName = "RCcreateFB_Update_v$safeVer.apk"

            val outDir = File(appCtx.cacheDir, "apks").apply { mkdirs() }
            val outFile = File(outDir, fileName)
            tempBaseFile = File(outDir, "tmp_upd_base_${System.currentTimeMillis()}.apk")

            appCtx.assets.open(BASE_APK_ASSET).use { assetIn ->
                tempBaseFile.outputStream().buffered().use { baseOut ->
                    assetIn.copyTo(baseOut)
                }
            }

            val universalAgent = AdminAgentDoc(
                id = "__UNIVERSAL__",
                adminUid = adminUid.trim(),
                agentName = "Update"
            )
            val identity = X509SelfSignedCert.loadOrCreate(appCtx)
            val lockBytes = buildAgentLockJsonBytes(
                agent = universalAgent,
                baseApkFile = tempBaseFile,
                certDerBytes = identity.certificate.encoded
            )

            tempBaseFile.inputStream().buffered().use { baseIn ->
                outFile.outputStream().buffered().use { apkOut ->
                    ApkV2Signer.repackageAndSign(
                        baseApkStream = baseIn,
                        extraEntries = mapOf(AGENT_LOCK_ENTRY to lockBytes),
                        identity = identity,
                        output = apkOut
                    )
                }
            }

            val downloadsPath = saveToDownloads(appCtx, outFile, fileName)
            val shareUri = FileProvider.getUriForFile(
                appCtx,
                "${appCtx.packageName}.fileprovider",
                outFile
            )

            Result.success(
                BuiltAgentApk(
                    fileName = fileName,
                    cacheFile = outFile,
                    shareUri = shareUri,
                    downloadsDisplayPath = downloadsPath
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            try {
                tempBaseFile?.delete()
            } catch (_: Throwable) {}
        }
    }

    @Suppress("DEPRECATION")
    private fun saveToDownloads(context: Context, sourceFile: File, fileName: String): String {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/vnd.android.package-archive")
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { dst ->
                        sourceFile.inputStream().use { src -> src.copyTo(dst) }
                    }
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    "Download/$fileName"
                } else {
                    sourceFile.name
                }
            } else {
                val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                if (!downloadsDir.exists()) downloadsDir.mkdirs()
                val dst = File(downloadsDir, fileName)
                sourceFile.copyTo(dst, overwrite = true)
                "Download/$fileName"
            }
        } catch (_: Exception) {
            sourceFile.name
        }
    }
}
