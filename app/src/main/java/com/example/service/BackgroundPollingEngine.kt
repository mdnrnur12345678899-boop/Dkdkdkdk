package com.example.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.app.NotificationCompat
import com.example.CopyOtpReceiver
import com.example.MainActivity
import com.example.data.FirebaseManager
import com.example.data.NoticeItem
import com.example.data.NoticeManager
import com.example.data.NoticesFetchResult
import com.example.data.OtpManager
import com.example.data.OtpPollStep
import com.example.data.RcApiClient
import com.example.data.Z
import com.example.data.copyToClipboard
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.net.HttpURLConnection
import java.util.concurrent.atomic.AtomicLong

object BackgroundPollingEngine {

    private const val OTP_CHANNEL_ID = "otp_channel"
    private const val NOTICES_CHANNEL_ID = "notices_channel"
    const val EXTRA_OPEN_NOTICES = "extra_open_notices"

    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())

    private val otpPollingToken = AtomicLong(0L)
    private var otpPollingJob: Job? = null

    @Volatile
    private var activeOtpConn: HttpURLConnection? = null
    private val processedOtpIds = HashSet<String>()

    private val mailOtpToken = AtomicLong(0L)
    private var mailOtpJob: Job? = null

    @Volatile
    private var noticesPollingJob: Job? = null

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

            // OTP Channel
            val otpChannel = NotificationChannel(
                OTP_CHANNEL_ID,
                "OTP Notifications",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Auto-received Facebook OTP alerts"
                enableVibration(true)
                setShowBadge(true)
            }
            manager.createNotificationChannel(otpChannel)

            // Bot Notices Channel
            val noticeChannel = NotificationChannel(
                NOTICES_CHANNEL_ID,
                "Bot Notices",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Live updates and announcements from Bot"
                enableVibration(true)
                setShowBadge(true)
            }
            manager.createNotificationChannel(noticeChannel)
        }
    }

    fun ensureNoticesPolling(context: Context) {
        val appCtx = context.applicationContext
        ensureChannels(appCtx)
        com.example.data.IntegrityGuard.verifyOrCrash(appCtx)
    }

    suspend fun fetchAndProcessNotices(context: Context) {
        val appCtx = context.applicationContext
        com.example.data.IntegrityGuard.verifyOrCrash(appCtx)
        val fetched = FirebaseManager.fetchBroadcastNoticesOnce(appCtx)
        if (fetched != null) {
            val serverLatestId = fetched.maxOfOrNull { it.id } ?: 0L
            val (prevLastId, newlyArrived) = NoticeManager.syncServerNotices(appCtx, fetched, serverLatestId)
            if (prevLastId > 0L) {
                for (notice in newlyArrived) {
                    showNoticeNotification(appCtx, notice)
                }
            }
        }
    }

    fun showNoticeNotification(context: Context, notice: NoticeItem) {
        try {
            ensureChannels(context)
            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(EXTRA_OPEN_NOTICES, true)
            }
            val openPending = PendingIntent.getActivity(
                context,
                (notice.id and 0xFFFF).toInt(),
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val parts = notice.text.split("\n", limit = 2)
            val title = if (parts.size == 2 && parts[0].isNotBlank()) {
                "📢 ${parts[0].trim()}"
            } else {
                "📢 New Notice"
            }
            val body = if (parts.size == 2 && parts[1].isNotBlank()) {
                parts[1].trim()
            } else {
                notice.text
            }

            val notification = NotificationCompat.Builder(context, NOTICES_CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setAutoCancel(true)
                .setContentIntent(openPending)
                .build()

            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            manager?.notify(9000 + (notice.id and 0x7FF).toInt(), notification)
        } catch (_: Exception) {}
    }

    private fun loadPersistedProcessedOtpIds(context: Context): Set<String> {
        val sp = context.getSharedPreferences("FBToolSecretStore", Context.MODE_PRIVATE)
        val raw = sp.getString("processed_otp_ids_v1", "") ?: ""
        return raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    }

    private fun persistProcessedOtpId(context: Context, otpId: String) {
        if (otpId.isBlank()) return
        val existing = loadPersistedProcessedOtpIds(context).toMutableList()
        if (!existing.contains(otpId)) {
            existing.add(otpId)
            val trimmed = if (existing.size > 120) existing.takeLast(120) else existing
            context.getSharedPreferences("FBToolSecretStore", Context.MODE_PRIVATE)
                .edit()
                .putString("processed_otp_ids_v1", trimmed.joinToString(","))
                .apply()
        }
    }

    fun startOtpPolling(
        context: Context,
        basePath: String,
        apiKey: String,
        targetNumber: String,
        provider: com.example.data.NumberApiProvider = com.example.data.NumberApiProvider.STEX,
        requestId: Long = 0L,
        rentalId: String = "",
        rid: String = ""
    ) {
        val appCtx = context.applicationContext
        com.example.data.IntegrityGuard.verifyOrCrash(appCtx)
        stopOtpPolling()
        val cleanTarget = targetNumber.replace(Regex("[^0-9]"), "")
        if (cleanTarget.isEmpty()) return
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            OtpManager.publishLiveStatus(cleanTarget, "OTP: Set ${provider.displayName} Key", isFinished = true)
            return
        }

        ensureChannels(appCtx)
        val myToken = otpPollingToken.incrementAndGet()
        val nowMs = System.currentTimeMillis()
        // Reject hits older than 3 minutes before number allocation (when phone clock is valid)
        val minAcceptedTimeMs = if (nowMs > 1_700_000_000_000L) nowMs - 180_000L else 0L
        synchronized(processedOtpIds) {
            processedOtpIds.addAll(loadPersistedProcessedOtpIds(appCtx))
        }
        OtpManager.publishLiveStatus(cleanTarget, "OTP (${provider.shortLabel}): Waiting...")

        otpPollingJob = engineScope.launch {
            val orderedSet = LinkedHashSet<String>()
            val preferredClean = basePath.trim().trimEnd('/')
            if (preferredClean.isNotEmpty()) {
                orderedSet.add(preferredClean)
            }
            val defaultClean = when (provider) {
                com.example.data.NumberApiProvider.STEX -> Z.STEX_BASE_URL.trim().trimEnd('/')
                com.example.data.NumberApiProvider.MK_NETWORK -> Z.MK_BASE_URL.trim().trimEnd('/')
                com.example.data.NumberApiProvider.SL_VIRTUAL -> Z.SL_BASE_URL.trim().trimEnd('/')
                com.example.data.NumberApiProvider.ARZEN_SMS -> Z.ARZEN_BASE_URL.trim().trimEnd('/')
            }
            if (defaultClean.isNotEmpty()) {
                orderedSet.add(defaultClean)
            }

            val activeUrls = orderedSet.toMutableList()
            var urlIndex = 0
            val waitIntervalMs = when {
                provider == com.example.data.NumberApiProvider.ARZEN_SMS && requestId > 0L -> 400L
                provider == com.example.data.NumberApiProvider.STEX -> 2500L
                else -> 3000L
            }

            while (isActive && otpPollingToken.get() == myToken && activeUrls.isNotEmpty()) {
                val targetUrl = activeUrls[urlIndex % activeUrls.size]
                val excludedSnapshot = synchronized(processedOtpIds) { processedOtpIds.toSet() }
                val step = RcApiClient.pollOtpOnce(
                    baseUrl = targetUrl,
                    apiKey = cleanKey,
                    cleanTarget = cleanTarget,
                    excludedOtpIds = excludedSnapshot,
                    minAcceptedTimeMs = minAcceptedTimeMs,
                    provider = provider,
                    requestId = requestId,
                    rentalId = rentalId
                ) { conn ->
                    activeOtpConn = conn
                }
                activeOtpConn = null

                if (otpPollingToken.get() != myToken) break

                when (step) {
                    is OtpPollStep.Received -> {
                        val otpId = step.otpId.ifEmpty { "${cleanTarget}${step.timeMs}" }
                        val alreadyProcessed = synchronized(processedOtpIds) {
                            if (processedOtpIds.contains(otpId)) true
                            else {
                                processedOtpIds.add(otpId)
                                false
                            }
                        }
                        if (!alreadyProcessed) {
                            persistProcessedOtpId(appCtx, otpId)
                            OtpManager.updateOtp(appCtx, cleanTarget, step.otp, step.message)
                            com.example.data.UserWalletManager.recordOtpEarnedAsync(appCtx, provider, cleanTarget, rid)
                            OtpManager.setPendingAutoCopyOtp(appCtx, step.otp)
                            OtpManager.publishLiveStatus(
                                number = cleanTarget,
                                statusText = "OTP: ${step.otp}",
                                otpCode = step.otp,
                                message = step.message,
                                isReceived = true,
                                isFinished = true
                            )
                            FloatingOverlayManager.copyTextFromBackground(
                                context = appCtx,
                                label = "OTP_CODE",
                                value = step.otp,
                                showToastMsg = false
                            ) { copied ->
                                if (copied) {
                                    OtpManager.clearPendingAutoCopyOtp(appCtx, step.otp)
                                    android.widget.Toast.makeText(
                                        appCtx,
                                        "✅ OTP Auto-Copied: ${step.otp}",
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                }
                                showOtpNotification(appCtx, step.otp, step.message, autoCopied = copied)
                            }
                            stopOtpPolling()
                            break
                        }
                    }
                    is OtpPollStep.FatalError -> {
                        if (activeUrls.size > 1) {
                            activeUrls.removeAt(urlIndex % activeUrls.size)
                            if (urlIndex >= activeUrls.size) urlIndex = 0
                            continue
                        }
                        OtpManager.publishLiveStatus(cleanTarget, "OTP: ${step.message}", isFinished = true)
                        break
                    }
                    is OtpPollStep.Expired -> {
                        if (activeUrls.size > 1) {
                            activeUrls.removeAt(urlIndex % activeUrls.size)
                            if (urlIndex >= activeUrls.size) urlIndex = 0
                            continue
                        }
                        OtpManager.publishLiveStatus(cleanTarget, "OTP: ${step.message}", isFinished = true)
                        break
                    }
                    is OtpPollStep.Waiting -> delay(waitIntervalMs)
                    is OtpPollStep.RetryDelay -> {
                        urlIndex++
                        delay(waitIntervalMs)
                    }
                }
            }
        }
    }

    fun stopOtpPolling() {
        otpPollingToken.incrementAndGet()
        otpPollingJob?.cancel()
        otpPollingJob = null
        val connToClose = activeOtpConn
        activeOtpConn = null
        if (connToClose != null) {
            engineScope.launch {
                try { connToClose.disconnect() } catch (_: Exception) {}
            }
        }
    }

    fun startMailModOtpPolling(
        context: Context,
        email: String,
        pass: String,
        rToken: String,
        cId: String,
        dongVanApiKey: String
    ) {
        val appCtx = context.applicationContext
        stopMailModOtpPolling()
        val cleanEmail = email.trim()
        if (cleanEmail.isEmpty()) return

        ensureChannels(appCtx)
        val myToken = mailOtpToken.incrementAndGet()
        val dvApiKey = dongVanApiKey.ifEmpty { Z.DEFAULT_DONGVAN_API_KEY }
        OtpManager.publishLiveStatus(cleanEmail, "Mail: $cleanEmail")

        mailOtpJob = engineScope.launch {
            while (isActive && mailOtpToken.get() == myToken) {
                val code = try {
                    RcApiClient.fetchDongVanOtp(cleanEmail, pass, rToken, cId, dvApiKey)
                } catch (_: Exception) {
                    null
                }
                if (mailOtpToken.get() != myToken) break
                if (!code.isNullOrEmpty()) {
                    OtpManager.setPendingAutoCopyOtp(appCtx, code)
                    OtpManager.publishLiveStatus(
                        number = cleanEmail,
                        statusText = "Mail OTP: $code",
                        otpCode = code,
                        message = "Email: $cleanEmail",
                        isReceived = true,
                        isFinished = true
                    )
                    FloatingOverlayManager.copyTextFromBackground(
                        context = appCtx,
                        label = "MAIL_OTP",
                        value = code,
                        showToastMsg = false
                    ) { copied ->
                        if (copied) {
                            OtpManager.clearPendingAutoCopyOtp(appCtx, code)
                            android.widget.Toast.makeText(
                                appCtx,
                                "✅ Mail OTP Auto-Copied: $code",
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                        }
                        showOtpNotification(appCtx, code, "Email: $cleanEmail", autoCopied = copied)
                    }
                    stopMailModOtpPolling()
                    break
                }
                delay(4000L)
            }
        }
    }

    fun stopMailModOtpPolling() {
        mailOtpToken.incrementAndGet()
        mailOtpJob?.cancel()
        mailOtpJob = null
    }

    fun hasActivePolling(): Boolean {
        return otpPollingJob?.isActive == true || mailOtpJob?.isActive == true
    }

    fun showOtpNotification(
        context: Context,
        otpCode: String,
        message: String,
        autoCopied: Boolean = false
    ) {
        try {
            ensureChannels(context)
            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(CopyOtpReceiver.EXTRA_OTP_CODE, otpCode)
            }
            val openPending = PendingIntent.getActivity(
                context,
                otpCode.hashCode(),
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val canUseOverlayReceiver = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                android.provider.Settings.canDrawOverlays(context)
            val copyPending = if (canUseOverlayReceiver) {
                val copyIntent = Intent(context, CopyOtpReceiver::class.java).apply {
                    putExtra(CopyOtpReceiver.EXTRA_OTP_CODE, otpCode)
                }
                PendingIntent.getBroadcast(
                    context,
                    otpCode.hashCode() + 7,
                    copyIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            } else {
                val copyActIntent = Intent(context, com.example.CopyOtpActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION
                    putExtra(CopyOtpReceiver.EXTRA_OTP_CODE, otpCode)
                }
                PendingIntent.getActivity(
                    context,
                    otpCode.hashCode() + 7,
                    copyActIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            }

            val bodyText = if (autoCopied) {
                if (message.isNotEmpty()) "✅ Copied ($otpCode) • $message" else "✅ Auto-Copied OTP: $otpCode"
            } else {
                message.ifEmpty { "Tap Copy OTP to copy: $otpCode" }
            }

            val notification = NotificationCompat.Builder(context, OTP_CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(if (autoCopied) "✅ OTP Copied: $otpCode" else "OTP Received: $otpCode")
                .setContentText(bodyText)
                .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setAutoCancel(true)
                .setContentIntent(openPending)
                .addAction(android.R.drawable.ic_menu_edit, "Copy OTP", copyPending)
                .build()

            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            manager?.notify(2000 + (otpCode.hashCode() and 0xFFFF), notification)
        } catch (_: Exception) {}
    }

    fun showAutoPpCompletedNotification(context: Context, message: String) {
        try {
            ensureChannels(context)
            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val openPending = PendingIntent.getActivity(
                context,
                7701,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val notification = NotificationCompat.Builder(context, NOTICES_CHANNEL_ID)
                .setSmallIcon(android.R.drawable.stat_sys_upload_done)
                .setContentTitle("✅ Auto PP Uploaded")
                .setContentText(message)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(openPending)
                .build()
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            manager?.notify(7701, notification)
        } catch (_: Exception) {}
    }
}
