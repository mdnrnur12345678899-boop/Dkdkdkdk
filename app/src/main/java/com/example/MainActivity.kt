package com.example

import android.Manifest
import android.annotation.SuppressLint
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.SystemClock
import android.provider.MediaStore
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.annotation.Keep
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.VpnLock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AgentLockManager
import com.example.data.AppProxyEngine
import com.example.data.CheckerProfileManager
import com.example.data.DeviceIdentityManager
import com.example.data.IntegrityGuard
import com.example.data.LinkGuard
import com.example.data.NoticeItem
import com.example.data.NoticeManager
import com.example.data.OtpManager
import com.example.data.RcAuthGateScreen
import com.example.data.Z
import com.example.data.authStateFlow
import com.example.data.copyToClipboard
import com.example.data.normalizeLimitedFacebookUrl
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.example.service.BackgroundPollingEngine
import com.example.ui.components.AppUpdatePromptDialog
import com.example.ui.components.BackgroundActiveWebView
import com.example.ui.components.ControlPanel
import com.example.ui.components.HalfScreenSheetEditor
import com.example.ui.components.RcDialogsHost
import com.example.ui.components.RcDrawerContent
import com.example.ui.components.WalletStartupAuthScreen
import kotlin.math.roundToInt
import com.example.ui.theme.LocalRcPalette
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.ActiveDialog
import com.example.viewmodel.MainViewModel
import com.example.viewmodel.WebCommand
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.File

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()
    private var fileUploadCallback: ValueCallback<Array<Uri>>? = null
    private var pendingCsvExportData: String? = null

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { _ -> }

    private val vpnPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            viewModel.onVpnPermissionResult(result.resultCode == RESULT_OK)
        }

    fun launchVpnPermission(intent: Intent) {
        try {
            vpnPermissionLauncher.launch(intent)
        } catch (_: Throwable) {}
    }

    private val photoPickerLauncher =
        registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            val results = if (uri != null) arrayOf(uri) else null
            fileUploadCallback?.onReceiveValue(results)
            fileUploadCallback = null
        }

    private val customPpFolderPickerLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { treeUri ->
            if (treeUri != null) {
                try {
                    contentResolver.takePersistableUriPermission(
                        treeUri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                } catch (_: SecurityException) {}
                viewModel.onCustomPpFolderSelected(treeUri.toString())
            }
        }

    private val createCsvLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
            val data = pendingCsvExportData
            pendingCsvExportData = null
            if (uri != null && data != null) {
                try {
                    contentResolver.openOutputStream(uri)?.use { os ->
                        os.write(data.toByteArray())
                    }
                    Toast.makeText(this, "🎉 CSV ডাউনলোড সফল!", Toast.LENGTH_LONG).show()
                } catch (e: Exception) {
                    Toast.makeText(this, "❌ ডাউনলোড ব্যর্থ: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        val bootSp = getSharedPreferences("rc_boot_prefs", Context.MODE_PRIVATE)
        val isDark = if (bootSp.contains("is_dark_theme_v1")) {
            bootSp.getBoolean("is_dark_theme_v1", false)
        } else {
            val sp = getSharedPreferences("FBToolSecretStore", Context.MODE_PRIVATE)
            val dark = sp.getBoolean("is_dark_theme_v1", false)
            bootSp.edit().putBoolean("is_dark_theme_v1", dark).apply()
            dark
        }
        super.onCreate(savedInstanceState)
        try {
            IntegrityGuard.verifyQuickOrCrash(this)
        } catch (_: Throwable) {
            android.os.Process.killProcess(android.os.Process.myPid())
            Runtime.getRuntime().halt(1)
        }
        val initialDark = isDark
        enableEdgeToEdge(
            statusBarStyle = if (initialDark) {
                SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
            } else {
                SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
            },
            navigationBarStyle = if (initialDark) {
                SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
            } else {
                SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
            }
        )
        handleIntentAction(intent)

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle(minActiveState = Lifecycle.State.CREATED)
            val otpHistory by OtpManager.records.collectAsStateWithLifecycle()
            val notices by NoticeManager.notices.collectAsStateWithLifecycle()
            val unreadNoticeCount by NoticeManager.unreadCount.collectAsStateWithLifecycle()
            val noticeError by NoticeManager.errorStatus.collectAsStateWithLifecycle()
            val agentLockConfig = remember { AgentLockManager.getConfig(this@MainActivity) }

            var lastBarDark by remember { mutableStateOf(initialDark) }
            LaunchedEffect(state.isDarkTheme) {
                if (state.isDarkTheme != lastBarDark) {
                    lastBarDark = state.isDarkTheme
                    val controller = WindowCompat.getInsetsController(window, window.decorView)
                    controller.isAppearanceLightStatusBars = !state.isDarkTheme
                    controller.isAppearanceLightNavigationBars = !state.isDarkTheme
                }
            }

            LaunchedEffect(agentLockConfig.agentId, agentLockConfig.adminUid) {
                viewModel.startAgentLockObserver(agentLockConfig.agentId, agentLockConfig.adminUid)
            }
            DisposableEffect(agentLockConfig.agentId, agentLockConfig.adminUid) {
                onDispose {
                    viewModel.stopAgentLockObserver()
                }
            }

            MyApplicationTheme(darkTheme = state.isDarkTheme) {
                RcCreateFbApp(
                    viewModel = viewModel,
                    state = state,
                    otpHistory = otpHistory,
                    notices = notices,
                    unreadNoticeCount = unreadNoticeCount,
                    noticeError = noticeError,
                    onRequestFileChooser = { callback ->
                        fileUploadCallback?.onReceiveValue(null)
                        fileUploadCallback = callback
                        try {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                            true
                        } catch (_: Exception) {
                            false
                        }
                    },
                    onExportCsv = { csvData ->
                        exportCsvSafely(csvData)
                    },
                    onPickCustomPpFolder = {
                        try {
                            customPpFolderPickerLauncher.launch(null)
                        } catch (_: Exception) {
                            viewModel.showToast("❌ ফাইল ম্যানেজার খোলা যায়নি!")
                        }
                    }
                )
            }
        }

        window.decorView.post {
            requestPostNotificationsIfNeeded()
        }
        window.decorView.postDelayed({
            if (!isFinishing && !isDestroyed) {
                startOtpBackgroundService()
            }
        }, 400L)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntentAction(intent)
    }

    override fun onStart() {
        super.onStart()
        OtpForegroundService.setAppInForeground(this, true)
    }

    override fun onResume() {
        super.onResume()
        OtpForegroundService.setAppInForeground(this, true)
        viewModel.syncFromPrefs()
        viewModel.refreshAppStatus()
        val cur = viewModel.uiState.value
        if (cur.isAgentLocked && cur.agentId.isNotBlank()) {
            viewModel.ensureWalletObservers(cur.agentId, forceRefresh = true)
        }
        window.decorView.postDelayed({
            if (!isFinishing && !isDestroyed) {
                startOtpBackgroundService()
                tryAutoCopyPendingOtp(delayRetryOnNoFocus = true)
            }
        }, 120L)
    }

    override fun onStop() {
        super.onStop()
        OtpForegroundService.setAppInForeground(this, false)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            tryAutoCopyPendingOtp(delayRetryOnNoFocus = false)
        }
    }

    private fun handleIntentAction(intent: Intent?) {
        if (intent?.getBooleanExtra(BackgroundPollingEngine.EXTRA_OPEN_NOTICES, false) == true) {
            intent.removeExtra(BackgroundPollingEngine.EXTRA_OPEN_NOTICES)
            viewModel.openNoticesDialogFromNotification()
        }
        val tappedOtp = intent?.getStringExtra(CopyOtpReceiver.EXTRA_OTP_CODE)?.trim()
        if (!tappedOtp.isNullOrEmpty()) {
            intent.removeExtra(CopyOtpReceiver.EXTRA_OTP_CODE)
            window.decorView.post {
                val copied = copyToClipboard(this, "OTP_CODE", tappedOtp, showToast = false)
                if (copied) {
                    OtpManager.clearPendingAutoCopyOtp(this, tappedOtp)
                    Toast.makeText(this, "✅ OTP Copied: $tappedOtp", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun tryAutoCopyPendingOtp(delayRetryOnNoFocus: Boolean = true) {
        val pendingOtp = OtpManager.peekPendingAutoCopyOtp(this) ?: return
        if (!OtpManager.shouldCopyOtp(this, pendingOtp)) {
            OtpManager.clearPendingAutoCopyOtp(this, pendingOtp)
            return
        }
        val copied = copyToClipboard(this, "OTP_CODE", pendingOtp, showToast = false)
        if (copied) {
            OtpManager.clearPendingAutoCopyOtp(this, pendingOtp)
            Toast.makeText(this, "✅ OTP Auto-Copied: $pendingOtp", Toast.LENGTH_SHORT).show()
        } else if (delayRetryOnNoFocus) {
            window.decorView.postDelayed({
                tryAutoCopyPendingOtp(delayRetryOnNoFocus = false)
            }, 180L)
        }
    }

    private fun requestPostNotificationsIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                try {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } catch (_: Exception) {}
            }
        }
    }

    private fun startOtpBackgroundService() {
        OtpForegroundService.ensureRunning(this)
    }

    private fun exportCsvSafely(csvData: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val resolver = contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, "RC_ACCOUNTS_${System.currentTimeMillis()}.csv")
                    put(MediaStore.MediaColumns.MIME_TYPE, "text/csv")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/RCFILE")
                }
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { it.write(csvData.toByteArray()) }
                    Toast.makeText(
                        this,
                        "🎉 ডাউনলোড সফল!\nপাথ: Downloads/RCFILE/",
                        Toast.LENGTH_LONG
                    ).show()
                    return
                }
            } catch (_: Exception) {}
        }
        pendingCsvExportData = csvData
        createCsvLauncher.launch("RC_ACCOUNTS.csv")
    }
}

private fun applyFacebookLocaleCookies(locale: String, flushAsync: Boolean = true) {
    try {
        val cm = CookieManager.getInstance()
        cm.setAcceptCookie(true)
        val cookieVal = "locale=$locale; path=/; domain=${Z.FB_COOKIE_DOMAIN}"
        cm.setCookie(Z.FACEBOOK_ROOT_URL, cookieVal)
        cm.setCookie(Z.FACEBOOK_MOBILE_URL, cookieVal)
        cm.setCookie(Z.FACEBOOK_LIMITED_ROOT_URL, cookieVal)
        if (flushAsync) {
            Thread {
                try {
                    CookieManager.getInstance().flush()
                } catch (_: Throwable) {}
            }.start()
        } else {
            cm.flush()
        }
    } catch (_: Throwable) {}
}

private fun readMergedFacebookCookies(): String? {
    return try {
        val cm = CookieManager.getInstance()
        val merged = LinkedHashMap<String, String>()
        listOf(Z.FACEBOOK_ROOT_URL, Z.FACEBOOK_MOBILE_URL, Z.FACEBOOK_LIMITED_ROOT_URL).forEach { url ->
            val raw = cm.getCookie(url)
            if (!raw.isNullOrBlank()) {
                raw.split(";").forEach { part ->
                    val trimmed = part.trim()
                    val eq = trimmed.indexOf('=')
                    if (eq > 0) {
                        val key = trimmed.substring(0, eq).trim()
                        val value = trimmed.substring(eq + 1).trim()
                        if (key.isNotEmpty() && (!merged.containsKey(key) || value.isNotEmpty())) {
                            merged[key] = "$key=$value"
                        }
                    }
                }
            }
        }
        if (merged.isEmpty()) null else merged.values.joinToString("; ")
    } catch (_: Throwable) {
        null
    }
}

private fun handleSpecialUrlOverride(
    view: WebView?,
    rawUrl: String?,
    fallbackDefaultUrl: String,
    forceLimited: Boolean = false,
    locale: String = "en_US"
): Boolean {
    if (rawUrl.isNullOrBlank()) return false
    val lower = rawUrl.trim().lowercase()
    if (lower.startsWith("http://") ||
        lower.startsWith("https://") ||
        lower.startsWith("about:") ||
        lower.startsWith("blob:") ||
        lower.startsWith("data:") ||
        lower.startsWith("javascript:")
    ) {
        return false
    }
    if (lower.startsWith("intent://")) {
        var resolvedFallback: String? = null
        try {
            val parsed = Intent.parseUri(rawUrl, Intent.URI_INTENT_SCHEME)
            val fbUrl = parsed.getStringExtra("browser_fallback_url")
            if (!fbUrl.isNullOrBlank() &&
                (fbUrl.startsWith("https://", ignoreCase = true) ||
                 fbUrl.startsWith("http://", ignoreCase = true))
            ) {
                resolvedFallback = if (forceLimited) {
                    normalizeLimitedFacebookUrl(fbUrl, locale) ?: fbUrl
                } else {
                    fbUrl
                }
            }
        } catch (_: Throwable) {}

        if (resolvedFallback != null) {
            view?.loadUrl(resolvedFallback)
        } else {
            val current = view?.url.orEmpty()
            if (current.isBlank() || current == "about:blank") {
                val qpUrl = try { Uri.parse(rawUrl).getQueryParameter("url") } catch (_: Throwable) { null }
                val cleanQp = qpUrl?.trim().orEmpty()
                val rawTarget = when {
                    cleanQp.equals("www.facebook.com", ignoreCase = true) ||
                        cleanQp.equals("facebook.com", ignoreCase = true) ||
                        cleanQp.isBlank() -> fallbackDefaultUrl
                    cleanQp.startsWith("https://", ignoreCase = true) ||
                        cleanQp.startsWith("http://", ignoreCase = true) -> cleanQp
                    cleanQp.contains(".") -> "https://$cleanQp"
                    else -> fallbackDefaultUrl
                }
                val target = if (forceLimited) {
                    normalizeLimitedFacebookUrl(rawTarget, locale) ?: rawTarget
                } else {
                    rawTarget
                }
                view?.loadUrl(target)
            }
        }
        return true
    }
    // Block fb://, fb-messenger://, market://, etc. so WebView never renders ERR_UNKNOWN_URL_SCHEME
    return true
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun RcCreateFbApp(
    viewModel: MainViewModel,
    state: com.example.viewmodel.MainUiState,
    otpHistory: List<com.example.data.OtpRecord>,
    notices: List<NoticeItem>,
    unreadNoticeCount: Int,
    noticeError: String,
    onRequestFileChooser: (ValueCallback<Array<Uri>>?) -> Boolean,
    onExportCsv: (String) -> Unit,
    onPickCustomPpFolder: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalRcPalette.current
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    var mainWebView by remember { mutableStateOf<BackgroundActiveWebView?>(null) }
    val bgWebViews = remember { arrayOf<BackgroundActiveWebView?>(null, null, null) }
    var autoPpWebView by remember { mutableStateOf<BackgroundActiveWebView?>(null) }
    var mountMainWebView by remember { mutableStateOf(true) }
    var mountDrawerContent by remember { mutableStateOf(false) }
    var mountAutoPpWebView by remember { mutableStateOf(false) }
    var mountBgSlot0 by remember { mutableStateOf(false) }
    var mountBgSlot1 by remember { mutableStateOf(false) }
    var mountBgSlot2 by remember { mutableStateOf(false) }
    var mainWebViewGen by remember { mutableIntStateOf(0) }
    var bgWebView0Gen by remember { mutableIntStateOf(0) }
    var bgWebView1Gen by remember { mutableIntStateOf(0) }
    var bgWebView2Gen by remember { mutableIntStateOf(0) }
    var autoPpWebViewGen by remember { mutableIntStateOf(0) }
    var mainCrashCount by remember { mutableIntStateOf(0) }
    var autoPpCrashCount by remember { mutableIntStateOf(0) }
    val bgCrashCounts = remember { intArrayOf(0, 0, 0) }
    var lastMainUrl by remember { mutableStateOf<String?>(null) }
    var pendingMainUrl by remember { mutableStateOf<String?>(null) }
    val pendingBgUrls = remember { arrayOf<String?>(null, null, null) }
    val bgSlotCmdTokens = remember { longArrayOf(0L, 0L, 0L) }
    val bgSlotFormReady = remember { booleanArrayOf(false, false, false) }
    var pendingAutoPpUrl by remember { mutableStateOf<String?>(null) }
    var autoPpActiveLoadUrl by remember { mutableStateOf<String?>(null) }
    var isAppInBackground by remember { mutableStateOf(false) }
    val lifecycleOwner = LocalLifecycleOwner.current

    fun deleteDefaultMainChromiumData(ctx: Context) {
        try {
            val dataDir = ctx.dataDir ?: ctx.filesDir.parentFile ?: return
            val defaultWebDir = File(dataDir, "app_webview/Default")
            if (defaultWebDir.exists()) {
                listOf("Local Storage", "Session Storage", "IndexedDB", "Service Worker", "Cookies", "Cookies-journal").forEach { sub ->
                    try { File(defaultWebDir, sub).deleteRecursively() } catch (_: Throwable) {}
                }
            }
            val webCacheDir = File(ctx.cacheDir, "WebView")
            if (webCacheDir.exists()) {
                try { webCacheDir.deleteRecursively() } catch (_: Throwable) {}
            }
            val chromiumCacheDir = File(ctx.cacheDir, "org.chromium.android_webview")
            if (chromiumCacheDir.exists()) {
                try { chromiumCacheDir.deleteRecursively() } catch (_: Throwable) {}
            }
        } catch (_: Throwable) {}
    }

    fun wakeAllActiveAutomations(uiState: com.example.viewmodel.MainUiState) {
        mainWebView?.wakeForBackground()
        if (uiState.isFbAutomationFlowActive) {
            mainWebView?.evaluateJavascript("if(window.fbAutoPulse){window.fbAutoPulse();}", null)
        }
        if (uiState.isTwoFaTabOpen) {
            mainWebView?.evaluateJavascript("if(window.twoFaPulse){window.twoFaPulse();}", null)
        }
        if (uiState.isAutoPpTabOpen) {
            autoPpWebView?.apply {
                wakeForBackground()
                evaluateJavascript("if(window.autoPpPulse){window.autoPpPulse();}", null)
            }
        }
        if (uiState.isVerifyingNumber) {
            for (slot in 0..2) {
                bgWebViews[slot]?.apply {
                    wakeForBackground()
                    evaluateJavascript("if(window.bgCheckPulse){window.bgCheckPulse();}", null)
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        androidx.compose.runtime.withFrameNanos { }
        try { (context as? ComponentActivity)?.reportFullyDrawn() } catch (_: Throwable) {}
        mountDrawerContent = true
    }

    LaunchedEffect(state.isCheckEnabled) {
        if (!state.isCheckEnabled) {
            mountBgSlot0 = false
            mountBgSlot1 = false
            mountBgSlot2 = false
        }
    }

    // Attempt Activity-context OTP clipboard copy immediately when a new OTP arrives in foreground
    LaunchedEffect(context) {
        var lastSeq = 0L
        OtpManager.liveStatus.collect { live ->
            if (live != null && live.eventSeq > lastSeq && live.isReceived && live.otpCode.isNotEmpty()) {
                lastSeq = live.eventSeq
                (context as? MainActivity)?.tryAutoCopyPendingOtp(delayRetryOnNoFocus = true)
            } else if (live != null && live.eventSeq > lastSeq) {
                lastSeq = live.eventSeq
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.vpnPermissionRequests.collect {
            val prepIntent = com.example.service.FbLiteVpnService.prepareIntent(context)
            if (prepIntent != null) {
                (context as? MainActivity)?.launchVpnPermission(prepIntent)
            } else {
                viewModel.onVpnPermissionResult(true)
            }
        }
    }

    // Continuous background keeper loop so WebView timers & JS automations stay active when minimized
    LaunchedEffect(isAppInBackground) {
        if (isAppInBackground) {
            BackgroundPollingEngine.ensureNoticesPolling(context)
            OtpForegroundService.ensureRunning(context)
            while (isActive && isAppInBackground) {
                val snapshot = viewModel.uiState.value
                val hasActiveWork = snapshot.isFbAutomationFlowActive ||
                    snapshot.isTwoFaTabOpen ||
                    snapshot.isAutoPpTabOpen ||
                    snapshot.isVerifyingNumber ||
                    snapshot.isAllocatingNumber ||
                    BackgroundPollingEngine.hasActivePolling() ||
                    AppProxyEngine.runtimeState.value.isConnected
                if (hasActiveWork) {
                    wakeAllActiveAutomations(snapshot)
                } else {
                    mainWebView?.wakeForBackground()
                }
                delay(450L)
            }
        }
    }

    LaunchedEffect(mainWebView, state.isDarkTheme) {
        val surfaceBg = if (state.isDarkTheme) {
            0xFF0D0F14.toInt()
        } else {
            0xFFF1F5F9.toInt()
        }
        mainWebView?.setBackgroundColor(surfaceBg)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    isAppInBackground = false
                    wakeAllActiveAutomations(viewModel.uiState.value)
                }
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    isAppInBackground = true
                    val snapshot = viewModel.uiState.value
                    wakeAllActiveAutomations(snapshot)
                    OtpForegroundService.ensureRunning(context)
                    val handler = android.os.Handler(android.os.Looper.getMainLooper())
                    handler.postDelayed({
                        wakeAllActiveAutomations(viewModel.uiState.value)
                    }, 140L)
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    BackHandler(
        enabled = drawerState.isOpen ||
            state.activeDialog == ActiveDialog.SheetEditor ||
            (mainWebView?.canGoBack() == true)
    ) {
        when {
            drawerState.isOpen -> scope.launch { drawerState.close() }
            state.activeDialog == ActiveDialog.SheetEditor -> viewModel.dismissDialog()
            mainWebView?.canGoBack() == true -> mainWebView?.goBack()
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.webCommands.collect { cmd ->
            when (cmd) {
                is WebCommand.LoadMainUrl -> {
                    mainCrashCount = 0
                    val liveState = viewModel.uiState.value
                    val resolvedUrl = if (liveState.isFbAutomationFlowActive) {
                        normalizeLimitedFacebookUrl(cmd.url, liveState.fbLocale) ?: cmd.url
                    } else {
                        cmd.url
                    }
                    val wv = mainWebView
                    if (wv != null && mountMainWebView) {
                        pendingMainUrl = null
                        if (isAppInBackground) {
                            wv.wakeForBackground()
                        }
                        wv.loadUrl(resolvedUrl)
                    } else {
                        pendingMainUrl = resolvedUrl
                        mountMainWebView = true
                    }
                }
                WebCommand.ReloadMain -> {
                    mainCrashCount = 0
                    val wv = mainWebView
                    if (wv != null && mountMainWebView) {
                        wv.reload()
                        viewModel.showToast("Refreshed")
                    } else {
                        mountMainWebView = true
                    }
                }
                WebCommand.GoBackMain -> {
                    val wv = mainWebView
                    if (wv != null && wv.canGoBack()) {
                        wv.goBack()
                    } else if (wv != null) {
                        wv.reload()
                    } else {
                        mainCrashCount = 0
                        mountMainWebView = true
                    }
                }
                is WebCommand.EvalMainJs -> mainWebView?.apply {
                    if (isAppInBackground) wakeForBackground()
                    evaluateJavascript(cmd.script, null)
                }
                is WebCommand.SetUserAgent -> {
                    mainWebView?.settings?.userAgentString = cmd.ua
                }
                is WebCommand.ApplyFbLocale -> {
                    applyFacebookLocaleCookies(cmd.locale, flushAsync = false)
                    if (cmd.reloadCurrent) {
                        val current = mainWebView?.url
                        val liveState = viewModel.uiState.value
                        if (liveState.isFbAutomationFlowActive || (current != null && current.contains(Z.FB_LIMITED_REG_PATH))) {
                            mainWebView?.loadUrl("${Z.FACEBOOK_REG_URL}locale=${cmd.locale}")
                        } else {
                            mainWebView?.reload()
                        }
                    }
                }
                is WebCommand.ClearSession -> {
                    for (slot in 0..2) {
                        ++bgSlotCmdTokens[slot]
                        bgSlotFormReady[slot] = false
                        pendingBgUrls[slot] = null
                        val bg = bgWebViews[slot]
                        bgWebViews[slot] = null
                        bg?.apply {
                            stopLoading()
                            clearCache(true)
                            clearFormData()
                            clearHistory()
                        }
                    }
                    mountBgSlot0 = false
                    mountBgSlot1 = false
                    mountBgSlot2 = false
                    pendingAutoPpUrl = null
                    autoPpActiveLoadUrl = null
                    val ap = autoPpWebView
                    autoPpWebView = null
                    ap?.apply {
                        stopLoading()
                        clearCache(true)
                        clearFormData()
                        clearHistory()
                    }
                    mountAutoPpWebView = false
                    mountMainWebView = false
                    val oldMain = mainWebView
                    mainWebView = null
                    oldMain?.apply {
                        stopLoading()
                        clearCache(true)
                        clearFormData()
                        clearHistory()
                    }
                    scope.launch {
                        try {
                            WebStorage.getInstance().deleteAllData()
                        } catch (_: Exception) {}
                        try {
                            val cm = CookieManager.getInstance()
                            cm.removeAllCookies(null)
                            cm.removeSessionCookies(null)
                            cm.flush()
                        } catch (_: Throwable) {}
                        withContext(Dispatchers.IO) {
                            deleteDefaultMainChromiumData(context)
                        }
                        val currentLocale = viewModel.uiState.value.fbLocale
                        applyFacebookLocaleCookies(currentLocale)
                        mainCrashCount = 0
                        val freshUrl = "${Z.FACEBOOK_MOBILE_URL}?locale=$currentLocale"
                        lastMainUrl = freshUrl
                        pendingMainUrl = freshUrl
                        mainWebViewGen++
                        mountMainWebView = true
                    }
                }
                is WebCommand.PrewarmBgSlot -> {
                    val idx = cmd.slotIndex.coerceIn(0, 2)
                    bgCrashCounts[idx] = 0
                    val token = ++bgSlotCmdTokens[idx]
                    bgSlotFormReady[idx] = false
                    pendingBgUrls[idx] = null
                    when (idx) {
                        0 -> mountBgSlot0 = true
                        1 -> mountBgSlot1 = true
                        else -> mountBgSlot2 = true
                    }
                    val target = bgWebViews[idx]
                    if (target != null) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            target.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_BOUND, false)
                        }
                        target.wakeForBackground()
                        CheckerProfileManager.clearBrowserSlotData(target, idx, clearDiskCache = false) {
                            if (bgSlotCmdTokens[idx] == token && bgWebViews[idx] === target) {
                                target.loadUrl(cmd.url)
                            }
                        }
                    } else {
                        pendingBgUrls[idx] = cmd.url
                    }
                }
                is WebCommand.ClearAndLoadBgCheck -> {
                    val idx = cmd.slotIndex.coerceIn(0, 2)
                    bgCrashCounts[idx] = 0
                    val token = ++bgSlotCmdTokens[idx]
                    when (idx) {
                        0 -> mountBgSlot0 = true
                        1 -> mountBgSlot1 = true
                        else -> mountBgSlot2 = true
                    }
                    val target = bgWebViews[idx]
                    if (target != null) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            target.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_BOUND, false)
                        }
                        target.wakeForBackground()
                        pendingBgUrls[idx] = null
                        if (!cmd.clearCache && bgSlotFormReady[idx]) {
                            // Standby identify form is already clean & loaded -> submit immediately (0ms load)
                            bgSlotFormReady[idx] = false
                            viewModel.onBgSlotPrewarmedReady(idx)
                        } else {
                            bgSlotFormReady[idx] = false
                            CheckerProfileManager.clearBrowserSlotData(target, idx, clearDiskCache = cmd.clearCache) {
                                if (bgSlotCmdTokens[idx] == token && bgWebViews[idx] === target) {
                                    target.loadUrl(cmd.url)
                                }
                            }
                        }
                    } else {
                        bgSlotFormReady[idx] = false
                        pendingBgUrls[idx] = cmd.url
                    }
                }
                is WebCommand.EvalBgJs -> {
                    val idx = cmd.slotIndex.coerceIn(0, 2)
                    bgWebViews[idx]?.apply {
                        if (isAppInBackground) wakeForBackground()
                        evaluateJavascript(cmd.script, null)
                    }
                }
                is WebCommand.StopBgCheck -> {
                    val idx = cmd.slotIndex.coerceIn(0, 2)
                    val token = ++bgSlotCmdTokens[idx]
                    bgSlotFormReady[idx] = false
                    pendingBgUrls[idx] = null
                    val target = bgWebViews[idx]
                    if (target != null) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            target.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_WAIVED, true)
                        }
                        CheckerProfileManager.clearBrowserSlotData(target, idx, clearDiskCache = false) {
                            if (bgSlotCmdTokens[idx] == token && bgWebViews[idx] === target) {
                                target.loadUrl("about:blank")
                            }
                        }
                    }
                }
                WebCommand.StopAllBgChecks -> {
                    for (slot in 0..2) {
                        ++bgSlotCmdTokens[slot]
                        bgSlotFormReady[slot] = false
                        pendingBgUrls[slot] = null
                        val bg = bgWebViews[slot]
                        bgWebViews[slot] = null
                        bg?.let { wv ->
                            try { wv.stopLoading() } catch (_: Throwable) {}
                            CheckerProfileManager.clearBrowserSlotData(wv, slot, clearDiskCache = false) { }
                        }
                    }
                    mountBgSlot0 = false
                    mountBgSlot1 = false
                    mountBgSlot2 = false
                }
                is WebCommand.OpenTwoFaTab -> {
                    mainCrashCount = 0
                    val wv = mainWebView
                    if (wv != null && mountMainWebView) {
                        pendingMainUrl = null
                        if (isAppInBackground) wv.wakeForBackground()
                        wv.loadUrl(cmd.url)
                    } else {
                        pendingMainUrl = cmd.url
                        mountMainWebView = true
                    }
                }
                is WebCommand.EvalTwoFaJs -> mainWebView?.apply {
                    if (isAppInBackground) wakeForBackground()
                    evaluateJavascript(cmd.script, null)
                }
                WebCommand.CloseTwoFaTab -> Unit
                is WebCommand.PreloadAutoPpTab -> {
                    autoPpCrashCount = 0
                    mountAutoPpWebView = true
                    val wv = autoPpWebView
                    if (wv != null) {
                        val cur = wv.url.orEmpty()
                        if ((cur.isBlank() || cur == "about:blank") && autoPpActiveLoadUrl != cmd.url) {
                            pendingAutoPpUrl = null
                            autoPpActiveLoadUrl = cmd.url
                            if (isAppInBackground) {
                                wv.wakeForBackground()
                            }
                            wv.loadUrl(cmd.url)
                        }
                    } else {
                        pendingAutoPpUrl = cmd.url
                    }
                }
                is WebCommand.OpenAutoPpTab -> {
                    autoPpCrashCount = 0
                    mountAutoPpWebView = true
                    val wv = autoPpWebView
                    if (wv != null) {
                        pendingAutoPpUrl = null
                        if (isAppInBackground) {
                            wv.wakeForBackground()
                        }
                        val cur = wv.url.orEmpty()
                        val alreadyOnFb = cur.isNotBlank() &&
                            cur != "about:blank" &&
                            cur.contains(Z.FB_DOMAIN) &&
                            !cur.contains("/login")
                        if (alreadyOnFb) {
                            viewModel.onAutoPpPageFinished(cur)
                        } else if (autoPpActiveLoadUrl == cmd.url) {
                            // Preload is still connecting/loading — let it continue without restarting
                        } else {
                            autoPpActiveLoadUrl = cmd.url
                            wv.stopLoading()
                            wv.loadUrl(cmd.url)
                        }
                    } else {
                        pendingAutoPpUrl = cmd.url
                    }
                }
                is WebCommand.EvalAutoPpJs -> {
                    autoPpWebView?.apply {
                        if (isAppInBackground) wakeForBackground()
                        evaluateJavascript(cmd.script, null)
                    }
                }
                is WebCommand.NativeTapAutoPp -> performNativeTap(autoPpWebView, cmd.xRatio, cmd.yRatio)
                WebCommand.CloseAutoPpTab -> {
                    pendingAutoPpUrl = null
                    autoPpActiveLoadUrl = null
                    val ap = autoPpWebView
                    autoPpWebView = null
                    ap?.stopLoading()
                    mountAutoPpWebView = false
                }
                is WebCommand.OpenUidCheckTab,
                is WebCommand.EvalUidCheckJs,
                WebCommand.CloseUidCheckTab -> Unit
                WebCommand.SyncCookiesForUid -> {
                    viewModel.checkCookiesForFirstUid(readMergedFacebookCookies())
                }
                is WebCommand.ExportCsv -> onExportCsv(cmd.csvData)
            }
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = drawerState.isOpen,
        drawerContent = {
            val isDrawerActive = drawerState.isOpen ||
                drawerState.currentValue != DrawerValue.Closed ||
                drawerState.targetValue != DrawerValue.Closed
            if (!mountDrawerContent && !isDrawerActive) {
                ModalDrawerSheet(
                    drawerContainerColor = palette.drawerBackground,
                    modifier = Modifier.width(304.dp)
                ) {
                    Box(modifier = Modifier.fillMaxSize())
                }
            } else {
                val proxyState = if (isDrawerActive) {
                    AppProxyEngine.runtimeState.collectAsStateWithLifecycle().value
                } else {
                    AppProxyEngine.runtimeState.value
                }
                RcDrawerContent(
                state = state,
                proxyState = proxyState,
                onSetApiKey = {
                    scope.launch { drawerState.close() }
                    viewModel.openDialog(ActiveDialog.RcApiKey)
                },
                onSelectApiProvider = { provider ->
                    viewModel.selectApiProvider(provider)
                },
                onOpenSpeed = {
                    scope.launch { drawerState.close() }
                    viewModel.openDialog(ActiveDialog.SpeedSelector)
                },
                onToggleCheck = {
                    viewModel.toggleCheckVerification()
                    scope.launch { drawerState.close() }
                },
                onOpenTelegram = {
                    val liveUrl = viewModel.uiState.value.telegramChannelUrl
                    if (liveUrl.isNotBlank()) {
                        LinkGuard.openChannelUrl(context, liveUrl)
                    }
                    scope.launch { drawerState.close() }
                },
                onOpenLoginCookie = {
                    scope.launch { drawerState.close() }
                    viewModel.openLoginCookieDialog()
                },
                onOpenProxySettings = {
                    scope.launch { drawerState.close() }
                    viewModel.openProxySettingsDialog()
                },
                onToggleProxy = {
                    viewModel.toggleAppProxyQuick()
                },
                onToggleAutoCountryProxy = { enabled ->
                    viewModel.toggleAutoCountryProxy(enabled)
                },
                onToggleAgreeProxy = { enabled ->
                    viewModel.toggleAgreeProxy(enabled)
                },
                onSelectSheetMode = { mode ->
                    viewModel.setSheetMode(mode)
                    scope.launch { drawerState.close() }
                },
                onOpenNamesManager = {
                    scope.launch { drawerState.close() }
                    viewModel.openDialog(ActiveDialog.NamesManager)
                },
                onOpenMailMod = {
                    scope.launch { drawerState.close() }
                    viewModel.openDialog(ActiveDialog.MailMod)
                },
                onOpenOtpHistory = {
                    scope.launch { drawerState.close() }
                    viewModel.openDialog(ActiveDialog.OtpHistory)
                },
                onClearSheet = {
                    scope.launch { drawerState.close() }
                    viewModel.openDialog(ActiveDialog.ConfirmClearSheet)
                },
                onOpenLanguagePicker = {
                    scope.launch { drawerState.close() }
                    viewModel.openDialog(ActiveDialog.LanguagePicker)
                },
                onOpenUserAgent = {
                    scope.launch { drawerState.close() }
                    viewModel.openUserAgentDialog()
                },
                onRotateDeviceId = {
                    scope.launch { drawerState.close() }
                    viewModel.rotateDeviceIdentityManually()
                },
                onToggleRealDevice = { enabled ->
                    viewModel.setUseRealDeviceIdentity(enabled)
                },
                onSelectCookieMode = { mode ->
                    viewModel.setCookieCaptureMode(mode)
                },
                onUploadPpFolder = {
                    scope.launch { drawerState.close() }
                    onPickCustomPpFolder()
                },
                onToggleCustomPpMode = { enabled ->
                    viewModel.setCustomPpMode(enabled)
                },
                onSelectAutoCreateGender = { gender ->
                    viewModel.setAutoCreateGender(gender)
                },
                onSelectAutoCreatePlatform = { platform ->
                    viewModel.setAutoCreatePlatform(platform)
                },
                onToggleTheme = {
                    viewModel.toggleTheme()
                },
                onToggleBubbleFirstName = { enabled ->
                    viewModel.toggleBubbleFirstName(enabled)
                },
                onToggleBubbleLastName = { enabled ->
                    viewModel.toggleBubbleLastName(enabled)
                },
                onToggleBubbleGen = { enabled ->
                    viewModel.toggleBubbleGen(enabled)
                },
                onToggleBubbleSheet = { enabled ->
                    viewModel.toggleBubbleSheet(enabled)
                },
                onToggleBubbleNumber = { enabled ->
                    viewModel.toggleBubbleNumber(enabled)
                },
                onToggleBubbleAutoLite = { enabled ->
                    viewModel.toggleBubbleAutoLite(enabled)
                },
                onToggleBubbleProxy = { enabled ->
                    viewModel.toggleBubbleProxy(enabled)
                },
                onOpenPermissionManager = {
                    scope.launch { drawerState.close() }
                    viewModel.openDialog(ActiveDialog.PermissionManager)
                },
                onOpenWallet = {
                    scope.launch { drawerState.close() }
                    viewModel.openDialog(ActiveDialog.Wallet)
                }
            )
            }
        }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.panelBackground)
        ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.panelBackground)
                .navigationBarsPadding()
                .imePadding()
        ) {
            ControlPanel(
                isDesktopMode = state.isDesktopMode,
                rangeInput = state.rangeInput,
                resultStatus = state.resultStatus,
                otpStatus = state.otpStatus,
                unreadNoticeCount = unreadNoticeCount,
                activeProvider = state.activeProvider,
                onToggleApiProvider = remember(viewModel) { { viewModel.toggleApiProvider() } },
                onBackOrRefresh = remember(viewModel) { { viewModel.onBackOrReloadWeb() } },
                onOpenNoticesDialog = remember(viewModel) { { viewModel.openDialog(ActiveDialog.Notices) } },
                onOpenSpeedDialog = remember(viewModel) { { viewModel.openDialog(ActiveDialog.SpeedSelector) } },
                onRangeButtonClick = remember(viewModel) { { viewModel.openDialog(ActiveDialog.RangePicker) } },
                onConsoleButtonClick = remember(viewModel) { { viewModel.openDialog(ActiveDialog.ConsoleViewer) } },
                onFbClick = remember(viewModel) { { viewModel.onFbButtonClick() } },
                onMbasicClick = remember(viewModel) { { viewModel.onMbasicClick() } },
                onUidClick = remember(viewModel) {
                    { viewModel.onUidClick(readMergedFacebookCookies()) }
                },
                onCookiesClick = remember(viewModel) {
                    { viewModel.onCookiesClick(readMergedFacebookCookies()) }
                },
                onDeleteClick = remember(viewModel) { { viewModel.onDeleteSessionClick() } },
                onMenuClick = remember(scope, drawerState, viewModel) {
                    {
                        val cur = viewModel.uiState.value
                        if (cur.isAgentLocked && cur.agentId.isNotBlank()) {
                            viewModel.ensureWalletObservers(cur.agentId, forceRefresh = true)
                        }
                        scope.launch { drawerState.open() }
                    }
                },
                onPassTap = remember(viewModel) { { viewModel.onPassTap() } },
                onPassLongPress = remember(viewModel) { { viewModel.onPassLongPressCopy() } },
                on2FaClick = remember(viewModel) { { viewModel.on2FaTabClick() } },
                on2FaGenClick = remember(viewModel, context) {
                    {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        val clipText = if (clipboard?.hasPrimaryClip() == true) {
                            clipboard.primaryClip?.getItemAt(0)?.text?.toString() ?: ""
                        } else ""
                        viewModel.on2FaGenFromClipboard(clipText)
                    }
                },
                onAutoPpClick = remember(viewModel) { { viewModel.onAutoPpClick() } },
                onDesktopClick = remember(viewModel) { { viewModel.toggleDesktopMode() } },
                onRangeInputChange = remember(viewModel) { { viewModel.updateRangeInput(it) } },
                onGetManualClick = remember(viewModel) { { viewModel.onGetManualClick() } },
                onOtpStatusClick = remember(viewModel, context) {
                    {
                        val text = viewModel.uiState.value.otpStatus.substringAfter(":").trim()
                        if (text.isNotEmpty() && text != "-") {
                            copyToClipboard(context, "Status", text)
                        }
                    }
                },
                onSaveClick = remember(viewModel) {
                    { viewModel.onSaveSheetClick(readMergedFacebookCookies()) }
                },
                onViewSheetClick = remember(viewModel) { { viewModel.openDialog(ActiveDialog.SheetPreview) } },
                onToggleTheme = remember(viewModel) { { viewModel.toggleTheme() } },
                onHubLabelClick = remember(context, state.telegramChannelUrl) {
                    {
                        if (state.telegramChannelUrl.isNotBlank()) {
                            LinkGuard.openChannelUrl(context, state.telegramChannelUrl)
                        }
                    }
                }
            )

            // Embedded WebView Area + Hidden Background Checker Browsers + 2FA Overlay Tab
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(palette.panelBackground)
            ) {
                // Hidden 3x Pre-warmed Background Checker WebViews (staggered mount so UI never stutters or flashes black)
                for (slotIndex in 0..2) {
                    val isSlotMounted = when (slotIndex) {
                        0 -> mountBgSlot0
                        1 -> mountBgSlot1
                        else -> mountBgSlot2
                    }
                    val slotGen = when (slotIndex) {
                        0 -> bgWebView0Gen
                        1 -> bgWebView1Gen
                        else -> bgWebView2Gen
                    }
                    if (isSlotMounted) {
                        key(slotIndex, slotGen) {
                            AndroidView(
                                factory = { ctx ->
                                    createBgCheckWebView(
                                        context = ctx,
                                        slotIndex = slotIndex,
                                        viewModel = viewModel,
                                        onIdentifyFormReady = { ready ->
                                            if (ready && !viewModel.isBgSlotWebViewActive(slotIndex)) {
                                                bgSlotFormReady[slotIndex] = true
                                            }
                                        },
                                        onRendererGone = { deadView ->
                                            bgSlotFormReady[slotIndex] = false
                                            try {
                                                (deadView?.parent as? ViewGroup)?.removeView(deadView)
                                                deadView?.destroy()
                                            } catch (_: Throwable) {}
                                            if (bgWebViews[slotIndex] === deadView) bgWebViews[slotIndex] = null
                                            bgCrashCounts[slotIndex]++
                                            if (viewModel.isBgSlotWebViewActive(slotIndex) && bgCrashCounts[slotIndex] <= 1) {
                                                android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                                                    when (slotIndex) {
                                                        0 -> bgWebView0Gen++
                                                        1 -> bgWebView1Gen++
                                                        else -> bgWebView2Gen++
                                                    }
                                                }, 600L)
                                            } else {
                                                when (slotIndex) {
                                                    0 -> mountBgSlot0 = false
                                                    1 -> mountBgSlot1 = false
                                                    else -> mountBgSlot2 = false
                                                }
                                                viewModel.onBgRendererGone(slotIndex)
                                            }
                                        }
                                    ).also { created ->
                                        bgWebViews[slotIndex] = created
                                        val pending = pendingBgUrls[slotIndex]
                                        if (pending != null) {
                                            pendingBgUrls[slotIndex] = null
                                            bgSlotFormReady[slotIndex] = false
                                            val token = bgSlotCmdTokens[slotIndex]
                                            CheckerProfileManager.clearBrowserSlotData(created, slotIndex, clearDiskCache = false) {
                                                if (bgSlotCmdTokens[slotIndex] == token && bgWebViews[slotIndex] === created) {
                                                    created.loadUrl(pending)
                                                }
                                            }
                                        }
                                    }
                                },
                                onRelease = { wv ->
                                    if (bgWebViews[slotIndex] === wv) bgWebViews[slotIndex] = null
                                    try {
                                        wv.stopLoading()
                                        (wv.parent as? ViewGroup)?.removeView(wv)
                                        wv.destroy()
                                    } catch (_: Throwable) {}
                                },
                                modifier = Modifier
                                    .size(1.dp)
                                    .alpha(0f)
                            )
                        }
                    }
                }

                // On-demand Hidden Auto PP Desktop WebView (only mounted when Auto PP is used)
                if (mountAutoPpWebView || state.isAutoPpTabOpen) {
                    key(autoPpWebViewGen) {
                        AndroidView(
                            factory = { ctx ->
                                BackgroundActiveWebView(ctx).apply {
                                layoutParams = FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                    setRendererPriorityPolicy(
                                        if (viewModel.uiState.value.isAutoPpTabOpen) WebView.RENDERER_PRIORITY_BOUND
                                        else WebView.RENDERER_PRIORITY_WAIVED,
                                        false
                                    )
                                }
                                isFocusable = false
                                isFocusableInTouchMode = false
                                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                                setBackgroundColor(android.graphics.Color.TRANSPARENT)
                                settings.apply {
                                    javaScriptEnabled = true
                                    domStorageEnabled = true
                                    databaseEnabled = true
                                    userAgentString = MainViewModel.DESKTOP_UA
                                    cacheMode = WebSettings.LOAD_DEFAULT
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                                        offscreenPreRaster = false
                                    }
                                    useWideViewPort = true
                                    loadWithOverviewMode = true
                                    allowFileAccess = true
                                    allowContentAccess = true
                                    loadsImagesAutomatically = true
                                }
                                val wv = this
                                try {
                                    CookieManager.getInstance().apply {
                                        setAcceptCookie(true)
                                        setAcceptThirdPartyCookies(wv, true)
                                    }
                                } catch (_: Throwable) {}
                                addJavascriptInterface(AutoPpBridge(viewModel), "AutoPpBridge")
                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?
                                    ): Boolean {
                                        return handleSpecialUrlOverride(
                                            view = view,
                                            rawUrl = request?.url?.toString(),
                                            fallbackDefaultUrl = Z.FACEBOOK_PROFILE_DESKTOP_URL
                                        )
                                    }

                                    override fun shouldInterceptRequest(
                                        view: WebView?,
                                        request: WebResourceRequest?
                                    ): WebResourceResponse? {
                                        val reqUrl = request?.url?.toString()?.lowercase()
                                            ?: return super.shouldInterceptRequest(view, request)
                                        val pathOnly = reqUrl.substringBefore('?')
                                        if (pathOnly.endsWith(".mp4") || pathOnly.endsWith(".webm") ||
                                            pathOnly.endsWith(".m3u8") || pathOnly.endsWith(".mov") ||
                                            pathOnly.endsWith(".m4v")
                                        ) {
                                            return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                                        }
                                        return super.shouldInterceptRequest(view, request)
                                    }

                                    override fun onPageCommitVisible(view: WebView?, url: String?) {
                                        super.onPageCommitVisible(view, url)
                                        if (!url.isNullOrBlank() && url != "about:blank") {
                                            viewModel.onAutoPpPageFinished(url)
                                        }
                                    }

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        super.onPageFinished(view, url)
                                        if (!url.isNullOrBlank() && url != "about:blank") {
                                            viewModel.onAutoPpPageFinished(url)
                                        }
                                    }

                                    override fun onRenderProcessGone(
                                        view: WebView?,
                                        detail: RenderProcessGoneDetail?
                                    ): Boolean {
                                        autoPpActiveLoadUrl = null
                                        try {
                                            (view?.parent as? ViewGroup)?.removeView(view)
                                            view?.destroy()
                                        } catch (_: Throwable) {}
                                        if (autoPpWebView === view) autoPpWebView = null
                                        autoPpCrashCount++
                                        if (viewModel.uiState.value.isAutoPpTabOpen && autoPpCrashCount <= 1) {
                                            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                                                autoPpWebViewGen++
                                            }, 600L)
                                        } else {
                                            mountAutoPpWebView = false
                                        }
                                        return true
                                    }
                                }
                                webChromeClient = object : WebChromeClient() {
                                    override fun onShowFileChooser(
                                        webView: WebView?,
                                        filePathCallback: ValueCallback<Array<Uri>>?,
                                        fileChooserParams: FileChooserParams?
                                    ): Boolean {
                                        val autoPath = viewModel.getCurrentAutoPpFilePath()
                                        if (autoPath.isNotEmpty()) {
                                            val file = File(autoPath)
                                            if (file.exists()) {
                                                val fileUri = try {
                                                    FileProvider.getUriForFile(
                                                        ctx,
                                                        "${ctx.packageName}.fileprovider",
                                                        file
                                                    )
                                                } catch (_: Exception) {
                                                    Uri.fromFile(file)
                                                }
                                                filePathCallback?.onReceiveValue(arrayOf(fileUri))
                                                webView?.post {
                                                    webView.evaluateJavascript(
                                                        "window.autoPpFileChosen = true; if(window.autoPpPulse){window.autoPpPulse();}",
                                                        null
                                                    )
                                                }
                                                return true
                                            }
                                        }
                                        return onRequestFileChooser(filePathCallback)
                                    }
                                }
                                val initialAutoUrl = pendingAutoPpUrl ?: if (viewModel.uiState.value.isAutoPpTabOpen) {
                                    Z.FACEBOOK_PROFILE_DESKTOP_URL
                                } else {
                                    "about:blank"
                                }
                                pendingAutoPpUrl = null
                                autoPpActiveLoadUrl = initialAutoUrl.takeIf { it != "about:blank" }
                                loadUrl(initialAutoUrl)
                                autoPpWebView = this
                            }
                        },
                        onRelease = { wv ->
                            if (autoPpWebView === wv) autoPpWebView = null
                            try {
                                wv.stopLoading()
                                (wv.parent as? ViewGroup)?.removeView(wv)
                                wv.destroy()
                            } catch (_: Throwable) {}
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(0f)
                    )
                    }
                }

                // Main Facebook WebView (mounted after Frame 2 renders so app UI opens instantly)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(1f)
                        .background(palette.panelBackground)
                ) {
                    if (mountMainWebView) {
                        key(mainWebViewGen) {
                            AndroidView(
                                factory = { ctx ->
                                    val initState = viewModel.uiState.value
                                    BackgroundActiveWebView(ctx).apply {
                                        layoutParams = FrameLayout.LayoutParams(
                                            ViewGroup.LayoutParams.MATCH_PARENT,
                                            ViewGroup.LayoutParams.MATCH_PARENT
                                        )
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                            setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
                                        }
                                        setBackgroundColor(
                                            if (initState.isDarkTheme) 0xFF0D0F14.toInt()
                                            else 0xFFF1F5F9.toInt()
                                        )
                                        settings.apply {
                                            javaScriptEnabled = true
                                            domStorageEnabled = true
                                            databaseEnabled = true
                                            setSupportZoom(true)
                                            builtInZoomControls = true
                                            displayZoomControls = false
                                            allowFileAccess = true
                                            allowContentAccess = true
                                            cacheMode = WebSettings.LOAD_DEFAULT
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                                                offscreenPreRaster = false
                                            }
                                            loadsImagesAutomatically = true
                                            useWideViewPort = true
                                            loadWithOverviewMode = true
                                        }
                                        val defaultUa = viewModel.mobileUserAgent.ifEmpty {
                                            if (initState.useRealDeviceIdentity) settings.userAgentString
                                            else com.example.data.DeviceIdentityManager.getCurrentIdentity(ctx).userAgent
                                        }
                                        viewModel.mobileUserAgent = defaultUa
                                        settings.userAgentString = when {
                                            initState.isDesktopMode -> MainViewModel.DESKTOP_UA
                                            initState.currentUserAgent.isNotEmpty() -> initState.currentUserAgent
                                            else -> defaultUa
                                        }
                                        addJavascriptInterface(WebAppInterface(viewModel), "AndroidBridge")
                                        addJavascriptInterface(TwoFaBridge(viewModel), "TwoFaBridge")
                                        val wv = this
                                        webViewClient = object : WebViewClient() {
                                            override fun shouldOverrideUrlLoading(
                                                view: WebView?,
                                                request: WebResourceRequest?
                                            ): Boolean {
                                                val liveState = viewModel.uiState.value
                                                val rawUrl = request?.url?.toString()
                                                val fallbackUrl = if (liveState.isFbAutomationFlowActive) {
                                                    "${Z.FACEBOOK_REG_URL}locale=${liveState.fbLocale}"
                                                } else {
                                                    "${Z.FACEBOOK_MOBILE_URL}?locale=${liveState.fbLocale}"
                                                }
                                                if (handleSpecialUrlOverride(
                                                        view = view,
                                                        rawUrl = rawUrl,
                                                        fallbackDefaultUrl = fallbackUrl,
                                                        forceLimited = liveState.isFbAutomationFlowActive,
                                                        locale = liveState.fbLocale
                                                    )
                                                ) {
                                                    return true
                                                }
                                                if (liveState.isFbAutomationFlowActive &&
                                                    request?.isForMainFrame != false &&
                                                    !rawUrl.isNullOrBlank()
                                                ) {
                                                    val limitedRedirect = normalizeLimitedFacebookUrl(rawUrl, liveState.fbLocale)
                                                    if (limitedRedirect != null && !limitedRedirect.equals(rawUrl, ignoreCase = true)) {
                                                        view?.loadUrl(limitedRedirect)
                                                        return true
                                                    }
                                                }
                                                return false
                                            }

                                            override fun onPageStarted(
                                                view: WebView?,
                                                url: String?,
                                                favicon: android.graphics.Bitmap?
                                            ) {
                                                super.onPageStarted(view, url, favicon)
                                                val liveState = viewModel.uiState.value
                                                if (liveState.isFbAutomationFlowActive && !url.isNullOrBlank()) {
                                                    val limitedRedirect = normalizeLimitedFacebookUrl(url, liveState.fbLocale)
                                                    if (limitedRedirect != null && !limitedRedirect.equals(url, ignoreCase = true)) {
                                                        view?.stopLoading()
                                                        view?.loadUrl(limitedRedirect)
                                                        return
                                                    }
                                                }
                                            }

                                            override fun onReceivedError(
                                                view: WebView?,
                                                request: WebResourceRequest?,
                                                error: WebResourceError?
                                            ) {
                                                super.onReceivedError(view, request, error)
                                                if (request?.isForMainFrame == true) {
                                                    val reqUrl = request.url?.toString().orEmpty()
                                                    if (reqUrl.startsWith("intent://", ignoreCase = true) ||
                                                        error?.errorCode == ERROR_UNSUPPORTED_SCHEME
                                                    ) {
                                                        val liveState = viewModel.uiState.value
                                                        val fallbackUrl = if (liveState.isFbAutomationFlowActive) {
                                                            "${Z.FACEBOOK_REG_URL}locale=${liveState.fbLocale}"
                                                        } else {
                                                            "${Z.FACEBOOK_MOBILE_URL}?locale=${liveState.fbLocale}"
                                                        }
                                                        view?.stopLoading()
                                                        view?.loadUrl(fallbackUrl)
                                                    }
                                                }
                                            }

                                            override fun onPageCommitVisible(view: WebView?, url: String?) {
                                                super.onPageCommitVisible(view, url)
                                                viewModel.checkCookiesForFirstUid(readMergedFacebookCookies())
                                                if (!url.isNullOrBlank() && url != "about:blank") {
                                                    view?.evaluateJavascript(DeviceIdentityManager.buildWebRtcBlockScript(), null)
                                                    val spoofJs = viewModel.getCurrentDeviceSpoofScript()
                                                    if (spoofJs.isNotEmpty()) {
                                                        view?.evaluateJavascript(spoofJs, null)
                                                    }
                                                }
                                            }

                                            override fun onPageFinished(view: WebView?, url: String?) {
                                                super.onPageFinished(view, url)
                                                viewModel.checkCookiesForFirstUid(readMergedFacebookCookies())
                                                if (!url.isNullOrBlank() && url != "about:blank") {
                                                    lastMainUrl = url
                                                    mainCrashCount = 0
                                                    view?.evaluateJavascript(DeviceIdentityManager.buildWebRtcBlockScript(), null)
                                                    val spoofJs = viewModel.getCurrentDeviceSpoofScript()
                                                    if (spoofJs.isNotEmpty()) {
                                                        view?.evaluateJavascript(spoofJs, null)
                                                    }
                                                }
                                                viewModel.onMainWebPageFinished(url)
                                            }

                                            override fun onRenderProcessGone(
                                                view: WebView?,
                                                detail: RenderProcessGoneDetail?
                                            ): Boolean {
                                                val currentUrl = view?.url?.takeIf { it.isNotBlank() && it != "about:blank" }
                                                if (currentUrl != null) {
                                                    lastMainUrl = currentUrl
                                                }
                                                try {
                                                    (view?.parent as? ViewGroup)?.removeView(view)
                                                    view?.destroy()
                                                } catch (_: Throwable) {}
                                                if (mainWebView === view) mainWebView = null
                                                mainCrashCount++
                                                if (mainCrashCount <= 2) {
                                                    val backoffMs = 800L * mainCrashCount
                                                    android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                                                        mainWebViewGen++
                                                    }, backoffMs)
                                                } else {
                                                    mountMainWebView = false
                                                    viewModel.showToast("⚠️ WebView রেন্ডারার রিস্টার্ট প্রয়োজন, FB বাটনে ট্যাপ করুন")
                                                }
                                                return true
                                            }
                                        }
                                        webChromeClient = object : WebChromeClient() {
                                            override fun onShowFileChooser(
                                                webView: WebView?,
                                                filePathCallback: ValueCallback<Array<Uri>>?,
                                                fileChooserParams: FileChooserParams?
                                            ): Boolean {
                                                return onRequestFileChooser(filePathCallback)
                                            }
                                        }
                                        val rawInitialUrl = pendingMainUrl?.takeIf { it.isNotBlank() }
                                            ?: lastMainUrl?.takeIf { it.isNotBlank() }
                                            ?: if (initState.isFbAutomationFlowActive) {
                                                "${Z.FACEBOOK_REG_URL}locale=${initState.fbLocale}"
                                            } else {
                                                "${Z.FACEBOOK_MOBILE_URL}?locale=${initState.fbLocale}"
                                            }
                                        val initialUrl = if (initState.isFbAutomationFlowActive) {
                                            normalizeLimitedFacebookUrl(rawInitialUrl, initState.fbLocale) ?: rawInitialUrl
                                        } else {
                                            rawInitialUrl
                                        }
                                        pendingMainUrl = null
                                        mainWebView = this
                                        try {
                                            CookieManager.getInstance().apply {
                                                setAcceptCookie(true)
                                                setAcceptThirdPartyCookies(wv, true)
                                            }
                                            applyFacebookLocaleCookies(initState.fbLocale, flushAsync = false)
                                            AppProxyEngine.reapplyWebViewOverrideIfActive(ctx)
                                        } catch (_: Throwable) {}
                                        loadUrl(initialUrl)
                                    }
                                },
                                onRelease = { wv ->
                                    if (mainWebView === wv) mainWebView = null
                                    try {
                                        wv.stopLoading()
                                        (wv.parent as? ViewGroup)?.removeView(wv)
                                        wv.destroy()
                                    } catch (_: Throwable) {}
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        }

            val anyBubbleVisible = state.showBubbleFirstName ||
                state.showBubbleLastName ||
                state.showBubbleGen ||
                state.showBubbleSheet ||
                state.showBubbleNumber ||
                state.showBubbleAutoLite ||
                state.showBubbleProxy

            if (anyBubbleVisible) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding()
                        .imePadding()
                        .zIndex(25f)
                ) {
                    val maxWidthPx = constraints.maxWidth
                    val maxHeightPx = constraints.maxHeight
                    if (state.showBubbleFirstName) {
                        FloatingShortcutBubble(
                            label = "F.Name",
                            icon = Icons.Filled.Person,
                            accentColor = Color(0xFF0EA5E9),
                            defaultSlotIndex = 0,
                            maxWidthPx = maxWidthPx,
                            maxHeightPx = maxHeightPx,
                            testTag = "bubble_firstname",
                            onClick = { viewModel.onBubbleFirstNameClick() }
                        )
                    }
                    if (state.showBubbleLastName) {
                        FloatingShortcutBubble(
                            label = "L.Name",
                            icon = Icons.Filled.Person,
                            accentColor = Color(0xFF8B5CF6),
                            defaultSlotIndex = 1,
                            maxWidthPx = maxWidthPx,
                            maxHeightPx = maxHeightPx,
                            testTag = "bubble_lastname",
                            onClick = { viewModel.onBubbleLastNameClick() }
                        )
                    }
                    if (state.showBubbleGen) {
                        FloatingShortcutBubble(
                            label = "Gen",
                            icon = Icons.Filled.Key,
                            accentColor = Color(0xFF10B981),
                            defaultSlotIndex = 2,
                            maxWidthPx = maxWidthPx,
                            maxHeightPx = maxHeightPx,
                            testTag = "bubble_gen",
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                val clipText = if (clipboard?.hasPrimaryClip() == true) {
                                    clipboard.primaryClip?.getItemAt(0)?.text?.toString() ?: ""
                                } else ""
                                viewModel.onBubbleGenClick(clipText)
                            }
                        )
                    }
                    if (state.showBubbleSheet) {
                        FloatingShortcutBubble(
                            label = "Sheet",
                            icon = Icons.Filled.Edit,
                            accentColor = Color(0xFFF59E0B),
                            defaultSlotIndex = 3,
                            maxWidthPx = maxWidthPx,
                            maxHeightPx = maxHeightPx,
                            testTag = "bubble_sheet",
                            onClick = { viewModel.onBubbleSheetClick() }
                        )
                    }
                    if (state.showBubbleNumber) {
                        val numberBubbleLabel = when {
                            state.isVerifyingNumber || (state.isAllocatingNumber && state.isCheckEnabled) -> "Chk..."
                            state.isAllocatingNumber -> "Get..."
                            else -> "Number"
                        }
                        FloatingShortcutBubble(
                            label = numberBubbleLabel,
                            icon = Icons.Filled.Phone,
                            accentColor = Color(0xFFEC4899),
                            defaultSlotIndex = 4,
                            maxWidthPx = maxWidthPx,
                            maxHeightPx = maxHeightPx,
                            testTag = "bubble_number",
                            onClick = { viewModel.onBubbleNumberClick() }
                        )
                    }
                    if (state.showBubbleAutoLite) {
                        val isAutoLiteRunning by com.example.service.FbLiteAccessibilityService.isAutomationRunning.collectAsStateWithLifecycle()
                        FloatingShortcutBubble(
                            label = if (isAutoLiteRunning) "Stop" else "Auto",
                            icon = Icons.Filled.PlayArrow,
                            accentColor = if (isAutoLiteRunning) Color(0xFF10B981) else Color(0xFF2563EB),
                            defaultSlotIndex = 5,
                            maxWidthPx = maxWidthPx,
                            maxHeightPx = maxHeightPx,
                            testTag = "bubble_autolite",
                            onClick = { viewModel.onBubbleAutoLiteClick() }
                        )
                    }
                    if (state.showBubbleProxy) {
                        val proxyBubbleState by AppProxyEngine.runtimeState.collectAsStateWithLifecycle()
                        val isProxyOn = proxyBubbleState.isConnected || proxyBubbleState.isEnabled
                        val proxyBubbleLabel = when {
                            isProxyOn -> "PX ON"
                            proxyBubbleState.isAutoResolving -> "PX..."
                            else -> "PX OFF"
                        }
                        val proxyBubbleColor = when {
                            isProxyOn -> Color(0xFF10B981)
                            proxyBubbleState.isAutoResolving -> Color(0xFFF59E0B)
                            else -> Color(0xFFEF4444)
                        }
                        FloatingShortcutBubble(
                            label = proxyBubbleLabel,
                            icon = Icons.Filled.VpnLock,
                            accentColor = proxyBubbleColor,
                            defaultSlotIndex = 6,
                            maxWidthPx = maxWidthPx,
                            maxHeightPx = maxHeightPx,
                            testTag = "bubble_proxy",
                            onClick = { viewModel.onBubbleProxyClick() }
                        )
                    }
                }
            }

            if (state.activeDialog == ActiveDialog.SheetEditor) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding()
                        .imePadding()
                        .zIndex(40f),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    val initialRows = remember(state.savedSheetData, state.activeDialog) {
                        viewModel.getSheetEditorRows()
                    }
                    val initialColCount = remember(state.savedSheetData, state.activeDialog) {
                        viewModel.getSheetEditorColCount()
                    }
                    HalfScreenSheetEditor(
                        initialRows = initialRows,
                        initialColCount = initialColCount,
                        onSave = { rows, colCount -> viewModel.saveSheetEditorRows(rows, colCount) },
                        onDismiss = { viewModel.dismissDialog() }
                    )
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            mainWebView?.destroy()
            bgWebViews.forEach { it?.destroy() }
            autoPpWebView?.destroy()
        }
    }

    if (state.activeDialog != ActiveDialog.None || state.startupNoticePopup != null) {
        val dialogProxyState = if (state.activeDialog == ActiveDialog.ProxySettings || state.activeDialog == ActiveDialog.SpeedSelector) {
            AppProxyEngine.runtimeState.collectAsStateWithLifecycle().value
        } else {
            AppProxyEngine.runtimeState.value
        }
        RcDialogsHost(
            state = state,
            proxyState = dialogProxyState,
            otpHistory = otpHistory,
            notices = notices,
            noticeError = noticeError,
            onDismiss = { viewModel.dismissDialog() },
        onSelectRangeTab = { viewModel.loadRangesForTab(it) },
        onSelectRangeProvider = { viewModel.selectApiProvider(it) },
        onSelectRangeProviderFilter = { viewModel.selectRangeProviderFilter(it) },
        onRefreshRanges = { viewModel.loadFbRanges() },
        onRangeSearchChange = { viewModel.onRangeSearchQueryChange(it) },
        onSelectRange = { viewModel.onRangeSelected(it) },
        onSelectConsoleProviderFilter = { viewModel.selectConsoleProviderFilter(it) },
        onConsoleSearchChange = { viewModel.onConsoleSearchQueryChange(it) },
        onToggleConsoleAutoLive = { viewModel.toggleConsoleAutoLive() },
        onRefreshConsole = { viewModel.refreshConsoleNow() },
        onSaveRcApi = { key -> viewModel.saveRcApiConfig(key) },
        onSaveApiKeys = { rcKey, mkKey, slKey, arzenKey, provider ->
            viewModel.saveApiKeys(rcKey, mkKey, slKey, arzenKey, provider)
        },
        onSelectSpeed = { viewModel.setSpeedMultiplier(it) },
        onRefreshNotices = { viewModel.refreshNotices() },
        onOpenNoticeCenter = { viewModel.openNoticesDialogFromNotification() },
        onDismissStartupNotice = { viewModel.dismissStartupNoticePopup() },
        onSavePassword = { pass, isRandom, useDate, dateSuffix ->
            viewModel.savePassword(pass, isRandom, useDate, dateSuffix)
        },
        onCopyPassword = { viewModel.copyPasswordText(it) },
        onSaveCustomNames = { viewModel.saveCustomNames(it) },
        onClearCustomNames = { viewModel.clearCustomNames() },
        onSaveMailMod = { list, key -> viewModel.saveMailMod(list, key) },
        onExportCsv = { viewModel.exportSheetCsv() },
        onCopyAllSheet = { viewModel.copyAllSheetExcelFormat() },
        onCheckSheetUids = { viewModel.startSheetUidCheck() },
        onClearSheet = { viewModel.clearSheetData() },
        onSaveTwoFaPrompt = { uid, cookies, mode, secret ->
            viewModel.saveTwoFaPromptRow(uid, cookies, mode, secret)
        },
        onClearOtpHistory = {
            OtpManager.clearAll(context)
            viewModel.showToast("OTP History Cleared!")
        },
        onSelectFbLanguage = { option ->
            viewModel.selectFacebookLanguage(option)
        },
        onSelectPpCategory = { category ->
            viewModel.startAutoPpUpload(category)
        },
        onToggleCustomPpMode = { enabled ->
            viewModel.setCustomPpMode(enabled)
        },
        onPickCustomPpFolder = {
            onPickCustomPpFolder()
        },
        onUseCustomPp = {
            viewModel.startAutoPpCustomUpload()
        },
        onSetUserAgent = { ua ->
            viewModel.setCustomUserAgent(ua)
        },
        onLoginCookie = { cookie ->
            viewModel.loginWithCookie(cookie)
        },
        onConnectProxy = { profile ->
            viewModel.connectAppProxy(profile)
        },
        onDisconnectProxy = {
            viewModel.disconnectAppProxy()
        },
        onSaveProxyProfile = { profile ->
            viewModel.saveAppProxyProfile(profile)
        },
        onSaveProxyProfilesBatch = { list ->
            viewModel.saveAppProxyProfilesBatch(list)
        },
        onDeleteProxyProfile = { id ->
            viewModel.deleteAppProxyProfile(id)
        },
        onTestProxy = { profile, onResult ->
            viewModel.testAppProxy(profile, onResult)
        },
        onToggleAutoCountryProxy = { enabled ->
            viewModel.toggleAutoCountryProxy(enabled)
        },
        onToggleAutoConnectProxy = { enabled ->
            viewModel.toggleAutoConnectProxy(enabled)
        },
        onToggleCheckProxyOnly = { enabled ->
            viewModel.toggleCheckProxyOnly(enabled)
        },
        onToggleAgreeProxy = { enabled ->
            viewModel.toggleAgreeProxy(enabled)
        },
        onWalletLoginOrRegister = { username, password, isSignUp ->
            viewModel.loginOrRegisterWalletUser(username, password, isSignUp)
        },
        onWalletLogout = {
            viewModel.logoutWalletUser()
        },
        onSubmitWithdraw = { method, account, amountText ->
            viewModel.submitWalletWithdraw(method, account, amountText)
        }
        )
    }

    // Mandatory Launch Login / Sign Up Gate when Withdraw is ON
    if (state.requiresStartupAuth) {
        WalletStartupAuthScreen(
            state = state,
            onLoginOrRegister = { username, password, isSignUp ->
                viewModel.loginOrRegisterWalletUser(username, password, isSignUp)
            },
            onOpenTelegram = {
                if (state.telegramChannelUrl.isNotBlank()) {
                    LinkGuard.openChannelUrl(context, state.telegramChannelUrl)
                }
            }
        )
    }

    // In-App Update Prompt from Admin "Publish Update"
    val pendingUpdate = state.appUpdateDoc
    if (pendingUpdate != null &&
        pendingUpdate.versionCode > BuildConfig.VERSION_CODE &&
        state.isAppEnabled &&
        (pendingUpdate.mandatory || state.updateDismissedVersionCode != pendingUpdate.versionCode)
    ) {
        AppUpdatePromptDialog(
            updateDoc = pendingUpdate,
            downloadState = state.updateDownloadState,
            onStartUpdate = { viewModel.startInAppUpdateDownload() },
            onInstallReady = { viewModel.launchDownloadedUpdateApk() },
            onDismissLater = { viewModel.dismissUpdatePromptTemporarily() }
        )
    }

    // Full-Screen App OFF Maintenance / Telegram Join Overlay
    if (!state.isAppEnabled) {
        val exitAppAction = {
            try {
                context.stopService(Intent(context, OtpForegroundService::class.java))
            } catch (_: Exception) {}
            val act = context as? android.app.Activity
            act?.finishAndRemoveTask() ?: act?.finishAffinity()
            Unit
        }

        BackHandler(enabled = true) {
            exitAppAction()
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xF5020617))
                .clickable(enabled = true, onClick = {})
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF7F1D1D)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "App Locked",
                            tint = Color(0xFFFCA5A5),
                            modifier = Modifier.size(34.dp)
                        )
                    }

                    Text(
                        text = "অ্যাপটি সাময়িকভাবে বন্ধ আছে",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 18.sp,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = state.offNoticeMessage,
                        fontSize = 14.sp,
                        color = Color(0xFFCBD5E1),
                        textAlign = TextAlign.Center,
                        lineHeight = 20.sp
                    )

                    if (state.telegramChannelUrl.isNotBlank()) {
                        val channelHandle = remember(state.telegramChannelUrl) {
                            try {
                                val seg = Uri.parse(state.telegramChannelUrl).lastPathSegment?.trim().orEmpty()
                                if (seg.isNotEmpty()) "@$seg চ্যানেলে Join থাকুন" else "চ্যানেলে Join থাকুন"
                            } catch (_: Exception) {
                                "চ্যানেলে Join থাকুন"
                            }
                        }
                        Button(
                            onClick = {
                                LinkGuard.openChannelUrl(context, state.telegramChannelUrl)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("app_off_telegram_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = Color.White
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = channelHandle,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }

                    Button(
                        onClick = exitAppAction,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("app_off_ok_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                    ) {
                        Text(
                            text = "OK",
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingShortcutBubble(
    label: String,
    icon: ImageVector,
    accentColor: Color,
    defaultSlotIndex: Int,
    maxWidthPx: Int,
    maxHeightPx: Int,
    testTag: String,
    onClick: () -> Unit
) {
    val density = LocalDensity.current
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var initialized by remember { mutableStateOf(false) }
    var bubbleSize by remember { mutableStateOf(IntSize.Zero) }

    val maxX = (maxWidthPx - bubbleSize.width).coerceAtLeast(0).toFloat()
    val maxY = (maxHeightPx - bubbleSize.height).coerceAtLeast(0).toFloat()
    val currentMaxX by rememberUpdatedState(maxX)
    val currentMaxY by rememberUpdatedState(maxY)

    LaunchedEffect(maxWidthPx, maxHeightPx, bubbleSize) {
        if (maxWidthPx > 0 && maxHeightPx > 0) {
            if (!initialized) {
                val estWidthPx = if (bubbleSize.width > 0) bubbleSize.width.toFloat() else with(density) { 88.dp.toPx() }
                val estHeightPx = if (bubbleSize.height > 0) bubbleSize.height.toFloat() else with(density) { 48.dp.toPx() }
                val startTopPx = with(density) { 170.dp.toPx() }
                val stepPx = with(density) { 44.dp.toPx() }
                offsetX = (maxWidthPx - estWidthPx - with(density) { 8.dp.toPx() }).coerceAtLeast(0f)
                offsetY = (startTopPx + defaultSlotIndex * stepPx)
                    .coerceIn(0f, (maxHeightPx - estHeightPx).coerceAtLeast(0f))
                initialized = true
            } else {
                offsetX = offsetX.coerceIn(0f, maxX)
                offsetY = offsetY.coerceIn(0f, maxY)
            }
        }
    }

    Box(
        modifier = Modifier
            .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
            .widthIn(min = 48.dp)
            .heightIn(min = 48.dp)
            .onSizeChanged { bubbleSize = it }
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    offsetX = (offsetX + dragAmount.x).coerceIn(0f, currentMaxX)
                    offsetY = (offsetY + dragAmount.y).coerceIn(0f, currentMaxY)
                }
            },
        contentAlignment = Alignment.CenterEnd
    ) {
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(18.dp),
            color = Color(0xEB0F172A),
            border = BorderStroke(1.2.dp, accentColor.copy(alpha = 0.9f)),
            shadowElevation = 6.dp,
            modifier = Modifier
                .heightIn(min = 34.dp)
                .testTag(testTag)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(accentColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                }
                Text(
                    text = label,
                    color = Color.White,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun createBgCheckWebView(
    context: Context,
    slotIndex: Int,
    viewModel: MainViewModel,
    onIdentifyFormReady: (Boolean) -> Unit,
    onRendererGone: (WebView?) -> Unit
): BackgroundActiveWebView {
    val slotUa = when (slotIndex) {
        0 -> viewModel.mobileUserAgent.ifEmpty {
            "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
        }
        1 -> "Mozilla/5.0 (Linux; Android 14; SM-S918B) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0.0.0 Mobile Safari/537.36"
        else -> "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
    }

    return BackgroundActiveWebView(context).apply {
        layoutParams = FrameLayout.LayoutParams(1, 1)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_BOUND, false)
        }
        isFocusable = false
        isFocusableInTouchMode = false
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        setBackgroundColor(android.graphics.Color.TRANSPARENT)
        CheckerProfileManager.attachIsolatedProfile(this, slotIndex)
        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            userAgentString = slotUa
            loadsImagesAutomatically = false
            blockNetworkImage = true
            cacheMode = WebSettings.LOAD_DEFAULT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                offscreenPreRaster = false
            }
            useWideViewPort = true
            loadWithOverviewMode = true
        }
        addJavascriptInterface(BgCheckBridge(viewModel), "BgCheckBridge")
        webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest?
            ): WebResourceResponse? {
                val reqUrl = request?.url?.toString()?.lowercase()
                    ?: return super.shouldInterceptRequest(view, request)
                val pathOnly = reqUrl.substringBefore('?')
                val isHeavyAsset = pathOnly.endsWith(".png") ||
                    pathOnly.endsWith(".jpg") ||
                    pathOnly.endsWith(".jpeg") ||
                    pathOnly.endsWith(".webp") ||
                    pathOnly.endsWith(".gif") ||
                    pathOnly.endsWith(".svg") ||
                    pathOnly.endsWith(".ico") ||
                    pathOnly.endsWith(".bmp") ||
                    pathOnly.endsWith(".css") ||
                    pathOnly.endsWith(".woff") ||
                    pathOnly.endsWith(".woff2") ||
                    pathOnly.endsWith(".ttf") ||
                    pathOnly.endsWith(".otf") ||
                    pathOnly.endsWith(".eot") ||
                    pathOnly.endsWith(".mp4") ||
                    pathOnly.endsWith(".webm") ||
                    pathOnly.endsWith(".m3u8") ||
                    pathOnly.endsWith(".mov") ||
                    reqUrl.contains("/ajax/bz") ||
                    reqUrl.contains("falco") ||
                    reqUrl.contains("connect.facebook.net")
                if (isHeavyAsset) {
                    return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                }
                return super.shouldInterceptRequest(view, request)
            }

            override fun onPageCommitVisible(view: WebView?, url: String?) {
                super.onPageCommitVisible(view, url)
                viewModel.onBgPageCommitVisible(slotIndex, url)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                val isIdentifyStandby = !url.isNullOrBlank() && url.contains("/login/identify", ignoreCase = true)
                onIdentifyFormReady(isIdentifyStandby)
                viewModel.onBgPageFinished(slotIndex, url)
            }

            override fun onRenderProcessGone(
                view: WebView?,
                detail: RenderProcessGoneDetail?
            ): Boolean {
                onRendererGone(view)
                return true
            }
        }
    }
}

@Keep
class WebAppInterface(private val viewModel: MainViewModel) {
    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())

    @JavascriptInterface
    fun requestAutoNumber() {
        mainHandler.post { viewModel.requestAutoNumberFromJs() }
    }

    @JavascriptInterface
    fun submit2FaSecret(secretKey: String) {
        mainHandler.post { viewModel.handleAuto2FaGeneration(secretKey) }
    }

    @JavascriptInterface
    fun notifyMissingPassword() {
        mainHandler.post {
            viewModel.showToast("⚠️ পাসওয়ার্ড সেট করা নেই! দয়া করে পাসওয়ার্ড সেট করুন অথবা Random Pass চালু করুন।")
            viewModel.openDialog(ActiveDialog.PasswordManager)
        }
    }

    @JavascriptInterface
    fun isAgreeProxyEnabled(): Boolean {
        return AppProxyEngine.runtimeState.value.agreeProxyEnabled
    }

    @JavascriptInterface
    fun connectProxyOnAgree() {
        mainHandler.post { viewModel.connectProxyOnAgreeFromJs() }
    }
}

@Keep
class BgCheckBridge(private val viewModel: MainViewModel) {
    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())

    @JavascriptInterface
    fun onSubmitted(slotIndex: Int, phoneNumber: String) {
        mainHandler.post { viewModel.onBgSubmitted(slotIndex, phoneNumber) }
    }

    @JavascriptInterface
    fun onSomethingWrong(slotIndex: Int, phoneNumber: String) {
        mainHandler.post { viewModel.handleBgSomethingWrong(slotIndex, phoneNumber) }
    }

    @JavascriptInterface
    fun onCheckResult(slotIndex: Int, isFresh: Boolean, number: String) {
        mainHandler.post { viewModel.handleBgVerificationResult(slotIndex, isFresh, number) }
    }
}

@Keep
class TwoFaBridge(
    private val viewModel: MainViewModel,
    private val onVisualReadyCallback: (Int) -> Unit = {}
) {
    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())

    @JavascriptInterface
    fun onKeyFound(secretKey: String) {
        mainHandler.post { viewModel.handleTwoFaKeyExtracted(secretKey) }
    }

    @JavascriptInterface
    fun on2FaFinished() {
        mainHandler.post { viewModel.onTwoFaAutomationFinished() }
    }

    @JavascriptInterface
    fun onVisualReady(token: Int) {
        mainHandler.post { onVisualReadyCallback(token) }
    }

    @JavascriptInterface
    fun onMissingPassword() {
        mainHandler.post {
            viewModel.showToast("⚠️ পাসওয়ার্ড সেট করা নেই! দয়া করে পাসওয়ার্ড সেট করুন অথবা Random Pass চালু করুন।")
            viewModel.openDialog(ActiveDialog.PasswordManager)
        }
    }
}

private fun performNativeTap(webView: WebView?, xRatio: Float, yRatio: Float) {
    val wv = webView ?: return
    if (wv.width <= 0 || wv.height <= 0) return
    val px = xRatio.coerceIn(0.02f, 0.98f) * wv.width
    val py = yRatio.coerceIn(0.02f, 0.98f) * wv.height
    val downTime = SystemClock.uptimeMillis()
    val down = MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN, px, py, 0).apply {
        source = android.view.InputDevice.SOURCE_TOUCHSCREEN
    }
    wv.dispatchTouchEvent(down)
    wv.postDelayed({
        val upTime = SystemClock.uptimeMillis()
        val up = MotionEvent.obtain(downTime, upTime, MotionEvent.ACTION_UP, px, py, 0).apply {
            source = android.view.InputDevice.SOURCE_TOUCHSCREEN
        }
        wv.dispatchTouchEvent(up)
        down.recycle()
        up.recycle()
    }, 20L)
}

@Keep
class AutoPpBridge(private val viewModel: MainViewModel) {
    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())

    @JavascriptInterface
    fun onStatus(status: String) {
        mainHandler.post { viewModel.onAutoPpStatusUpdate(status) }
    }

    @JavascriptInterface
    fun onCompleted() {
        mainHandler.post { viewModel.onAutoPpCompleted() }
    }

    @JavascriptInterface
    fun onFailed(reason: String) {
        mainHandler.post { viewModel.onAutoPpFailed(reason) }
    }

    @JavascriptInterface
    fun tapAtRatio(xRatio: Float, yRatio: Float) {
        mainHandler.post { viewModel.requestAutoPpNativeTap(xRatio, yRatio) }
    }
}

@Keep
class UidCheckBridge(private val viewModel: MainViewModel) {
    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())

    @JavascriptInterface
    fun onStatus(status: String) {
        mainHandler.post { viewModel.onUidCheckProgress(status) }
    }

    @JavascriptInterface
    fun onResults(liveRaw: String, deadRaw: String, isFinished: Boolean) {
        mainHandler.post { viewModel.onUidCheckResultsUpdated(liveRaw, deadRaw, isFinished) }
    }
}
