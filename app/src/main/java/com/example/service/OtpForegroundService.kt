package com.example

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.example.data.Z
import com.example.service.BackgroundPollingEngine
import com.example.service.FloatingOverlayManager

class OtpForegroundService : Service() {

    private var wakeLock: PowerManager.WakeLock? = null
    private val serviceHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var floatingOverlayManager: FloatingOverlayManager? = null
    private val wakeLockRenewer = object : Runnable {
        override fun run() {
            refreshWakeLock()
            serviceHandler.postDelayed(this, 20 * 60 * 1000L)
        }
    }
    @Volatile
    private var currentStatusText: String = "Live OTP & Automation monitor running"

    override fun onCreate() {
        super.onCreate()
        val appCtx = applicationContext
        Thread {
            com.example.data.IntegrityGuard.verifyOrCrash(appCtx)
        }.start()
        floatingOverlayManager = FloatingOverlayManager(this).apply {
            setAppInForeground(appInForegroundFlag)
        }
        createServiceChannel()
        BackgroundPollingEngine.ensureChannels(this)
        BackgroundPollingEngine.ensureNoticesPolling(this)
        refreshWakeLock()
        serviceHandler.removeCallbacks(wakeLockRenewer)
        serviceHandler.postDelayed(wakeLockRenewer, 20 * 60 * 1000L)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        BackgroundPollingEngine.ensureNoticesPolling(this)
        refreshWakeLock()

        if (intent?.hasExtra(EXTRA_APP_IN_FOREGROUND) == true) {
            appInForegroundFlag = intent.getBooleanExtra(EXTRA_APP_IN_FOREGROUND, true)
            floatingOverlayManager?.setAppInForeground(appInForegroundFlag)
        } else if (intent?.action == ACTION_SYNC_BUBBLES) {
            floatingOverlayManager?.setAppInForeground(appInForegroundFlag)
            floatingOverlayManager?.syncOverlays()
        } else if (intent?.action == ACTION_PHONE_LOCK_OVERLAY) {
            val show = intent.getBooleanExtra("show", false)
            if (show) {
                val left = intent.getIntExtra("left", 0)
                val top = intent.getIntExtra("top", 0)
                val width = intent.getIntExtra("width", 0)
                val height = intent.getIntExtra("height", 0)
                floatingOverlayManager?.showPhoneLockOverlay(left, top, width, height)
            } else {
                floatingOverlayManager?.dismissPhoneLockOverlay()
            }
        }

        val newStatus = intent?.getStringExtra(EXTRA_SERVICE_STATUS)?.trim()
        if (!newStatus.isNullOrEmpty()) {
            currentStatusText = newStatus
        }

        val tapIntent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            tapIntent,
            PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle("${Z.APP_TITLE} Active")
            .setContentText(currentStatusText)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(pendingIntent)
            .build()

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (_: Throwable) {
            try {
                startForeground(NOTIFICATION_ID, notification)
            } catch (_: Throwable) {}
        }
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        BackgroundPollingEngine.ensureNoticesPolling(this)
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        floatingOverlayManager?.destroyAll()
        floatingOverlayManager = null
        serviceHandler.removeCallbacks(wakeLockRenewer)
        releaseWakeLock()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun refreshWakeLock() {
        try {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            if (wakeLock == null) {
                wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "${packageName}:RcBgSyncWakeLock").apply {
                    setReferenceCounted(false)
                }
            }
            wakeLock?.let { wl ->
                wl.acquire(30 * 60 * 1000L)
            }
        } catch (_: Throwable) {}
    }

    private fun releaseWakeLock() {
        try {
            wakeLock?.let { wl ->
                if (wl.isHeld) wl.release()
            }
        } catch (_: Throwable) {}
    }

    private fun createServiceChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "RC Background Service",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    companion object {
        private const val CHANNEL_ID = "rc_bg_service_channel"
        private const val NOTIFICATION_ID = 1001
        const val EXTRA_SERVICE_STATUS = "extra_service_status"
        const val EXTRA_APP_IN_FOREGROUND = "extra_app_in_foreground"
        const val ACTION_SYNC_BUBBLES = "com.example.action.SYNC_BUBBLES"
        const val ACTION_PHONE_LOCK_OVERLAY = "com.example.action.PHONE_LOCK_OVERLAY"

        interface BubbleNumberHandler {
            fun requestNumberFromFloatingBubble(onFinished: (String?) -> Unit)
            fun cancelBubbleNumberRequests()
        }

        @Volatile
        private var appInForegroundFlag: Boolean = true

        @Volatile
        private var bubbleNumberHandler: BubbleNumberHandler? = null

        fun registerBubbleNumberHandler(handler: BubbleNumberHandler) {
            bubbleNumberHandler = handler
        }

        fun unregisterBubbleNumberHandler(handler: BubbleNumberHandler) {
            if (bubbleNumberHandler === handler) {
                bubbleNumberHandler = null
            }
        }

        fun hasBubbleNumberHandler(): Boolean = bubbleNumberHandler != null

        fun requestNumberViaHandler(onFinished: (String?) -> Unit): Boolean {
            val handler = bubbleNumberHandler ?: return false
            handler.requestNumberFromFloatingBubble(onFinished)
            return true
        }

        fun cancelBubbleNumberRequests() {
            bubbleNumberHandler?.cancelBubbleNumberRequests()
        }

        private fun safeStartService(context: Context, intent: Intent, allowForegroundStart: Boolean = appInForegroundFlag) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && allowForegroundStart) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (_: Throwable) {}
        }

        fun ensureRunning(context: Context, statusText: String? = null) {
            val intent = Intent(context, OtpForegroundService::class.java).apply {
                if (!statusText.isNullOrBlank()) {
                    putExtra(EXTRA_SERVICE_STATUS, statusText)
                }
            }
            safeStartService(context, intent, allowForegroundStart = appInForegroundFlag)
        }

        fun setAppInForeground(context: Context, inForeground: Boolean) {
            appInForegroundFlag = inForeground
            val intent = Intent(context, OtpForegroundService::class.java).apply {
                action = ACTION_SYNC_BUBBLES
                putExtra(EXTRA_APP_IN_FOREGROUND, inForeground)
            }
            safeStartService(context, intent, allowForegroundStart = inForeground)
        }

        fun syncBubbles(context: Context) {
            val intent = Intent(context, OtpForegroundService::class.java).apply {
                action = ACTION_SYNC_BUBBLES
            }
            safeStartService(context, intent, allowForegroundStart = appInForegroundFlag)
        }

        fun showPhoneLockOverlay(context: Context, left: Int, top: Int, width: Int, height: Int) {
            val intent = Intent(context, OtpForegroundService::class.java).apply {
                action = ACTION_PHONE_LOCK_OVERLAY
                putExtra("show", true)
                putExtra("left", left)
                putExtra("top", top)
                putExtra("width", width)
                putExtra("height", height)
            }
            safeStartService(context, intent, allowForegroundStart = appInForegroundFlag)
        }

        fun hidePhoneLockOverlay(context: Context) {
            val intent = Intent(context, OtpForegroundService::class.java).apply {
                action = ACTION_PHONE_LOCK_OVERLAY
                putExtra("show", false)
            }
            safeStartService(context, intent, allowForegroundStart = appInForegroundFlag)
        }
    }
}
