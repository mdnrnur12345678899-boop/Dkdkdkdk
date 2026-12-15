package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

sealed interface UpdateDownloadState {
    data object Idle : UpdateDownloadState
    data class Downloading(
        val progressPercent: Int,
        val bytesDownloaded: Long,
        val totalBytes: Long
    ) : UpdateDownloadState
    data class ReadyToInstall(val apkFile: File) : UpdateDownloadState
    data class Error(val message: String) : UpdateDownloadState
}

object AppUpdateManager {

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .followRedirects(true)
            .followSslRedirects(true)
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .build()
    }

    fun getCachedUpdateFile(context: Context, versionCode: Int): File {
        val dir = File(context.applicationContext.cacheDir, "updates").apply { mkdirs() }
        return File(dir, "rc_update_v$versionCode.apk")
    }

    fun canRequestPackageInstalls(context: Context): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            context.applicationContext.packageManager.canRequestPackageInstalls()
    }

    fun createInstallPermissionIntent(context: Context): Intent {
        return Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    suspend fun downloadApk(
        context: Context,
        apkUrl: String,
        versionCode: Int,
        onProgress: (percent: Int, downloaded: Long, total: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val cleanUrl = apkUrl.trim()
        if (!cleanUrl.startsWith("http://", ignoreCase = true) &&
            !cleanUrl.startsWith("https://", ignoreCase = true)
        ) {
            return@withContext Result.failure(IllegalArgumentException("সঠিক APK লিংক পাওয়া যায়নি"))
        }

        val updatesDir = File(appCtx.cacheDir, "updates").apply { mkdirs() }
        updatesDir.listFiles()?.forEach { old ->
            if (old.isFile && old.name != "rc_update_v$versionCode.apk") {
                runCatching { old.delete() }
            }
        }

        val targetFile = File(updatesDir, "rc_update_v$versionCode.apk")
        val tempFile = File(updatesDir, "rc_update_v$versionCode.apk.part")
        if (tempFile.exists()) tempFile.delete()

        try {
            val request = Request.Builder()
                .url(cleanUrl)
                .header("Accept", "application/vnd.android.package-archive,application/octet-stream,*/*")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("ডাউনলোড ব্যর্থ হয়েছে (HTTP ${response.code})")
                    )
                }
                val body = response.body ?: return@withContext Result.failure(
                    IllegalStateException("খালি ফাইল পাওয়া গেছে")
                )
                val totalBytes = body.contentLength()
                var downloaded = 0L
                val buf = ByteArray(16 * 1024)
                var lastPct = -1

                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        while (true) {
                            val read = input.read(buf)
                            if (read == -1) break
                            output.write(buf, 0, read)
                            downloaded += read
                            val pct = if (totalBytes > 0L) {
                                ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                            } else {
                                0
                            }
                            if (pct != lastPct || read < buf.size) {
                                lastPct = pct
                                onProgress(pct, downloaded, totalBytes)
                            }
                        }
                        output.flush()
                    }
                }
            }

            if (!tempFile.exists() || tempFile.length() < 64L * 1024L || !hasZipMagic(tempFile)) {
                tempFile.delete()
                return@withContext Result.failure(
                    IllegalStateException("সঠিক APK ফাইল নয় (HTML/লিংক চেক করুন)")
                )
            }

            if (targetFile.exists()) targetFile.delete()
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
            onProgress(100, targetFile.length(), targetFile.length())
            Result.success(targetFile)
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            tempFile.delete()
            Result.failure(t)
        }
    }

    private fun hasZipMagic(file: File): Boolean {
        return try {
            file.inputStream().use { ins ->
                val header = ByteArray(4)
                val n = ins.read(header)
                n >= 2 && header[0] == 0x50.toByte() && header[1] == 0x4B.toByte()
            }
        } catch (_: Throwable) {
            false
        }
    }

    fun launchApkInstaller(context: Context, apkFile: File): Boolean {
        return try {
            val authority = "${context.packageName}.fileprovider"
            val contentUri = FileProvider.getUriForFile(context, authority, apkFile)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Throwable) {
            false
        }
    }
}
