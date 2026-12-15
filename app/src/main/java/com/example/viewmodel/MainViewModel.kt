package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.OtpForegroundService
import com.example.data.AppProxyEngine
import com.example.data.AppUpdateDoc
import com.example.data.AppUpdateManager
import com.example.data.BalanceResult

import com.example.data.CountryDialCodeHelper
import com.example.data.DefaultNameBank
import com.example.data.CustomPpFolderManager
import com.example.data.DeviceIdentityManager
import com.example.data.FacebookLanguages
import com.example.data.FastNumberChecker
import com.example.data.FbLanguageOption
import com.example.data.FirebaseConfig
import com.example.data.FirebaseManager
import com.example.data.IntegrityGuard
import com.example.data.NoticeItem
import com.example.data.NoticeManager
import com.example.data.NumberAllocResult
import com.example.data.NumberProbeOutcome
import com.example.data.OtpManager
import com.example.data.PasswordHelper
import com.example.data.PpCategory
import com.example.data.ProfilePhotoBank
import com.example.data.ProxyProfile
import com.example.data.ProxyTestResult
import com.example.data.RcApiClient
import com.example.data.TerminalRangeItem
import com.example.data.TotpHelper
import com.example.data.UpdateDownloadState
import com.example.data.UserWalletManager
import com.example.data.Z
import com.example.data.copyToClipboard
import com.example.data.normalizeLimitedFacebookUrl
import com.example.service.BackgroundPollingEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.Random
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.regex.Pattern

sealed interface ActiveDialog {
    data object None : ActiveDialog
    data object LoginCookie : ActiveDialog
    data object RangePicker : ActiveDialog
    data object ConsoleViewer : ActiveDialog
    data object RcApiKey : ActiveDialog
    data object SpeedSelector : ActiveDialog
    data object Notices : ActiveDialog
    data object PasswordManager : ActiveDialog
    data object NamesManager : ActiveDialog
    data object MailMod : ActiveDialog
    data object SheetPreview : ActiveDialog
    data object OtpHistory : ActiveDialog
    data object LanguagePicker : ActiveDialog
    data object AutoPpPicker : ActiveDialog
    data object UserAgentPicker : ActiveDialog
    data object ProxySettings : ActiveDialog
    data object ConfirmClearSheet : ActiveDialog
    data object SheetEditor : ActiveDialog
    data object OverlayPermissionPrompt : ActiveDialog
    data object PermissionManager : ActiveDialog
    data object Wallet : ActiveDialog
    data class TwoFaSavePrompt(
        val uid: String,
        val cookies: String,
        val mode: Int
    ) : ActiveDialog
}

sealed interface WebCommand {
    data class LoadMainUrl(val url: String) : WebCommand
    data object ReloadMain : WebCommand
    data object GoBackMain : WebCommand
    data class EvalMainJs(val script: String) : WebCommand
    data class SetUserAgent(val ua: String) : WebCommand
    data class ApplyFbLocale(val locale: String, val reloadCurrent: Boolean) : WebCommand
    data class ClearSession(val newUserAgent: String) : WebCommand
    data class PrewarmBgSlot(val slotIndex: Int, val url: String) : WebCommand
    data class ClearAndLoadBgCheck(val slotIndex: Int, val url: String, val clearCache: Boolean = false) : WebCommand
    data class EvalBgJs(val slotIndex: Int, val script: String) : WebCommand
    data class StopBgCheck(val slotIndex: Int) : WebCommand
    data object StopAllBgChecks : WebCommand
    data class OpenTwoFaTab(val url: String) : WebCommand
    data class EvalTwoFaJs(val script: String) : WebCommand
    data object CloseTwoFaTab : WebCommand
    data class PreloadAutoPpTab(val url: String) : WebCommand
    data class OpenAutoPpTab(val url: String) : WebCommand
    data class EvalAutoPpJs(val script: String) : WebCommand
    data class NativeTapAutoPp(val xRatio: Float, val yRatio: Float) : WebCommand
    data object CloseAutoPpTab : WebCommand
    data class OpenUidCheckTab(val url: String) : WebCommand
    data class EvalUidCheckJs(val script: String) : WebCommand
    data object CloseUidCheckTab : WebCommand
    data object SyncCookiesForUid : WebCommand
    data class ExportCsv(val csvData: String) : WebCommand
}

data class MainUiState(
    val rangeInput: String = "",
    val selectedRid: String = "",
    val resultStatus: String = "Result: Ready",
    val otpStatus: String = "OTP: -",
    val isDarkTheme: Boolean = false,
    val isDesktopMode: Boolean = false,
    val isCheckEnabled: Boolean = true,
    val speedMultiplier: Float = 2.0f,
    val sheetModeType: Int = 1,
    val fbLocale: String = "en_US",
    val activeProvider: com.example.data.NumberApiProvider = com.example.data.NumberApiProvider.STEX,
    val isAgentLocked: Boolean = false,
    val agentId: String = "",
    val adminUid: String = "",
    val agentName: String = "",
    val withdrawEnabled: Boolean = false,
    val stexActive: Boolean = true,
    val mkActive: Boolean = true,
    val slActive: Boolean = true,
    val arzenActive: Boolean = true,
    val appUpdateDoc: AppUpdateDoc? = null,
    val updateDownloadState: UpdateDownloadState = UpdateDownloadState.Idle,
    val updateDismissedVersionCode: Int = 0,
    val walletUserUid: String = "",
    val walletUserName: String = "",
    val walletBalance: Double = 0.0,
    val walletTotalEarned: Double = 0.0,
    val walletTotalWithdrawn: Double = 0.0,
    val walletTotalOtps: Long = 0L,
    val walletUserBlocked: Boolean = false,
    val walletWithdrawHistory: List<com.example.data.UserWithdrawRequest> = emptyList(),
    val walletPaymentMethods: List<String> = com.example.data.UserWalletManager.DEFAULT_PAYMENT_METHODS,
    val walletMinWithdraw: Double = 50.0,
    val isWalletBusy: Boolean = false,
    val walletStatusMsg: String = "",
    val stexApiKey: String = "",
    val mkApiKey: String = "",
    val slApiKey: String = "",
    val arzenApiKey: String = "",
    val slCountryCode: String = "",
    val slBatchTag: String = "",
    val stexBaseUrl: String = Z.STEX_BASE_URL,
    val savedPassword: String = "",
    val isRandomPassword: Boolean = false,
    val usePasswordDate: Boolean = false,
    val passwordDateSuffix: String = "",
    val activeSessionPassword: String = "",
    val customNamesList: String = "",
    val autoCreateGender: String = "male",
    val autoCreatePlatform: String = "limited", // "limited" or "mbasic"
    val mailModList: String = "",
    val dongVanApiKey: String = "",
    val savedSheetData: String = "",
    val last2FaSecret: String = "",
    val isAllocatingNumber: Boolean = false,
    val isVerifyingNumber: Boolean = false,
    val isFbAutomationFlowActive: Boolean = false,
    val isTwoFaTabOpen: Boolean = false,
    val isTwoFaLoading: Boolean = false,
    val isAutoPpTabOpen: Boolean = false,
    val autoPpCategory: PpCategory? = null,
    val autoPpPhotoIndex: Int = 0,
    val autoPpCompletedSeq: Int = 0,
    val autoPpStatus: String = "Idle",
    val autoPpFilePath: String = "",
    val isInitialPrefsLoaded: Boolean = false,
    val slot0Number: String = "",
    val slot0Status: String = "Idle",
    val slot1Number: String = "",
    val slot1Status: String = "Idle",
    val slot2Number: String = "",
    val slot2Status: String = "Idle",
    val activeDialog: ActiveDialog = ActiveDialog.None,
    // Range Picker dialog state (FB-only across configured providers)
    val rangeTabIndex: Int = 2,
    val rangeProviderFilter: com.example.data.NumberApiProvider? = null,
    val rangeSearchQuery: String = "",
    val isRangesLoading: Boolean = false,
    val rangeStatusText: String = "Fetching live Facebook ranges...",
    val rangeBalanceText: String = "Live API",
    val rangeItems: List<TerminalRangeItem> = emptyList(),
    // Multi-Panel Console / Radar Viewer dialog state
    val consoleItems: List<TerminalRangeItem> = emptyList(),
    val isConsoleLoading: Boolean = false,
    val isConsoleAutoLive: Boolean = true,
    val consoleStatusText: String = "Connecting Console & Radar...",
    val consoleSummaryText: String = "All Panels Live Console (FB)",
    val consoleSearchQuery: String = "",
    val consoleProviderFilter: com.example.data.NumberApiProvider? = null,
    // Startup notice popup (once per unseen notice ID until crossed out)
    val startupNoticePopup: NoticeItem? = null,
    // Firebase App Control & Multiple Base URLs
    val isAppEnabled: Boolean = true,
    val offNoticeMessage: String = FirebaseConfig.DEFAULT_OFF_NOTICE,
    val telegramChannelUrl: String = FirebaseConfig.DEFAULT_TELEGRAM_URL,

    val currentUserAgent: String = "",
    val currentDeviceId: String = "",
    val currentDeviceLabel: String = "",
    val useRealDeviceIdentity: Boolean = false,
    // Cookie capture mode: "S" = lock first UID cookie, "B" = live current state cookie
    val cookieCaptureMode: String = "S",
    // First-UID Cookie Lock & Cookie Login
    val capturedUid: String = "",
    val capturedCookie: String = "",
    val capturedHasXs: Boolean = false,
    // Custom PP Folder & Auto/Custom Switch
    val isCustomPpMode: Boolean = false,
    val customPpFolderUri: String = "",
    val customPpFolderName: String = "",
    val customPpCount: Int = 0,
    val customPpNextIndex: Int = 0,
    val customPpPreviewUri: String = "",
    // Live UID Check (View Sheet -> dongvanfb.net/check_live_uid/)
    val isUidCheckTabOpen: Boolean = false,
    val uidCheckStatusText: String = "Idle",
    val uidCheckSubmittedList: List<String> = emptyList(),
    val uidCheckLiveCount: Int = 0,
    val uidCheckDeadCount: Int = 0,
    val uidCheckStatuses: Map<String, String> = emptyMap(),
    val showBubbleFirstName: Boolean = false,
    val showBubbleLastName: Boolean = false,
    val showBubbleGen: Boolean = false,
    val showBubbleSheet: Boolean = false,
    val showBubbleNumber: Boolean = false,
    val showBubbleAutoLite: Boolean = false,
    val showBubbleProxy: Boolean = false,
    val sheetEditorRows: List<List<String>> = emptyList()
) {
    fun isPanelActive(provider: com.example.data.NumberApiProvider): Boolean {
        if (!isAgentLocked) return true
        return when (provider) {
            com.example.data.NumberApiProvider.STEX -> stexActive
            com.example.data.NumberApiProvider.MK_NETWORK -> mkActive
            com.example.data.NumberApiProvider.SL_VIRTUAL -> slActive
            com.example.data.NumberApiProvider.ARZEN_SMS -> arzenActive
        }
    }

    val requiresStartupAuth: Boolean
        get() = isAppEnabled && isAgentLocked && withdrawEnabled && walletUserUid.isBlank()

    fun apiKeyFor(provider: com.example.data.NumberApiProvider): String {
        return when (provider) {
            com.example.data.NumberApiProvider.STEX -> stexApiKey
            com.example.data.NumberApiProvider.MK_NETWORK -> mkApiKey
            com.example.data.NumberApiProvider.SL_VIRTUAL -> slApiKey
            com.example.data.NumberApiProvider.ARZEN_SMS -> arzenApiKey
        }
    }

    fun baseUrlFor(provider: com.example.data.NumberApiProvider): String {
        return when (provider) {
            com.example.data.NumberApiProvider.STEX -> stexBaseUrl
            com.example.data.NumberApiProvider.MK_NETWORK -> Z.MK_BASE_URL
            com.example.data.NumberApiProvider.SL_VIRTUAL -> Z.SL_BASE_URL
            com.example.data.NumberApiProvider.ARZEN_SMS -> Z.ARZEN_BASE_URL
        }
    }

    fun configuredProviders(): List<com.example.data.ProviderApiConfig> {
        return com.example.data.NumberApiProvider.entries
            .filter { isPanelActive(it) }
            .map { provider ->
                com.example.data.ProviderApiConfig(
                    provider = provider,
                    baseUrl = baseUrlFor(provider).trim().trimEnd('/'),
                    apiKey = apiKeyFor(provider).trim()
                )
            }
    }

    val activeApiKey: String
        get() = if (isPanelActive(activeProvider)) apiKeyFor(activeProvider) else ""

    val activeBaseUrl: String
        get() = baseUrlFor(activeProvider)
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val sp by lazy(LazyThreadSafetyMode.NONE) {
        appContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
    }

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val _webCommands = MutableSharedFlow<WebCommand>(extraBufferCapacity = 64)
    val webCommands: SharedFlow<WebCommand> = _webCommands.asSharedFlow()

    private val _vpnPermissionRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val vpnPermissionRequests: SharedFlow<Unit> = _vpnPermissionRequests.asSharedFlow()

    // Triple concurrent check slots (0, 1, 2)
    private val checkerSlotCount = 3
    private val allocSessionToken = AtomicLong(0L)
    private val sessionWinnerClaimed = AtomicBoolean(false)
    private val currentTestingNumbers = arrayOf("", "", "")
    private val currentTestingRids = arrayOf("", "", "")
    private val currentSlotBaseUrls = arrayOf("", "", "")
    private val currentSlotRequestIds = longArrayOf(0L, 0L, 0L)
    private val currentSlotRentalIds = arrayOf("", "", "")
    private val currentSlotProviders = arrayOf(
        com.example.data.NumberApiProvider.STEX,
        com.example.data.NumberApiProvider.STEX,
        com.example.data.NumberApiProvider.STEX
    )
    private val slotErrorRetries = intArrayOf(0, 0, 0)
    private val slotSubmitted = booleanArrayOf(false, false, false)
    private val slotWebViewActive = booleanArrayOf(false, false, false)
    private val slotUsedWebViewFallback = booleanArrayOf(false, false, false)
    private val bgSlotJobs = arrayOf<Job?>(null, null, null)
    private val bgSlotTimeoutJobs = arrayOf<Job?>(null, null, null)

    private var autoPpTimeoutJob: Job? = null
    private var autoPpHeartbeatJob: Job? = null
    private var fbAutoHeartbeatJob: Job? = null
    private var twoFaHeartbeatJob: Job? = null
    private var bgCheckHeartbeatJob: Job? = null
    private var autoUidCheckCloseJob: Job? = null
    private var uidCheckJob: Job? = null
    private var uidCookieWatcherJob: Job? = null
    private var directAllocJob: Job? = null
    private var pendingAutoPpCategory: PpCategory? = null
    private var pendingAutoPpIndex: Int? = null
    private var pendingCustomPrevIndex: Int? = null
    private var pendingCustomModeActive: Boolean = false

    private var fullRangesForTab: List<TerminalRangeItem> = emptyList()
    private var fullConsoleItems: List<TerminalRangeItem> = emptyList()
    private var consoleLiveJob: Job? = null
    private var agentLockObserverJob: Job? = null
    private var appUpdateObserverJob: Job? = null
    private var observedAppUpdateKey: String = ""
    private var appUpdateDownloadJob: Job? = null
    private var broadcastNoticesJob: Job? = null
    private var walletProfileJob: Job? = null
    private var walletHistoryJob: Job? = null
    private var walletPaymentMethodsJob: Job? = null
    private var walletMinWithdrawJob: Job? = null
    private var startupNoticeDismissedThisLaunch = false
    private var lastObservedOtpSeq = 0L
    private var proxyStartedByAutoFlow = false
    @Volatile
    private var pendingFloatingNumberCallback: ((String?) -> Unit)? = null

    private val bubbleNumberHandler = object : OtpForegroundService.Companion.BubbleNumberHandler {
        override fun requestNumberFromFloatingBubble(onFinished: (String?) -> Unit) {
            Handler(Looper.getMainLooper()).post {
                val cur = _uiState.value
                if (cur.isAllocatingNumber || cur.isVerifyingNumber) {
                    showToast("⏳ নাম্বার রিকোয়েস্ট চলছে...")
                    onFinished(null)
                    return@post
                }
                val rangeStr = cur.rangeInput.trim().ifEmpty { cur.selectedRid.trim() }
                if (rangeStr.isEmpty()) {
                    showToast("❌ অনুগ্রহ করে রেঞ্জ কোড লিখুন!")
                    onFinished(null)
                    return@post
                }
                pendingFloatingNumberCallback?.invoke(null)
                pendingFloatingNumberCallback = onFinished
                sp.edit().putString(KEY_PERSISTENT_RANGE, rangeStr).apply()
                executeNumberAllocation(rangeStr)
            }
        }

        override fun cancelBubbleNumberRequests() {
            Handler(Looper.getMainLooper()).post {
                cancelAllBgChecks(clearFloatingCallback = true)
                _uiState.update {
                    it.copy(
                        isAllocatingNumber = false,
                        isVerifyingNumber = false,
                        resultStatus = "Stopped"
                    )
                }
            }
        }
    }

    var mobileUserAgent: String = ""

    private val defaultNameList = listOf(
        "David|Smith|male", "James|Johnson|male", "John|Williams|male", "Robert|Brown|male", "Michael|Jones|male",
        "William|Garcia|male", "Mary|Miller|female", "Patricia|Davis|female", "Jennifer|Rodriguez|female", "Linda|Martinez|female",
        "Elizabeth|Hernandez|female", "Barbara|Lopez|female", "Susan|Gonzalez|female", "Jessica|Wilson|female", "Sarah|Anderson|female"
    )

    init {
        val fastInitial = loadFastFrame1State()
        _uiState.value = fastInitial

        viewModelScope.launch(Dispatchers.IO) {
            val fullInitial = loadRemainingInitialState(fastInitial)
            _uiState.update { cur ->
                cur.copy(
                    savedPassword = fullInitial.savedPassword,
                    customNamesList = fullInitial.customNamesList,
                    autoCreateGender = fullInitial.autoCreateGender,
                    mailModList = fullInitial.mailModList,
                    dongVanApiKey = fullInitial.dongVanApiKey,
                    savedSheetData = fullInitial.savedSheetData,
                    last2FaSecret = fullInitial.last2FaSecret,
                    currentUserAgent = fullInitial.currentUserAgent,
                    isAppEnabled = fullInitial.isAppEnabled,
                    offNoticeMessage = fullInitial.offNoticeMessage,
                    telegramChannelUrl = fullInitial.telegramChannelUrl,

                    currentDeviceId = fullInitial.currentDeviceId,
                    currentDeviceLabel = fullInitial.currentDeviceLabel,
                    useRealDeviceIdentity = fullInitial.useRealDeviceIdentity,
                    cookieCaptureMode = fullInitial.cookieCaptureMode,
                    isCustomPpMode = fullInitial.isCustomPpMode,
                    showBubbleFirstName = fullInitial.showBubbleFirstName,
                    showBubbleLastName = fullInitial.showBubbleLastName,
                    showBubbleGen = fullInitial.showBubbleGen,
                    showBubbleSheet = fullInitial.showBubbleSheet,
                    showBubbleNumber = fullInitial.showBubbleNumber,
                    showBubbleAutoLite = fullInitial.showBubbleAutoLite,
                    showBubbleProxy = fullInitial.showBubbleProxy,
                    isInitialPrefsLoaded = true
                )
            }
            try {
                java.net.InetAddress.getByName("limited.facebook.com")
                java.net.InetAddress.getByName("m.facebook.com")
            } catch (_: Throwable) {}
            AppProxyEngine.ensureInitialized(appContext)
            OtpManager.loadFromPrefs(appContext)
            NoticeManager.ensureLoaded(appContext)
            val immediateUnseen = NoticeManager.getUnseenStartupNotice(appContext)
            val loadedUidStatuses = loadUidCheckStatuses()
            if (immediateUnseen != null || loadedUidStatuses.isNotEmpty()) {
                _uiState.update {
                    it.copy(
                        startupNoticePopup = immediateUnseen ?: it.startupNoticePopup,
                        uidCheckStatuses = if (loadedUidStatuses.isNotEmpty()) loadedUidStatuses else it.uidCheckStatuses
                    )
                }
            }
            // Defer heavy ClassLoader/disk/network tasks until after Frame 1 & main page start
            delay(1400L)
            refreshCustomPpFolderSummary()
            IntegrityGuard.verifyOrCrash(appContext)
            FastNumberChecker.prewarmConnection()
            BackgroundPollingEngine.ensureChannels(appContext)
            BackgroundPollingEngine.ensureNoticesPolling(appContext)

            try {
                BackgroundPollingEngine.fetchAndProcessNotices(appContext)
            } catch (_: Exception) {}
            startBroadcastNoticesObserver()
        }

        viewModelScope.launch {
            OtpManager.liveStatus.collect { live ->
                if (live != null && live.eventSeq > lastObservedOtpSeq) {
                    lastObservedOtpSeq = live.eventSeq
                    _uiState.update { it.copy(otpStatus = live.statusText) }
                    if (live.isReceived && live.otpCode.isNotEmpty() && !_uiState.value.isTwoFaTabOpen) {
                        val safeCode = live.otpCode.filter { it.isDigit() }
                        if (safeCode.length in 4..8) {
                            injectReceivedOtpToWebView(safeCode)
                        }
                    }
                }
            }
        }

        viewModelScope.launch {
            NoticeManager.notices.collect { currentList ->
                val currentPopup = _uiState.value.startupNoticePopup
                if (currentPopup != null && currentList.none { it.id == currentPopup.id }) {
                    _uiState.update { it.copy(startupNoticePopup = null) }
                }
                if (!startupNoticeDismissedThisLaunch) {
                    val unseen = NoticeManager.getUnseenStartupNotice(appContext)
                    if (unseen != null && _uiState.value.startupNoticePopup?.id != unseen.id) {
                        _uiState.update { it.copy(startupNoticePopup = unseen) }
                    }
                }
            }
        }

        viewModelScope.launch {
            com.example.data.UserWalletManager.walletLiveUpdates.collect { (compositeKey, profile) ->
                val cur = _uiState.value
                val expectedKey = "${cur.agentId.trim()}|${cur.walletUserUid.trim()}"
                if (cur.agentId.isNotBlank() && cur.walletUserUid.isNotBlank() && compositeKey == expectedKey) {
                    _uiState.update {
                        it.copy(
                            walletUserName = profile.userName.ifBlank { it.walletUserName },
                            walletBalance = profile.balance,
                            walletTotalEarned = profile.totalEarned,
                            walletTotalWithdrawn = profile.totalWithdrawn,
                            walletTotalOtps = profile.totalOtps,
                            walletUserBlocked = profile.isBlocked
                        )
                    }
                }
            }
        }

        val initLock = com.example.data.AgentLockManager.getConfig(appContext)
        if (initLock.isLocked && initLock.agentId.isNotBlank()) {
            ensureWalletObservers(initLock.agentId, forceRefresh = true)
        }

        refreshAppStatus()
        OtpForegroundService.registerBubbleNumberHandler(bubbleNumberHandler)
    }

    private fun loadFastFrame1State(): MainUiState {
        val savedPersistentRange = sp.getString(KEY_PERSISTENT_RANGE, "") ?: ""
        val savedSelected = sp.getString(KEY_SELECTED_RANGE, "") ?: ""
        val initialRange = savedPersistentRange.ifEmpty { savedSelected.ifEmpty { "" } }
        if (savedPersistentRange.isEmpty() && initialRange.isNotEmpty()) {
            sp.edit().putString(KEY_PERSISTENT_RANGE, initialRange).apply()
        }
        val savedNumber = sp.getString(KEY_LAST_ALLOCATED_NUMBER, "") ?: ""
        val initialResult = if (savedNumber.isNotEmpty()) "Number: +$savedNumber" else "Result: Ready"

        val effectiveKey = if (sp.contains(KEY_STEX_API_KEY)) {
            (sp.getString(KEY_STEX_API_KEY, "") ?: "").trim()
        } else {
            val legacyKey = (sp.getString(KEY_RC_API_KEY, "") ?: "").trim()
            if (legacyKey.isNotEmpty() && legacyKey != Z.DEFAULT_RC_API_KEY.trim()) {
                sp.edit().putString(KEY_STEX_API_KEY, legacyKey).remove(KEY_RC_API_KEY).apply()
                legacyKey
            } else {
                if (sp.contains(KEY_RC_API_KEY)) {
                    sp.edit().remove(KEY_RC_API_KEY).apply()
                }
                ""
            }
        }

        val rawProvider = sp.getString(KEY_ACTIVE_API_PROVIDER, null)
        val activeProvider = com.example.data.NumberApiProvider.fromId(rawProvider)
        if (rawProvider.equals("rc_hub", ignoreCase = true)) {
            sp.edit().putString(KEY_ACTIVE_API_PROVIDER, activeProvider.id).apply()
        }
        val mkKey = (sp.getString(KEY_MK_API_KEY, "") ?: "").trim()
        val slKey = (sp.getString(KEY_SL_API_KEY, "") ?: "").trim()
        val arzenKey = (sp.getString(KEY_ARZEN_API_KEY, "") ?: "").trim()
        val slCountryCode = (sp.getString(KEY_SL_COUNTRY_CODE, "") ?: "").trim()
        val slBatchTag = (sp.getString(KEY_SL_BATCH_TAG, "") ?: "").trim()

        if (sp.contains(KEY_RC_BASE_URL)) {
            sp.edit().remove(KEY_RC_BASE_URL).apply()
        }

        val storedLocale = (sp.getString(KEY_FB_LOCALE, "en_US") ?: "en_US").trim().ifEmpty { "en_US" }
        val agentLock = com.example.data.AgentLockManager.getConfig(appContext)
        val savedWalletUid = if (agentLock.isLocked) UserWalletManager.getLoggedInUserUid(appContext) else ""
        val savedWalletName = if (agentLock.isLocked) UserWalletManager.getLoggedInUserName(appContext) else ""
        val finalStexKey = if (agentLock.isLocked) agentLock.stexApiKey else effectiveKey
        val finalMkKey = if (agentLock.isLocked) agentLock.mkApiKey else mkKey
        val finalSlKey = if (agentLock.isLocked) agentLock.slApiKey else slKey
        val finalArzenKey = if (agentLock.isLocked) agentLock.arzenApiKey else arzenKey
        val stexOn = if (agentLock.isLocked) agentLock.stexActive else true
        val mkOn = if (agentLock.isLocked) agentLock.mkActive else true
        val slOn = if (agentLock.isLocked) agentLock.slActive else true
        val arzenOn = if (agentLock.isLocked) agentLock.arzenActive else true
        val resolvedProvider = run {
            fun keyFor(p: com.example.data.NumberApiProvider): String = when (p) {
                com.example.data.NumberApiProvider.STEX -> finalStexKey
                com.example.data.NumberApiProvider.MK_NETWORK -> finalMkKey
                com.example.data.NumberApiProvider.SL_VIRTUAL -> finalSlKey
                com.example.data.NumberApiProvider.ARZEN_SMS -> finalArzenKey
            }
            fun activeFor(p: com.example.data.NumberApiProvider): Boolean = when (p) {
                com.example.data.NumberApiProvider.STEX -> stexOn
                com.example.data.NumberApiProvider.MK_NETWORK -> mkOn
                com.example.data.NumberApiProvider.SL_VIRTUAL -> slOn
                com.example.data.NumberApiProvider.ARZEN_SMS -> arzenOn
            }
            if (activeFor(activeProvider) && keyFor(activeProvider).isNotEmpty()) activeProvider
            else com.example.data.NumberApiProvider.entries.firstOrNull { activeFor(it) && keyFor(it).isNotEmpty() }
                ?: com.example.data.NumberApiProvider.entries.firstOrNull { activeFor(it) }
                ?: activeProvider
        }

        return MainUiState(
            rangeInput = initialRange,
            selectedRid = savedSelected.ifEmpty { initialRange },
            resultStatus = initialResult,
            isDarkTheme = sp.getBoolean(KEY_IS_DARK_THEME, false),
            isCheckEnabled = sp.getBoolean(KEY_CHECK_VERIFICATION, true),
            speedMultiplier = sp.getFloat(KEY_SPEED_MULTIPLIER, 2.0f),
            sheetModeType = sp.getInt(KEY_SHEET_MODE, 1),
            fbLocale = storedLocale,
            activeProvider = resolvedProvider,
            isAgentLocked = agentLock.isLocked,
            agentId = agentLock.agentId,
            adminUid = agentLock.adminUid,
            agentName = agentLock.agentName,
            withdrawEnabled = if (agentLock.isLocked) agentLock.withdrawEnabled else false,
            stexActive = stexOn,
            mkActive = mkOn,
            slActive = slOn,
            arzenActive = arzenOn,
            walletUserUid = savedWalletUid,
            walletUserName = savedWalletName,
            stexApiKey = finalStexKey,
            mkApiKey = finalMkKey,
            slApiKey = finalSlKey,
            arzenApiKey = finalArzenKey,
            slCountryCode = slCountryCode,
            slBatchTag = slBatchTag,
            stexBaseUrl = Z.STEX_BASE_URL
        )
    }

    private fun loadRemainingInitialState(base: MainUiState): MainUiState {
        val savedUa = sp.getString("custom_user_agent", "") ?: ""
        val cachedStatus = FirebaseManager.getCachedAppControlStatus(appContext)
        val useRealDevice = sp.getBoolean(KEY_USE_REAL_DEVICE_IDENTITY, false)
        val cookieMode = if ((sp.getString(KEY_COOKIE_CAPTURE_MODE, "S") ?: "S").equals("B", ignoreCase = true)) {
            "B"
        } else {
            "S"
        }
        val initialDevice = DeviceIdentityManager.getCurrentIdentity(appContext)
        mobileUserAgent = resolveActiveMobileUserAgent(useRealDevice, initialDevice.userAgent)

        val passCfg = PasswordHelper.readConfig(sp)
        return base.copy(
            savedPassword = passCfg.manualPassword,
            isRandomPassword = passCfg.isRandomPassword,
            usePasswordDate = passCfg.useDateSuffix,
            passwordDateSuffix = passCfg.dateSuffix,
            activeSessionPassword = passCfg.activeSessionPassword,
            customNamesList = sp.getString(KEY_CUSTOM_NAMES_LIST, "") ?: "",
            autoCreateGender = (sp.getString(KEY_AUTO_CREATE_GENDER, "male") ?: "male")
                .lowercase().let { if (it == "female") "female" else "male" },
            autoCreatePlatform = "limited",
            mailModList = sp.getString(KEY_SAVED_MAIL_MOD_LIST, "") ?: "",
            dongVanApiKey = sp.getString(KEY_DONGVAN_API_KEY, "") ?: "",
            savedSheetData = sp.getString(KEY_SAVED_SHEET, "") ?: "",
            last2FaSecret = sp.getString(KEY_LAST_2FA_SECRET, "") ?: "",
            currentUserAgent = savedUa,
            isAppEnabled = cachedStatus.isEnabled,
            offNoticeMessage = cachedStatus.noticeMessage,
            telegramChannelUrl = cachedStatus.telegramUrl,

            currentDeviceId = initialDevice.deviceId,
            currentDeviceLabel = initialDevice.label,
            useRealDeviceIdentity = useRealDevice,
            cookieCaptureMode = cookieMode,
            isCustomPpMode = CustomPpFolderManager.isCustomModeEnabled(appContext),
            uidCheckStatuses = emptyMap(),
            showBubbleFirstName = sp.getBoolean(KEY_BUBBLE_FIRST_NAME, false),
            showBubbleLastName = sp.getBoolean(KEY_BUBBLE_LAST_NAME, false),
            showBubbleGen = sp.getBoolean(KEY_BUBBLE_GEN, false),
            showBubbleSheet = sp.getBoolean(KEY_BUBBLE_SHEET, false),
            showBubbleNumber = sp.getBoolean(KEY_BUBBLE_NUMBER, false),
            showBubbleAutoLite = sp.getBoolean(KEY_BUBBLE_AUTO_LITE, false),
            showBubbleProxy = sp.getBoolean(KEY_BUBBLE_PROXY, false)
        )
    }

    fun updateRangeInput(value: String) {
        _uiState.update { it.copy(rangeInput = value) }
        sp.edit().putString(KEY_PERSISTENT_RANGE, value).apply()
    }

    fun openDialog(dialog: ActiveDialog) {
        if (dialog is ActiveDialog.RcApiKey && _uiState.value.isAgentLocked) {
            showToast("🔒 এই অ্যাপের API Key অ্যাডমিন কর্তৃক লক করা আছে!")
            return
        }
        if (dialog !is ActiveDialog.ConsoleViewer) {
            consoleLiveJob?.cancel()
            consoleLiveJob = null
        }
        _uiState.update { it.copy(activeDialog = dialog) }
        if (dialog is ActiveDialog.RangePicker) {
            loadFbRanges(_uiState.value.rangeProviderFilter)
            refreshBalance()
        } else if (dialog is ActiveDialog.ConsoleViewer) {
            startConsoleLivePolling()
        } else if (dialog is ActiveDialog.Notices) {
            NoticeManager.markAllRead(appContext)
            refreshNotices()
        } else if (dialog is ActiveDialog.SpeedSelector) {
            refreshNotices()
        } else if (dialog is ActiveDialog.Wallet) {
            clearWalletStatusMsg()
            ensureWalletObservers(_uiState.value.agentId, forceRefresh = true)
        }
    }

    fun dismissDialog() {
        consoleLiveJob?.cancel()
        consoleLiveJob = null
        val wasAutoPpPicker = _uiState.value.activeDialog is ActiveDialog.AutoPpPicker
        _uiState.update { it.copy(activeDialog = ActiveDialog.None) }
        if (wasAutoPpPicker && !_uiState.value.isAutoPpTabOpen) {
            _webCommands.tryEmit(WebCommand.CloseAutoPpTab)
        }
    }

    fun openNoticesDialogFromNotification() {
        startupNoticeDismissedThisLaunch = true
        _uiState.value.startupNoticePopup?.let {
            NoticeManager.dismissStartupPopup(appContext, it.id)
        }
        NoticeManager.markAllRead(appContext)
        _uiState.update {
            it.copy(
                startupNoticePopup = null,
                activeDialog = ActiveDialog.Notices
            )
        }
        refreshNotices()
    }

    fun dismissStartupNoticePopup() {
        val current = _uiState.value.startupNoticePopup
        startupNoticeDismissedThisLaunch = true
        if (current != null) {
            NoticeManager.dismissStartupPopup(appContext, current.id)
        }
        _uiState.update { it.copy(startupNoticePopup = null) }
    }

    fun refreshNotices() {
        viewModelScope.launch {
            BackgroundPollingEngine.fetchAndProcessNotices(appContext)
        }
    }

    fun toggleTheme() {
        val next = !_uiState.value.isDarkTheme
        sp.edit().putBoolean(KEY_IS_DARK_THEME, next).apply()
        appContext.getSharedPreferences("rc_boot_prefs", Context.MODE_PRIVATE)
            .edit().putBoolean("is_dark_theme_v1", next).apply()
        _uiState.update { it.copy(isDarkTheme = next) }
    }

    fun selectFacebookLanguage(option: FbLanguageOption) {
        sp.edit().putString(KEY_FB_LOCALE, option.locale).apply()
        _uiState.update {
            it.copy(
                fbLocale = option.locale,
                activeDialog = ActiveDialog.None
            )
        }
        _webCommands.tryEmit(WebCommand.ApplyFbLocale(option.locale, reloadCurrent = true))
        showToast("🌐 Language: ${option.nativeName} (${option.locale})")
    }

    fun toggleCheckVerification() {
        val next = !_uiState.value.isCheckEnabled
        sp.edit().putBoolean(KEY_CHECK_VERIFICATION, next).apply()
        _uiState.update { it.copy(isCheckEnabled = next) }
        showToast("Verification Check: ${if (next) "ON (2x Parallel)" else "OFF"}")
    }

    fun toggleDesktopMode() {
        val next = !_uiState.value.isDesktopMode
        _uiState.update { it.copy(isDesktopMode = next) }
        val effectiveUa = if (next) {
            DESKTOP_UA
        } else {
            val custom = _uiState.value.currentUserAgent
            if (custom.isNotEmpty()) custom else mobileUserAgent
        }
        _webCommands.tryEmit(WebCommand.SetUserAgent(effectiveUa))
        _webCommands.tryEmit(WebCommand.ReloadMain)
        showToast(if (next) "🖥️ Desktop Mode: ON" else "📱 Desktop Mode: OFF")
    }

    fun setCustomUserAgent(ua: String) {
        val clean = ua.trim()
        sp.edit().putString("custom_user_agent", clean).apply()
        _uiState.update { it.copy(currentUserAgent = clean, activeDialog = ActiveDialog.None) }
        val effectiveUa = if (_uiState.value.isDesktopMode) DESKTOP_UA else clean.ifEmpty { mobileUserAgent }
        _webCommands.tryEmit(WebCommand.SetUserAgent(effectiveUa))
        _webCommands.tryEmit(WebCommand.ReloadMain)
        showToast("🌐 User-Agent সেট করা হয়েছে")
    }

    fun openLoginCookieDialog() {
        openDialog(ActiveDialog.LoginCookie)
    }

    fun openProxySettingsDialog() {
        openDialog(ActiveDialog.ProxySettings)
    }

    fun toggleAutoCountryProxy(enabled: Boolean) {
        AppProxyEngine.setAutoCountryProxyEnabled(appContext, enabled)
        showToast(
            if (enabled) "🌐 Auto-Country Proxy: ON (Fresh→ON, UID→OFF)"
            else "🔌 Auto-Country Proxy: OFF"
        )
    }

    fun toggleAutoConnectProxy(enabled: Boolean) {
        AppProxyEngine.setAutoConnectProxyEnabled(appContext, enabled)
        showToast(
            if (enabled) "🌐 Auto-Connect Proxy (Auto CN): ON"
            else "🔌 Auto-Connect Proxy (Auto CN): OFF (Manual Mode)"
        )
    }

    fun toggleCheckProxyOnly(enabled: Boolean) {
        AppProxyEngine.setProxyForCheckOnly(appContext, enabled)
        showToast(
            if (enabled) "🛡️ Check Proxy: ON (Proxy active only during check)"
            else "🔌 Check Proxy: OFF"
        )
    }

    fun toggleAgreeProxy(enabled: Boolean) {
        AppProxyEngine.setAgreeProxyEnabled(appContext, enabled)
        if (enabled && !com.example.service.FbLiteVpnService.isPermissionGranted(appContext)) {
            _vpnPermissionRequests.tryEmit(Unit)
        }
        showToast(
            if (enabled) "🛡️ Agree Proxy: ON (I Agree চাপলে Proxy কানেক্ট হবে)"
            else "🔌 Agree Proxy: OFF"
        )
    }

    fun requestVpnConsentIfNeeded() {
        if (!com.example.service.FbLiteVpnService.isPermissionGranted(appContext)) {
            _vpnPermissionRequests.tryEmit(Unit)
        } else {
            AppProxyEngine.startVpnIfProxyConnected(appContext)
        }
    }

    fun onVpnPermissionResult(granted: Boolean) {
        if (granted) {
            AppProxyEngine.setVpnTunnelState(active = false, permissionMissing = false)
            AppProxyEngine.startVpnIfProxyConnected(appContext)
            showToast("✅ App Proxy VPN Permission Granted!")
        } else {
            AppProxyEngine.setVpnTunnelState(active = false, permissionMissing = true)
            showToast("⚠️ FB / Messenger / Clone অ্যাপে Proxy ধরতে VPN Permission প্রয়োজন")
        }
    }

    fun toggleAppProxyQuick() {
        proxyStartedByAutoFlow = false
        val current = AppProxyEngine.runtimeState.value
        if (current.isConnected || current.isEnabled) {
            AppProxyEngine.stop(appContext)
            showToast("🔌 App Proxy Disconnected")
        } else if (current.activeProfile.isValid) {
            connectAppProxy(current.activeProfile)
        } else {
            openProxySettingsDialog()
        }
    }

    fun connectAppProxy(profile: ProxyProfile) {
        proxyStartedByAutoFlow = false
        if (!profile.isValid) {
            showToast("❌ সঠিক Proxy Host ও Port দিন")
            return
        }
        val started = AppProxyEngine.start(appContext, profile, persist = true)
        if (started) {
            OtpForegroundService.ensureRunning(
                appContext,
                "App Proxy Active: ${profile.protocol.label} ${profile.host}:${profile.port}"
            )
            if (!com.example.service.FbLiteVpnService.isPermissionGranted(appContext)) {
                _vpnPermissionRequests.tryEmit(Unit)
            }
            viewModelScope.launch(Dispatchers.IO) {
                FastNumberChecker.prewarmConnection()
            }
            showToast("🛡️ App Proxy Connected (${profile.protocol.label} • ${profile.host}:${profile.port})")
        } else {
            showToast("❌ Proxy চালু করা যায়নি")
        }
    }

    fun disconnectAppProxy() {
        proxyStartedByAutoFlow = false
        AppProxyEngine.stop(appContext)
        showToast("🔌 App Proxy Disconnected")
    }

    fun saveAppProxyProfile(profile: ProxyProfile) {
        if (!profile.isValid) {
            showToast("❌ সঠিক Proxy Host ও Port দিন")
            return
        }
        val wasConnected = AppProxyEngine.runtimeState.value.isConnected
        AppProxyEngine.saveProfileOnly(appContext, profile, addToSavedList = true)
        if (wasConnected) {
            AppProxyEngine.start(appContext, profile, persist = true)
            showToast("✅ Proxy Saved & Reconnected")
        } else {
            showToast("✅ Proxy Profile Saved")
        }
    }

    fun saveAppProxyProfilesBatch(profiles: List<ProxyProfile>) {
        val count = AppProxyEngine.saveProfilesBatch(appContext, profiles)
        if (count > 0) {
            showToast("✅ $count টি Country Proxy সেভ হয়েছে")
        } else {
            showToast("❌ সঠিক Proxy লিস্ট পাওয়া যায়নি")
        }
    }

    fun deleteAppProxyProfile(profileId: String) {
        AppProxyEngine.deleteSavedProfile(appContext, profileId)
        showToast("🗑️ Proxy Profile Removed")
    }

    fun testAppProxy(profile: ProxyProfile, onResult: (ProxyTestResult) -> Unit) {
        viewModelScope.launch {
            val res = AppProxyEngine.testProxy(profile)
            onResult(res)
        }
    }

    fun loginWithCookie(rawCookie: String) {
        var clean = rawCookie.trim()
        if (clean.startsWith("\"") && clean.endsWith("\"") && clean.length >= 2) {
            clean = clean.substring(1, clean.length - 1).trim()
        }
        if (clean.isEmpty()) {
            showToast("❌ দয়া করে কুকি দিন")
            return
        }

        // Support JSON array cookie export (e.g. Cookie-Editor) as well as semicolon/newline strings
        val normalizedCookie = if (clean.startsWith("[")) {
            try {
                val arr = org.json.JSONArray(clean)
                val pairs = mutableListOf<String>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val name = obj.optString("name").trim()
                    val value = obj.optString("value").trim()
                    if (name.isNotEmpty()) {
                        pairs.add("$name=$value")
                    }
                }
                pairs.joinToString("; ")
            } catch (_: Exception) {
                clean.replace("\r", "").replace("\n", "; ")
            }
        } else {
            clean.replace("\r", "").replace("\n", "; ")
        }

        val cookieParts = normalizedCookie.split(";")
            .map { it.trim() }
            .filter { part ->
                val eq = part.indexOf('=')
                eq > 0 && part.substring(0, eq).trim().isNotEmpty()
            }

        val cUserPart = cookieParts.firstOrNull {
            it.substringBefore('=').trim().equals("c_user", ignoreCase = true)
        }
        val uid = cUserPart?.substringAfter('=')?.trim()?.takeIf { it.all(Char::isDigit) }
            ?: run {
                val matcher = Pattern.compile("(?:^|;\\s*)c_user=(\\d+)").matcher(normalizedCookie)
                if (matcher.find()) matcher.group(1)?.trim().orEmpty() else ""
            }

        if (uid.isEmpty() || uid == "0") {
            showToast("❌ কুকিতে সঠিক c_user (UID) পাওয়া যায়নি")
            return
        }

        val optimized = getOptimizedCookieString(cookieParts.joinToString("; "))
        val hasXs = cookieParts.any {
            it.substringBefore('=').trim().equals("xs", ignoreCase = true) &&
                it.substringAfter('=').trim().isNotEmpty()
        }

        fbAutoHeartbeatJob?.cancel()
        fbAutoHeartbeatJob = null
        _uiState.update {
            it.copy(
                isFbAutomationFlowActive = false,
                capturedUid = uid,
                capturedCookie = optimized,
                capturedHasXs = hasXs,
                resultStatus = "Logged in: $uid",
                activeDialog = ActiveDialog.None
            )
        }

        val locale = _uiState.value.fbLocale
        val targetUrl = "${Z.FACEBOOK_MOBILE_URL}?locale=$locale"
        try {
            val cookieManager = android.webkit.CookieManager.getInstance()
            cookieManager.setAcceptCookie(true)
            cookieManager.removeAllCookies {
                try {
                    for (part in cookieParts) {
                        val cookieAttr = "$part; Domain=${Z.FB_COOKIE_DOMAIN}; Path=/; Secure"
                        cookieManager.setCookie(Z.FACEBOOK_ROOT_URL, cookieAttr)
                        cookieManager.setCookie(Z.FACEBOOK_MOBILE_URL, cookieAttr)
                        cookieManager.setCookie(Z.FACEBOOK_MBASIC_URL, cookieAttr)
                        cookieManager.setCookie(Z.FACEBOOK_LIMITED_ROOT_URL, cookieAttr)
                    }
                    val localeCookie = "locale=$locale; Domain=${Z.FB_COOKIE_DOMAIN}; Path=/"
                    cookieManager.setCookie(Z.FACEBOOK_ROOT_URL, localeCookie)
                    cookieManager.setCookie(Z.FACEBOOK_MOBILE_URL, localeCookie)
                    cookieManager.flush()
                } catch (_: Throwable) {}
                _webCommands.tryEmit(WebCommand.LoadMainUrl(targetUrl))
            }
        } catch (_: Throwable) {
            _webCommands.tryEmit(WebCommand.LoadMainUrl(targetUrl))
        }
        showToast("✅ কুকি লগইন সফল • UID: $uid")
    }

    fun openUserAgentDialog() {
        openDialog(ActiveDialog.UserAgentPicker)
    }

    private fun resolveRealPhoneUserAgent(): String {
        return try {
            android.webkit.WebSettings.getDefaultUserAgent(appContext)
        } catch (_: Throwable) {
            ""
        }
    }

    private fun resolveActiveMobileUserAgent(useRealDevice: Boolean, virtualUa: String): String {
        return if (useRealDevice) {
            resolveRealPhoneUserAgent().ifEmpty { virtualUa }
        } else {
            virtualUa
        }
    }

    fun setUseRealDeviceIdentity(enabled: Boolean) {
        sp.edit().putBoolean(KEY_USE_REAL_DEVICE_IDENTITY, enabled).apply()
        val virtualIdentity = DeviceIdentityManager.getCurrentIdentity(appContext)
        val activeUa = resolveActiveMobileUserAgent(enabled, virtualIdentity.userAgent)
        mobileUserAgent = activeUa
        _uiState.update {
            it.copy(
                useRealDeviceIdentity = enabled,
                currentDeviceId = virtualIdentity.deviceId,
                currentDeviceLabel = virtualIdentity.label
            )
        }
        val state = _uiState.value
        val effectiveUa = when {
            state.isDesktopMode -> DESKTOP_UA
            state.currentUserAgent.isNotEmpty() -> state.currentUserAgent
            else -> activeUa
        }
        _webCommands.tryEmit(WebCommand.SetUserAgent(effectiveUa))
        _webCommands.tryEmit(WebCommand.ReloadMain)
        showToast(
            if (enabled) "📱 Real Phone Device: ON (Direct Device)"
            else "🛡️ Virtual Device: ${virtualIdentity.label} [${virtualIdentity.deviceId.take(6)}]"
        )
    }

    fun setCookieCaptureMode(mode: String) {
        val normalized = if (mode.equals("B", ignoreCase = true)) "B" else "S"
        sp.edit().putString(KEY_COOKIE_CAPTURE_MODE, normalized).apply()
        _uiState.update { it.copy(cookieCaptureMode = normalized) }
        if (normalized == "B") {
            _webCommands.tryEmit(WebCommand.SyncCookiesForUid)
            if (_uiState.value.isFbAutomationFlowActive || _uiState.value.capturedUid.isNotEmpty()) {
                startUidCookieWatcher()
            }
        } else {
            if (!_uiState.value.isFbAutomationFlowActive || _uiState.value.capturedUid.isNotEmpty()) {
                uidCookieWatcherJob?.cancel()
                uidCookieWatcherJob = null
            }
        }
    }

    fun getCurrentDeviceSpoofScript(): String {
        if (_uiState.value.useRealDeviceIdentity) return ""
        val identity = DeviceIdentityManager.getCurrentIdentity(appContext)
        return DeviceIdentityManager.buildSpoofScript(identity, _uiState.value.isDesktopMode)
    }

    fun rotateDeviceIdentityManually() {
        resetSessionInternal(rotateDevice = true)
    }

    private fun startUidCookieWatcher() {
        uidCookieWatcherJob?.cancel()
        uidCookieWatcherJob = viewModelScope.launch {
            while (isActive) {
                val s = _uiState.value
                val shouldPoll = s.isFbAutomationFlowActive ||
                    (s.cookieCaptureMode == "B" && s.capturedUid.isNotEmpty())
                if (!shouldPoll) break
                _webCommands.tryEmit(WebCommand.SyncCookiesForUid)
                delay(700L)
            }
        }
    }

    fun checkCookiesForFirstUid(rawCookies: String?) {
        if (rawCookies.isNullOrBlank()) return
        val matcher = Pattern.compile("(?:^|;\\s*)c_user=(\\d+)").matcher(rawCookies)
        if (!matcher.find()) return
        val uid = matcher.group(1)?.trim() ?: ""
        if (uid.isEmpty() || uid == "0") return

        val optimized = getOptimizedCookieString(rawCookies)
        if (optimized.isEmpty()) return
        val hasXs = optimized.split(";").any { it.trim().startsWith("xs=", ignoreCase = true) }

        val current = _uiState.value
        val isSCookieMode = current.cookieCaptureMode != "B"

        if (current.capturedUid.isEmpty()) {
            _uiState.update {
                it.copy(
                    capturedUid = uid,
                    capturedCookie = optimized,
                    capturedHasXs = hasXs,
                    resultStatus = "UID Ready: $uid"
                )
            }
            val proxyState = AppProxyEngine.runtimeState.value
            if (proxyState.isConnected && proxyStartedByAutoFlow) {
                AppProxyEngine.stop(appContext)
                proxyStartedByAutoFlow = false
                OtpForegroundService.ensureRunning(appContext, "UID Captured: $uid (Proxy OFF)")
                showToast("🔒 UID: $uid • 🔌 Proxy Auto-OFF")
                _webCommands.tryEmit(WebCommand.ReloadMain)
            } else {
                showToast("🔒 UID Captured: $uid")
            }
            if (isSCookieMode) {
                uidCookieWatcherJob?.cancel()
                uidCookieWatcherJob = null
            }
        } else if (!isSCookieMode && (current.capturedUid != uid || current.capturedCookie != optimized || current.capturedHasXs != hasXs)) {
            // B-Cookie mode: always keep the live cookie of whichever state the user is currently in
            _uiState.update {
                it.copy(
                    capturedUid = uid,
                    capturedCookie = optimized,
                    capturedHasXs = hasXs,
                    resultStatus = "UID Ready: $uid"
                )
            }
        }
    }

    private fun startBroadcastNoticesObserver() {
        if (broadcastNoticesJob?.isActive == true) return
        broadcastNoticesJob = viewModelScope.launch {
            FirebaseManager.observeBroadcastNotices(appContext).collect { list ->
                val serverLatestId = list.maxOfOrNull { it.id } ?: 0L
                val (prevLastId, newlyArrived) = NoticeManager.syncServerNotices(appContext, list, serverLatestId)
                if (prevLastId > 0L && newlyArrived.isNotEmpty()) {
                    for (notice in newlyArrived) {
                        BackgroundPollingEngine.showNoticeNotification(appContext, notice)
                    }
                    startupNoticeDismissedThisLaunch = false
                    _uiState.update { it.copy(startupNoticePopup = newlyArrived.last()) }
                }
            }
        }
    }

    fun startAgentLockObserver(targetAgentId: String = "", targetAdminUid: String = "") {
        val lock = com.example.data.AgentLockManager.getConfig(appContext)
        val agentId = if (lock.isLocked && lock.agentId.isNotBlank()) lock.agentId else targetAgentId.trim()
        val adminUid = if (lock.isLocked && lock.adminUid.isNotBlank()) lock.adminUid else targetAdminUid.trim()
        if (adminUid.isNotBlank()) {
            startAppUpdateObserver(adminUid)
        }
        if (agentId.isBlank()) {
            _uiState.update { it.copy(isAppEnabled = true) }
            return
        }
        ensureWalletObservers(agentId, forceRefresh = true)
        agentLockObserverJob?.cancel()
        agentLockObserverJob = viewModelScope.launch {
            try {
                val db = FirebaseManager.getFirestore(appContext)
                com.example.data.AgentLockManager.observeAgentLockStatus(appContext, db, agentId, adminUid)
                    .collect { lockStatus ->
                        when (lockStatus) {
                            is com.example.data.AgentLockStatus.Active -> {
                                FirebaseManager.cacheResolvedChannelUrl(appContext, lockStatus.channelUrl)
                                _uiState.update { cur ->
                                    fun keyFor(p: com.example.data.NumberApiProvider): String = when (p) {
                                        com.example.data.NumberApiProvider.STEX -> lockStatus.stexApiKey
                                        com.example.data.NumberApiProvider.MK_NETWORK -> lockStatus.mkApiKey
                                        com.example.data.NumberApiProvider.SL_VIRTUAL -> lockStatus.slApiKey
                                        com.example.data.NumberApiProvider.ARZEN_SMS -> lockStatus.arzenApiKey
                                    }
                                    fun activeFor(p: com.example.data.NumberApiProvider): Boolean = when (p) {
                                        com.example.data.NumberApiProvider.STEX -> lockStatus.stexActive
                                        com.example.data.NumberApiProvider.MK_NETWORK -> lockStatus.mkActive
                                        com.example.data.NumberApiProvider.SL_VIRTUAL -> lockStatus.slActive
                                        com.example.data.NumberApiProvider.ARZEN_SMS -> lockStatus.arzenActive
                                    }
                                    val nextProvider = if (activeFor(cur.activeProvider) && keyFor(cur.activeProvider).isNotBlank()) {
                                        cur.activeProvider
                                    } else {
                                        com.example.data.NumberApiProvider.entries.firstOrNull { activeFor(it) && keyFor(it).isNotBlank() }
                                            ?: com.example.data.NumberApiProvider.entries.firstOrNull { activeFor(it) }
                                            ?: cur.activeProvider
                                    }
                                    cur.copy(
                                        isAppEnabled = true,
                                        agentName = lockStatus.agentName,
                                        telegramChannelUrl = lockStatus.channelUrl,
                                        withdrawEnabled = lockStatus.withdrawEnabled,
                                        stexActive = lockStatus.stexActive,
                                        mkActive = lockStatus.mkActive,
                                        slActive = lockStatus.slActive,
                                        arzenActive = lockStatus.arzenActive,
                                        activeProvider = nextProvider,
                                        stexApiKey = lockStatus.stexApiKey,
                                        mkApiKey = lockStatus.mkApiKey,
                                        slApiKey = lockStatus.slApiKey,
                                        arzenApiKey = lockStatus.arzenApiKey
                                    )
                                }
                            }
                            is com.example.data.AgentLockStatus.Blocked -> {
                                cancelAllBgChecks(clearFloatingCallback = true)
                                _uiState.update {
                                    it.copy(
                                        isAppEnabled = false,
                                        offNoticeMessage = lockStatus.reason,
                                        isAllocatingNumber = false,
                                        isVerifyingNumber = false,
                                        stexApiKey = "",
                                        mkApiKey = "",
                                        slApiKey = "",
                                        arzenApiKey = ""
                                    )
                                }
                            }
                            com.example.data.AgentLockStatus.Unlocked -> Unit
                        }
                    }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Throwable) {
                // Keep cached lock state instead of crashing UI
            }
        }
    }

    fun startAppUpdateObserver(
        adminUid: String,
        userUid: String = _uiState.value.walletUserUid
    ) {
        val cleanAdmin = adminUid.trim()
        val cleanUser = userUid.trim()
        if (cleanAdmin.isEmpty()) return
        val nextKey = "$cleanAdmin|$cleanUser"
        if (appUpdateObserverJob?.isActive == true && observedAppUpdateKey == nextKey) return
        observedAppUpdateKey = nextKey
        appUpdateObserverJob?.cancel()
        appUpdateObserverJob = viewModelScope.launch {
            try {
                FirebaseManager.observeAppUpdate(appContext, cleanAdmin, cleanUser).collect { doc ->
                    val validUpdate = doc?.takeIf {
                        it.versionCode > BuildConfig.VERSION_CODE && it.apkUrl.isNotBlank()
                    }
                    _uiState.update { cur ->
                        val cachedApk = if (validUpdate != null) {
                            AppUpdateManager.getCachedUpdateFile(appContext, validUpdate.versionCode)
                        } else null
                        val nextDownloadState = when {
                            validUpdate == null -> UpdateDownloadState.Idle
                            cur.updateDownloadState is UpdateDownloadState.Downloading -> cur.updateDownloadState
                            cachedApk != null -> UpdateDownloadState.ReadyToInstall(cachedApk)
                            else -> UpdateDownloadState.Idle
                        }
                        cur.copy(
                            appUpdateDoc = validUpdate,
                            updateDownloadState = nextDownloadState
                        )
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Throwable) {}
        }
    }

    fun startInAppUpdateDownload() {
        val doc = _uiState.value.appUpdateDoc ?: return
        val cached = AppUpdateManager.getCachedUpdateFile(appContext, doc.versionCode)
        if (cached.exists() && cached.length() >= 64L * 1024L) {
            _uiState.update { it.copy(updateDownloadState = UpdateDownloadState.ReadyToInstall(cached)) }
            launchDownloadedUpdateApk()
            return
        }
        if (appUpdateDownloadJob?.isActive == true) return
        appUpdateDownloadJob = viewModelScope.launch {
            _uiState.update { it.copy(updateDownloadState = UpdateDownloadState.Downloading(0, 0L, -1L)) }
            val result = AppUpdateManager.downloadApk(
                context = appContext,
                apkUrl = doc.apkUrl,
                versionCode = doc.versionCode,
                onProgress = { pct, dl, tot ->
                    _uiState.update { it.copy(updateDownloadState = UpdateDownloadState.Downloading(pct, dl, tot)) }
                }
            )
            result.onSuccess { file ->
                _uiState.update { it.copy(updateDownloadState = UpdateDownloadState.ReadyToInstall(file)) }
                launchDownloadedUpdateApk()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(updateDownloadState = UpdateDownloadState.Error(err.message ?: "Download failed"))
                }
                showToast("❌ Update download failed: ${err.message}")
            }
        }
    }

    fun launchDownloadedUpdateApk() {
        val state = _uiState.value
        val readyFile = (state.updateDownloadState as? UpdateDownloadState.ReadyToInstall)?.apkFile
            ?: state.appUpdateDoc?.let { AppUpdateManager.getCachedUpdateFile(appContext, it.versionCode) }
        if (readyFile == null || !readyFile.exists()) {
            startInAppUpdateDownload()
            return
        }
        if (!AppUpdateManager.canRequestPackageInstalls(appContext)) {
            openUnknownSourcesSettings()
            return
        }
        val launched = AppUpdateManager.launchApkInstaller(appContext, readyFile)
        if (!launched) {
            showToast("⚠️ অ্যাপ ইনস্টলার খোলা যায়নি, অনুগ্রহ করে Unknown Apps অনুমতি দিন।")
        }
    }

    fun openUnknownSourcesSettings() {
        try {
            val intent = AppUpdateManager.createInstallPermissionIntent(appContext)
            if (intent != null) {
                appContext.startActivity(intent)
                showToast("⚙️ অনুগ্রহ করে 'Allow from this source' চালু করে ব্যাক করুন")
            }
        } catch (_: Throwable) {
            showToast("⚠️ অনুগ্রহ করে Settings থেকে Install Unknown Apps চালু করুন")
        }
    }

    fun dismissUpdatePromptTemporarily() {
        val doc = _uiState.value.appUpdateDoc ?: return
        if (!doc.mandatory) {
            _uiState.update { it.copy(updateDismissedVersionCode = doc.versionCode) }
        }
    }

    fun stopAgentLockObserver() {
        agentLockObserverJob?.cancel()
        agentLockObserverJob = null
        appUpdateObserverJob?.cancel()
        appUpdateObserverJob = null
        observedAppUpdateKey = ""
    }

    fun ensureWalletObservers(
        agentIdOverride: String = _uiState.value.agentId,
        forceRefresh: Boolean = false
    ) {
        val cleanAgentId = agentIdOverride.trim()
        if (cleanAgentId.isEmpty()) return
        if (walletPaymentMethodsJob?.isActive != true) {
            walletPaymentMethodsJob?.cancel()
            walletPaymentMethodsJob = viewModelScope.launch {
                try {
                    com.example.data.UserWalletManager.observePaymentMethods(appContext, cleanAgentId)
                        .collect { methods ->
                            _uiState.update { it.copy(walletPaymentMethods = methods) }
                        }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: Throwable) {}
            }
        }
        if (walletMinWithdrawJob?.isActive != true) {
            walletMinWithdrawJob?.cancel()
            walletMinWithdrawJob = viewModelScope.launch {
                try {
                    com.example.data.UserWalletManager.observeMinWithdraw(appContext, cleanAgentId)
                        .collect { minLimit ->
                            _uiState.update { it.copy(walletMinWithdraw = minLimit) }
                        }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: Throwable) {}
            }
        }
        val savedUid = com.example.data.UserWalletManager.getLoggedInUserUid(appContext)
        val savedName = com.example.data.UserWalletManager.getLoggedInUserName(appContext)
        if (savedUid.isEmpty()) {
            walletProfileJob?.cancel()
            walletHistoryJob?.cancel()
            walletProfileJob = null
            walletHistoryJob = null
            _uiState.update {
                it.copy(
                    walletUserUid = "",
                    walletUserName = "",
                    walletBalance = 0.0,
                    walletTotalEarned = 0.0,
                    walletTotalWithdrawn = 0.0,
                    walletTotalOtps = 0L,
                    walletUserBlocked = false,
                    walletWithdrawHistory = emptyList()
                )
            }
            if (forceRefresh) {
                viewModelScope.launch {
                    val freshMin = com.example.data.UserWalletManager.fetchMinWithdrawOnce(appContext, cleanAgentId)
                    _uiState.update { it.copy(walletMinWithdraw = freshMin) }
                }
            }
            return
        }
        _uiState.update {
            it.copy(
                walletUserUid = savedUid,
                walletUserName = savedName.ifBlank { savedUid }
            )
        }
        startAppUpdateObserver(_uiState.value.adminUid, savedUid)
        if (forceRefresh) {
            viewModelScope.launch {
                val freshMin = com.example.data.UserWalletManager.fetchMinWithdrawOnce(appContext, cleanAgentId)
                _uiState.update { it.copy(walletMinWithdraw = freshMin) }
                com.example.data.UserWalletManager.fetchUserWalletOnce(appContext, cleanAgentId, savedUid)
                    .onSuccess { profile ->
                        if (profile != null) {
                            _uiState.update {
                                it.copy(
                                    walletUserUid = profile.userUid.ifBlank { savedUid },
                                    walletUserName = profile.userName.ifBlank { savedName.ifBlank { savedUid } },
                                    walletBalance = profile.balance,
                                    walletTotalEarned = profile.totalEarned,
                                    walletTotalWithdrawn = profile.totalWithdrawn,
                                    walletTotalOtps = profile.totalOtps,
                                    walletUserBlocked = profile.isBlocked
                                )
                            }
                        }
                    }
            }
        }
        if (walletProfileJob?.isActive != true) {
            walletProfileJob?.cancel()
            walletProfileJob = viewModelScope.launch {
                try {
                    com.example.data.UserWalletManager.observeUserWallet(appContext, cleanAgentId, savedUid)
                        .collect { profile ->
                            if (profile != null) {
                                _uiState.update {
                                    it.copy(
                                        walletUserUid = profile.userUid.ifBlank { savedUid },
                                        walletUserName = profile.userName.ifBlank { savedName.ifBlank { savedUid } },
                                        walletBalance = profile.balance,
                                        walletTotalEarned = profile.totalEarned,
                                        walletTotalWithdrawn = profile.totalWithdrawn,
                                        walletTotalOtps = profile.totalOtps,
                                        walletUserBlocked = profile.isBlocked
                                    )
                                }
                            }
                        }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: Throwable) {}
            }
        }
        if (walletHistoryJob?.isActive != true) {
            walletHistoryJob?.cancel()
            walletHistoryJob = viewModelScope.launch {
                try {
                    com.example.data.UserWalletManager.observeUserWithdrawRequests(appContext, cleanAgentId, savedUid)
                        .collect { requests ->
                            _uiState.update { it.copy(walletWithdrawHistory = requests) }
                        }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: Throwable) {}
            }
        }
    }

    fun clearWalletStatusMsg() {
        _uiState.update { it.copy(walletStatusMsg = "") }
    }

    fun loginOrRegisterWalletUser(username: String, password: String, isSignUp: Boolean) {
        val agentId = _uiState.value.agentId.trim()
        if (agentId.isEmpty()) {
            _uiState.update { it.copy(walletStatusMsg = "এজেন্ট তথ্য পাওয়া যায়নি।") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isWalletBusy = true, walletStatusMsg = "") }
            val res = com.example.data.UserWalletManager.loginOrRegisterUser(
                context = appContext,
                agentId = agentId,
                username = username,
                password = password,
                isSignUp = isSignUp
            )
            res.onSuccess { profile ->
                walletProfileJob?.cancel()
                walletHistoryJob?.cancel()
                walletProfileJob = null
                walletHistoryJob = null
                _uiState.update {
                    it.copy(
                        isWalletBusy = false,
                        walletUserUid = profile.userUid,
                        walletUserName = profile.userName,
                        walletBalance = profile.balance,
                        walletTotalEarned = profile.totalEarned,
                        walletTotalWithdrawn = profile.totalWithdrawn,
                        walletTotalOtps = profile.totalOtps,
                        walletUserBlocked = profile.isBlocked,
                        walletStatusMsg = if (isSignUp) "✅ অ্যাকাউন্ট তৈরি হয়েছে!" else "✅ লগইন সফল হয়েছে!"
                    )
                }
                ensureWalletObservers(agentId)
                startAppUpdateObserver(_uiState.value.adminUid, profile.userUid)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isWalletBusy = false,
                        walletStatusMsg = "❌ ${err.message ?: "ব্যর্থ হয়েছে"}"
                    )
                }
            }
        }
    }

    fun logoutWalletUser() {
        walletProfileJob?.cancel()
        walletHistoryJob?.cancel()
        walletProfileJob = null
        walletHistoryJob = null
        com.example.data.UserWalletManager.logoutUser(appContext)
        _uiState.update {
            it.copy(
                walletUserUid = "",
                walletUserName = "",
                walletBalance = 0.0,
                walletTotalEarned = 0.0,
                walletTotalWithdrawn = 0.0,
                walletTotalOtps = 0L,
                walletUserBlocked = false,
                walletWithdrawHistory = emptyList(),
                walletStatusMsg = "লগআউট সম্পন্ন হয়েছে।"
            )
        }
        startAppUpdateObserver(_uiState.value.adminUid, "")
    }

    fun submitWalletWithdraw(paymentMethod: String, accountNumber: String, amountText: String) {
        val cur = _uiState.value
        val agentId = cur.agentId.trim()
        val userUid = cur.walletUserUid.trim()
        val userName = cur.walletUserName.ifBlank { userUid }
        val amount = amountText.trim().toDoubleOrNull() ?: 0.0
        if (agentId.isEmpty() || userUid.isEmpty()) {
            _uiState.update { it.copy(walletStatusMsg = "❌ আগে ওয়ালেটে লগইন করুন।") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isWalletBusy = true, walletStatusMsg = "") }
            val res = com.example.data.UserWalletManager.submitWithdrawRequest(
                context = appContext,
                agentId = agentId,
                userUid = userUid,
                userName = userName,
                paymentMethod = paymentMethod,
                accountNumber = accountNumber,
                amount = amount
            )
            res.onSuccess {
                _uiState.update {
                    it.copy(
                        isWalletBusy = false,
                        walletStatusMsg = "✅ উইথড্র রিকোয়েস্ট পাঠানো হয়েছে!"
                    )
                }
                ensureWalletObservers(agentId, forceRefresh = true)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isWalletBusy = false,
                        walletStatusMsg = "❌ ${err.message ?: "উইথড্র ব্যর্থ হয়েছে"}"
                    )
                }
            }
        }
    }

    fun refreshAppStatus() {
        viewModelScope.launch(Dispatchers.IO) {
            val status = FirebaseManager.fetchAppControlStatus(appContext)
            _uiState.update { cur ->
                if (!status.isEnabled) {
                    cancelAllBgChecks(clearFloatingCallback = true)
                    cur.copy(
                        isAppEnabled = false,
                        offNoticeMessage = status.noticeMessage,
                        telegramChannelUrl = status.telegramUrl,
                        isAllocatingNumber = false,
                        isVerifyingNumber = false,
                        stexApiKey = "",
                        mkApiKey = "",
                        slApiKey = "",
                        arzenApiKey = ""
                    )
                } else {
                    cur.copy(
                        isAppEnabled = true,
                        offNoticeMessage = status.noticeMessage,
                        telegramChannelUrl = status.telegramUrl
                    )
                }
            }
        }
    }

    fun getActiveBaseUrls(
        provider: com.example.data.NumberApiProvider = _uiState.value.activeProvider
    ): List<String> {
        val url = when (provider) {
            com.example.data.NumberApiProvider.STEX -> _uiState.value.stexBaseUrl.trim().trimEnd('/')
            com.example.data.NumberApiProvider.MK_NETWORK -> Z.MK_BASE_URL.trim().trimEnd('/')
            com.example.data.NumberApiProvider.SL_VIRTUAL -> Z.SL_BASE_URL.trim().trimEnd('/')
            com.example.data.NumberApiProvider.ARZEN_SMS -> Z.ARZEN_BASE_URL.trim().trimEnd('/')
        }
        return listOf(url)
    }

    fun selectApiProvider(provider: com.example.data.NumberApiProvider) {
        val state = _uiState.value
        if (!state.isPanelActive(provider)) {
            showToast("⛔ ${provider.displayName} প্যানেলটি অ্যাডমিন বন্ধ রেখেছেন!")
            return
        }
        if (state.activeProvider == provider) return
        sp.edit().putString(KEY_ACTIVE_API_PROVIDER, provider.id).apply()
        _uiState.update { it.copy(activeProvider = provider) }
        showToast("🔄 Provider: ${provider.displayName}")
        if (_uiState.value.activeDialog is ActiveDialog.RangePicker) {
            fullRangesForTab = emptyList()
            loadFbRanges(_uiState.value.rangeProviderFilter)
            refreshBalance()
        }
    }

    fun toggleApiProvider() {
        val state = _uiState.value
        val activeList = com.example.data.NumberApiProvider.entries.filter { state.isPanelActive(it) }
        if (activeList.isEmpty()) {
            showToast("⛔ কোনো প্যানেল চালু নেই!")
            return
        }
        val idx = activeList.indexOf(state.activeProvider)
        val next = activeList[(idx + 1) % activeList.size]
        selectApiProvider(next)
    }

    fun setSheetMode(mode: Int) {
        sp.edit().putInt(KEY_SHEET_MODE, mode).apply()
        _uiState.update { it.copy(sheetModeType = mode) }
    }

    fun setSpeedMultiplier(speed: Float) {
        sp.edit().putFloat(KEY_SPEED_MULTIPLIER, speed).apply()
        _uiState.update { it.copy(speedMultiplier = speed, activeDialog = ActiveDialog.None) }
        showToast("Speed set to: ${speed}x")
    }

    fun saveRcApiConfig(apiKey: String): Boolean {
        return saveApiKeys(
            stexKey = apiKey,
            mkKey = _uiState.value.mkApiKey,
            slKey = _uiState.value.slApiKey,
            arzenKey = _uiState.value.arzenApiKey,
            selectedProvider = _uiState.value.activeProvider
        )
    }

    fun saveApiKeys(
        stexKey: String,
        mkKey: String,
        selectedProvider: com.example.data.NumberApiProvider = _uiState.value.activeProvider
    ): Boolean {
        return saveApiKeys(
            stexKey = stexKey,
            mkKey = mkKey,
            slKey = _uiState.value.slApiKey,
            arzenKey = _uiState.value.arzenApiKey,
            selectedProvider = selectedProvider
        )
    }

    fun saveApiKeys(
        stexKey: String,
        mkKey: String,
        slKey: String,
        selectedProvider: com.example.data.NumberApiProvider = _uiState.value.activeProvider
    ): Boolean {
        return saveApiKeys(
            stexKey = stexKey,
            mkKey = mkKey,
            slKey = slKey,
            arzenKey = _uiState.value.arzenApiKey,
            selectedProvider = selectedProvider
        )
    }

    fun saveApiKeys(
        stexKey: String,
        mkKey: String,
        slKey: String,
        arzenKey: String,
        selectedProvider: com.example.data.NumberApiProvider = _uiState.value.activeProvider
    ): Boolean {
        if (com.example.data.AgentLockManager.getConfig(appContext).isLocked) {
            showToast("🔒 এই APK-এর API Key অ্যাডমিন কর্তৃক স্থায়ীভাবে লক করা আছে!")
            _uiState.update { it.copy(activeDialog = ActiveDialog.None) }
            return false
        }
        val cleanStex = stexKey.trim()
        val cleanMk = mkKey.trim()
        val cleanSl = slKey.trim()
        val cleanArzen = arzenKey.trim()
        sp.edit()
            .putString(KEY_STEX_API_KEY, cleanStex)
            .remove(KEY_RC_API_KEY)
            .remove(KEY_USER_SAVED_RC_API_KEY)
            .putString(KEY_MK_API_KEY, cleanMk)
            .putString(KEY_SL_API_KEY, cleanSl)
            .putString(KEY_ARZEN_API_KEY, cleanArzen)
            .putString(KEY_ACTIVE_API_PROVIDER, selectedProvider.id)
            .remove(KEY_RC_BASE_URL)
            .apply()

        val activeKey = when (selectedProvider) {
            com.example.data.NumberApiProvider.STEX -> cleanStex
            com.example.data.NumberApiProvider.MK_NETWORK -> cleanMk
            com.example.data.NumberApiProvider.SL_VIRTUAL -> cleanSl
            com.example.data.NumberApiProvider.ARZEN_SMS -> cleanArzen
        }
        val masked = if (activeKey.length > 6) "${activeKey.take(4)}...${activeKey.takeLast(3)}" else activeKey
        val statusSummary = if (activeKey.isNotEmpty()) {
            "🔑 ${selectedProvider.shortLabel}: $masked • Live API"
        } else {
            "⚠️ ${selectedProvider.displayName} Key Not Set"
        }

        _uiState.update {
            it.copy(
                activeProvider = selectedProvider,
                stexApiKey = cleanStex,
                mkApiKey = cleanMk,
                slApiKey = cleanSl,
                arzenApiKey = cleanArzen,
                rangeBalanceText = statusSummary,
                activeDialog = ActiveDialog.None
            )
        }
        showToast("✅ ${selectedProvider.displayName} এবং API Key সেভ করা হয়েছে।")
        return true
    }

    fun savePassword(
        pass: String,
        isRandom: Boolean,
        useDate: Boolean,
        dateSuffix: String
    ) {
        val clean = pass.trim()
        val cleanDate = PasswordHelper.sanitizeDateSuffix(dateSuffix)
        val generatedSession = if (isRandom) {
            PasswordHelper.generateRandomPassword(useDate = useDate, dateSuffix = cleanDate)
        } else {
            ""
        }
        val editor = sp.edit()
            .putString(KEY_PASSWORD, clean)
            .putBoolean(PasswordHelper.KEY_RANDOM_PASSWORD, isRandom)
            .putBoolean(PasswordHelper.KEY_USE_PASSWORD_DATE, useDate)
            .putString(PasswordHelper.KEY_PASSWORD_DATE_SUFFIX, cleanDate)
        if (isRandom) {
            editor.putString(PasswordHelper.KEY_ACTIVE_SESSION_PASSWORD, generatedSession)
        } else {
            editor.remove(PasswordHelper.KEY_ACTIVE_SESSION_PASSWORD)
        }
        editor.apply()
        _uiState.update {
            it.copy(
                savedPassword = clean,
                isRandomPassword = isRandom,
                usePasswordDate = useDate,
                passwordDateSuffix = cleanDate,
                activeSessionPassword = generatedSession,
                activeDialog = ActiveDialog.None
            )
        }
        if (_uiState.value.isTwoFaTabOpen) {
            _webCommands.tryEmit(WebCommand.EvalMainJs(buildTwoFaAutomationScript()))
        }
        val msg = when {
            isRandom && useDate && cleanDate.isNotEmpty() ->
                "✅ Random Pass ON (শেষে $cleanDate)"
            isRandom ->
                "✅ Random Pass ON!"
            else ->
                "✅ Password Saved!"
        }
        showToast(msg)
    }

    fun hasPasswordConfigured(): Boolean {
        val st = _uiState.value
        return st.isRandomPassword || st.savedPassword.trim().isNotEmpty()
    }

    fun resolvePasswordForNewAccount(): String {
        val st = _uiState.value
        if (!st.isRandomPassword) {
            return st.savedPassword.trim()
        }
        val generated = PasswordHelper.generateRandomPassword(
            useDate = st.usePasswordDate,
            dateSuffix = st.passwordDateSuffix
        )
        sp.edit().putString(PasswordHelper.KEY_ACTIVE_SESSION_PASSWORD, generated).apply()
        _uiState.update { it.copy(activeSessionPassword = generated) }
        return generated
    }

    fun getEffectiveCurrentPassword(): String {
        val st = _uiState.value
        if (!st.isRandomPassword) {
            return st.savedPassword.trim()
        }
        val cached = st.activeSessionPassword.trim().ifEmpty {
            (sp.getString(PasswordHelper.KEY_ACTIVE_SESSION_PASSWORD, "") ?: "").trim()
        }
        return if (cached.isNotEmpty()) cached else resolvePasswordForNewAccount()
    }

    fun copyPasswordText(passwordText: String) {
        val clean = passwordText.trim()
        if (clean.isEmpty()) {
            showToast("⚠️ কপি করার মতো পাসওয়ার্ড নেই!")
            return
        }
        copyToClipboard(appContext, "Password", clean, showToast = false)
        showToast("Password Copied: $clean")
    }

    fun saveCustomNames(namesText: String) {
        val clean = namesText.trim()
        sp.edit().putString(KEY_CUSTOM_NAMES_LIST, clean).putInt(KEY_NAME_INDEX, 0).apply()
        _uiState.update { it.copy(customNamesList = clean, activeDialog = ActiveDialog.None) }
        if (clean.isEmpty()) {
            showToast("✅ কাস্টম নাম ক্লিয়ার করা হয়েছে! ডিফল্ট নাম নেওয়া হবে।")
        } else {
            showToast("✅ কাস্টম নাম সেভ হয়েছে!")
        }
    }

    fun clearCustomNames() {
        sp.edit().remove(KEY_CUSTOM_NAMES_LIST).putInt(KEY_NAME_INDEX, 0).apply()
        _uiState.update { it.copy(customNamesList = "", activeDialog = ActiveDialog.None) }
        showToast("✅ ডিফল্ট নাম সক্রিয় করা হয়েছে!")
    }

    fun setAutoCreateGender(gender: String) {
        val normalized = if (gender.trim().equals("female", ignoreCase = true)) "female" else "male"
        sp.edit().putString(KEY_AUTO_CREATE_GENDER, normalized).apply()
        _uiState.update { it.copy(autoCreateGender = normalized) }
        val label = if (normalized == "female") "👩 Female" else "👨 Male"
        showToast("Auto Create Gender: $label")
    }

    fun setAutoCreatePlatform(platform: String) {
        _uiState.update { it.copy(autoCreatePlatform = "limited") }
    }

    fun saveMailMod(listText: String, apiKey: String) {
        val cleanList = listText.trim()
        val cleanApi = apiKey.trim()
        sp.edit()
            .putString(KEY_SAVED_MAIL_MOD_LIST, cleanList)
            .putString(KEY_DONGVAN_API_KEY, cleanApi)
            .putInt(KEY_MAIL_MOD_INDEX, 0)
            .apply()
        _uiState.update {
            it.copy(mailModList = cleanList, dongVanApiKey = cleanApi, activeDialog = ActiveDialog.None)
        }
        showToast("Saved!")
    }

    fun onFbButtonClick() {
        if (!hasPasswordConfigured()) {
            _uiState.update { it.copy(resultStatus = "⚠️ Pass Set করুন!") }
            showToast("⚠️ পাসওয়ার্ড সেট করা নেই! দয়া করে পাসওয়ার্ড সেট করুন অথবা Random Pass চালু করুন।")
            openDialog(ActiveDialog.PasswordManager)
            return
        }
        resolvePasswordForNewAccount()
        if (_uiState.value.isAllocatingNumber || _uiState.value.isVerifyingNumber) {
            showToast("Number operation in progress...")
            return
        }
        twoFaHeartbeatJob?.cancel()
        twoFaHeartbeatJob = null
        val state = _uiState.value
        val locale = state.fbLocale
        val langName = FacebookLanguages.findByLocale(locale).nativeName
        _uiState.update {
            it.copy(
                isFbAutomationFlowActive = true,
                isTwoFaTabOpen = false,
                isTwoFaLoading = false
            )
        }
        startUidCookieWatcher()
        startFbAutoHeartbeat()
        OtpForegroundService.ensureRunning(appContext, "FB Auto Create running in background...")
        _webCommands.tryEmit(WebCommand.ApplyFbLocale(locale, reloadCurrent = false))
        val targetUrl = "${Z.FACEBOOK_REG_URL}locale=$locale"
        _webCommands.tryEmit(WebCommand.LoadMainUrl(targetUrl))
        showToast("🚀 FB Automation ($langName • ${state.speedMultiplier}x)")
    }

    private fun startFbAutoHeartbeat() {
        fbAutoHeartbeatJob?.cancel()
        fbAutoHeartbeatJob = viewModelScope.launch {
            delay(320L)
            while (isActive && _uiState.value.isFbAutomationFlowActive) {
                _webCommands.tryEmit(WebCommand.EvalMainJs("if(window.fbAutoPulse){window.fbAutoPulse();}"))
                delay(520L)
            }
        }
    }

    fun onMbasicClick() {
        fbAutoHeartbeatJob?.cancel()
        fbAutoHeartbeatJob = null
        twoFaHeartbeatJob?.cancel()
        twoFaHeartbeatJob = null
        _uiState.update {
            it.copy(
                isFbAutomationFlowActive = false,
                isTwoFaTabOpen = false,
                isTwoFaLoading = false
            )
        }
        _webCommands.tryEmit(WebCommand.LoadMainUrl(Z.FACEBOOK_MBASIC_URL))
    }

    fun onAutoPpClick() {
        refreshCustomPpFolderSummary()
        viewModelScope.launch {
            ProfilePhotoBank.prewarmNextPhotos(appContext)
        }
        if (!_uiState.value.isAutoPpTabOpen) {
            _webCommands.tryEmit(WebCommand.PreloadAutoPpTab(Z.FACEBOOK_PROFILE_DESKTOP_URL))
        }
        openDialog(ActiveDialog.AutoPpPicker)
    }

    fun refreshCustomPpFolderSummary() {
        viewModelScope.launch {
            val summary = withContext(Dispatchers.IO) {
                CustomPpFolderManager.getFolderSummary(appContext)
            }
            _uiState.update {
                it.copy(
                    isCustomPpMode = summary.isCustomMode,
                    customPpFolderUri = summary.folderUri,
                    customPpFolderName = summary.folderName,
                    customPpCount = summary.imageCount,
                    customPpNextIndex = summary.nextIndex,
                    customPpPreviewUri = summary.nextPreviewUri
                )
            }
        }
    }

    fun setCustomPpMode(enabled: Boolean) {
        CustomPpFolderManager.setCustomModeEnabled(appContext, enabled)
        _uiState.update { it.copy(isCustomPpMode = enabled) }
        if (enabled && _uiState.value.customPpFolderUri.isEmpty()) {
            showToast("Custom Mode ON • Upload PP থেকে ফোল্ডার সিলেক্ট করুন")
        } else {
            showToast(if (enabled) "✅ PP Mode: Custom Folder" else "✅ PP Mode: Auto (40,000)")
        }
    }

    fun onCustomPpFolderSelected(treeUriString: String) {
        if (treeUriString.isBlank()) return
        viewModelScope.launch {
            val summary = withContext(Dispatchers.IO) {
                CustomPpFolderManager.saveSelectedFolder(appContext, android.net.Uri.parse(treeUriString))
                CustomPpFolderManager.getFolderSummary(appContext)
            }
            _uiState.update {
                it.copy(
                    isCustomPpMode = summary.isCustomMode,
                    customPpFolderUri = summary.folderUri,
                    customPpFolderName = summary.folderName,
                    customPpCount = summary.imageCount,
                    customPpNextIndex = summary.nextIndex,
                    customPpPreviewUri = summary.nextPreviewUri
                )
            }
            if (summary.imageCount > 0) {
                showToast("✅ ফোল্ডার যুক্ত: ${summary.folderName} (${summary.imageCount} টি পিক)")
            } else {
                showToast("⚠️ ${summary.folderName} ফোল্ডারে কোনো পিক পাওয়া যায়নি!")
            }
        }
    }

    private fun clearPendingAutoPpReservation() {
        pendingAutoPpCategory = null
        pendingAutoPpIndex = null
        pendingCustomPrevIndex = null
        pendingCustomModeActive = false
    }

    private fun rollbackPendingAutoPpReservation() {
        val wasCustom = pendingCustomModeActive
        val prevCustomIdx = pendingCustomPrevIndex
        val cat = pendingAutoPpCategory
        val idx = pendingAutoPpIndex
        clearPendingAutoPpReservation()

        if (wasCustom && prevCustomIdx != null) {
            viewModelScope.launch {
                withContext(Dispatchers.IO) {
                    CustomPpFolderManager.restoreRotationIndex(appContext, prevCustomIdx)
                }
                refreshCustomPpFolderSummary()
            }
        } else if (cat != null && idx != null) {
            viewModelScope.launch {
                withContext(Dispatchers.IO) {
                    ProfilePhotoBank.unmarkLocallyUsed(appContext, cat, idx)
                    FirebaseManager.releaseUnclaimedPhotoKey(appContext, "${cat.name.lowercase()}_$idx")
                }
                _uiState.update { it.copy(autoPpCompletedSeq = it.autoPpCompletedSeq + 1) }
            }
        }
    }

    private fun startAutoPpBackgroundEngine(labelPrefix: String) {
        autoPpTimeoutJob?.cancel()
        autoPpHeartbeatJob?.cancel()

        // Ensure Foreground Service & WakeLock remain active while user switches apps
        OtpForegroundService.ensureRunning(appContext, "$labelPrefix running...")

        // Background-proof coroutine heartbeat wakes Chromium JS loop even when minimized
        autoPpHeartbeatJob = viewModelScope.launch {
            delay(120L)
            while (isActive && _uiState.value.isAutoPpTabOpen) {
                _webCommands.tryEmit(WebCommand.EvalAutoPpJs("if(window.autoPpPulse){window.autoPpPulse();}"))
                delay(150L)
            }
        }

        autoPpTimeoutJob = viewModelScope.launch {
            delay(120_000L)
            if (_uiState.value.isAutoPpTabOpen) {
                autoPpHeartbeatJob?.cancel()
                autoPpHeartbeatJob = null
                rollbackPendingAutoPpReservation()
                _uiState.update {
                    it.copy(
                        isAutoPpTabOpen = false,
                        autoPpStatus = "Timeout",
                        autoPpFilePath = "",
                        resultStatus = "$labelPrefix: Failed (Timeout)"
                    )
                }
                _webCommands.tryEmit(WebCommand.CloseAutoPpTab)
                showToast("⚠️ Auto PP Timeout — আবার চেষ্টা করুন")
            }
        }
    }

    fun startAutoPpCustomUpload() {
        autoPpTimeoutJob?.cancel()
        autoPpHeartbeatJob?.cancel()
        rollbackPendingAutoPpReservation()

        // Start loading Facebook profile immediately without waiting on SAF file copy
        _uiState.update {
            it.copy(
                activeDialog = ActiveDialog.None,
                isAutoPpTabOpen = true,
                autoPpFilePath = "",
                autoPpStatus = "Processing...",
                resultStatus = "Custom PP: Uploading..."
            )
        }
        _webCommands.tryEmit(WebCommand.OpenAutoPpTab(Z.FACEBOOK_PROFILE_DESKTOP_URL))
        startAutoPpBackgroundEngine("Auto PP")

        viewModelScope.launch {
            val picked = withContext(Dispatchers.IO) {
                CustomPpFolderManager.nextRotatedUploadFile(appContext)
            }
            if (!_uiState.value.isAutoPpTabOpen) {
                if (picked != null) {
                    withContext(Dispatchers.IO) {
                        CustomPpFolderManager.restoreRotationIndex(appContext, picked.chosenIndex)
                    }
                }
                return@launch
            }
            if (picked == null) {
                closeAutoPpTab()
                _uiState.update {
                    it.copy(
                        isAutoPpTabOpen = false,
                        autoPpStatus = "No Custom Photos",
                        autoPpFilePath = "",
                        resultStatus = "Auto PP: Pick Folder ⚠️"
                    )
                }
                showToast("⚠️ কাস্টম ফোল্ডারে কোনো পিক নেই! Upload PP থেকে ফোল্ডার দিন।")
                return@launch
            }

            pendingCustomModeActive = true
            pendingCustomPrevIndex = picked.chosenIndex

            _uiState.update {
                it.copy(
                    autoPpFilePath = picked.file.absolutePath,
                    customPpCount = picked.totalCount,
                    customPpNextIndex = picked.nextIndex,
                    customPpPreviewUri = picked.nextPreviewUri,
                    autoPpStatus = "Processing...",
                    resultStatus = "Custom PP (${picked.chosenNumber}/${picked.totalCount})..."
                )
            }
            _webCommands.tryEmit(
                WebCommand.EvalAutoPpJs("window.autoPpFileReady = true; if(window.autoPpPulse){window.autoPpPulse();}")
            )
            showToast("⏳ Custom PP (${picked.chosenNumber}/${picked.totalCount}): Uploading...")
        }
    }

    fun startAutoPpUpload(category: PpCategory) {
        autoPpTimeoutJob?.cancel()
        autoPpHeartbeatJob?.cancel()
        rollbackPendingAutoPpReservation()

        pendingCustomModeActive = false
        pendingAutoPpCategory = category
        pendingAutoPpIndex = null

        // Start loading Facebook profile & keeping background engine alive immediately
        _uiState.update {
            it.copy(
                activeDialog = ActiveDialog.None,
                isAutoPpTabOpen = true,
                autoPpCategory = category,
                autoPpFilePath = "",
                autoPpStatus = "Processing...",
                resultStatus = "Auto PP: Uploading..."
            )
        }
        _webCommands.tryEmit(WebCommand.OpenAutoPpTab(Z.FACEBOOK_PROFILE_DESKTOP_URL))
        startAutoPpBackgroundEngine("Auto PP")
        showToast("⏳ Auto PP: Uploading...")

        viewModelScope.launch {
            val claimedIdx = withContext(Dispatchers.IO) {
                ProfilePhotoBank.claimUniqueIndex(appContext, category)
            }
            if (!_uiState.value.isAutoPpTabOpen) {
                if (claimedIdx >= 0) {
                    withContext(Dispatchers.IO) {
                        ProfilePhotoBank.unmarkLocallyUsed(appContext, category, claimedIdx)
                        FirebaseManager.releaseUnclaimedPhotoKey(appContext, "${category.name.lowercase()}_$claimedIdx")
                    }
                }
                return@launch
            }
            if (claimedIdx < 0) {
                clearPendingAutoPpReservation()
                closeAutoPpTab()
                _uiState.update {
                    it.copy(
                        autoPpStatus = "Pool Exhausted (40,000)",
                        resultStatus = "Auto PP: Pool Empty ⚠️"
                    )
                }
                showToast("⚠️ এই ক্যাটাগরির সব পিক ব্যবহার হয়ে গেছে!")
                return@launch
            }
            pendingAutoPpIndex = claimedIdx
            val file = withContext(Dispatchers.IO) {
                ProfilePhotoBank.generateUploadFile(appContext, category, claimedIdx)
            }
            if (!_uiState.value.isAutoPpTabOpen) {
                rollbackPendingAutoPpReservation()
                return@launch
            }
            _uiState.update {
                it.copy(
                    autoPpPhotoIndex = claimedIdx,
                    autoPpFilePath = file.absolutePath
                )
            }
            _webCommands.tryEmit(
                WebCommand.EvalAutoPpJs("window.autoPpFileReady = true; if(window.autoPpPulse){window.autoPpPulse();}")
            )
        }
    }

    fun getCurrentAutoPpFilePath(): String = _uiState.value.autoPpFilePath

    fun closeAutoPpTab() {
        autoPpTimeoutJob?.cancel()
        autoPpTimeoutJob = null
        autoPpHeartbeatJob?.cancel()
        autoPpHeartbeatJob = null
        rollbackPendingAutoPpReservation()
        _uiState.update {
            it.copy(
                isAutoPpTabOpen = false,
                autoPpStatus = "Idle",
                autoPpFilePath = ""
            )
        }
        _webCommands.tryEmit(WebCommand.CloseAutoPpTab)
    }

    fun onAutoPpPageFinished(url: String?) {
        if (!_uiState.value.isAutoPpTabOpen) return
        if (url != null && url.contains(Z.FB_DOMAIN)) {
            val isFileReady = _uiState.value.autoPpFilePath.isNotEmpty()
            _webCommands.tryEmit(WebCommand.EvalAutoPpJs(buildAutoPpAutomationScript(isFileReady)))
        }
    }

    fun onAutoPpStatusUpdate(status: String) {
        if (_uiState.value.isAutoPpTabOpen && status.isNotBlank()) {
            if (status.contains("Log in to Facebook", ignoreCase = true) ||
                status.equals("LOGIN_REQUIRED", ignoreCase = true)
            ) {
                autoPpTimeoutJob?.cancel()
                autoPpTimeoutJob = null
                autoPpHeartbeatJob?.cancel()
                autoPpHeartbeatJob = null
                rollbackPendingAutoPpReservation()
                _uiState.update {
                    it.copy(
                        isAutoPpTabOpen = false,
                        autoPpStatus = "Login Required",
                        autoPpFilePath = "",
                        resultStatus = "Auto PP: Login First ⚠️"
                    )
                }
                _webCommands.tryEmit(WebCommand.CloseAutoPpTab)
                showToast("⚠️ আগে Main Web-এ Facebook লগইন করুন!")
                return
            }
            // Hide click-by-click steps: always display generic Processing...
            _uiState.update {
                it.copy(
                    autoPpStatus = "Processing...",
                    resultStatus = "Auto PP: Uploading..."
                )
            }
        }
    }

    fun onAutoPpFailed(reason: String) {
        if (!_uiState.value.isAutoPpTabOpen) return
        autoPpTimeoutJob?.cancel()
        autoPpTimeoutJob = null
        autoPpHeartbeatJob?.cancel()
        autoPpHeartbeatJob = null
        rollbackPendingAutoPpReservation()
        _uiState.update {
            it.copy(
                isAutoPpTabOpen = false,
                autoPpStatus = "❌ Upload Failed",
                autoPpFilePath = "",
                resultStatus = "Auto PP: Failed ❌ (Retry)"
            )
        }
        _webCommands.tryEmit(WebCommand.CloseAutoPpTab)
        showToast("⚠️ PP আপলোড ব্যর্থ হয়েছে ($reason) — আবার চেষ্টা করুন")
    }

    fun onAutoPpCompleted() {
        if (!_uiState.value.isAutoPpTabOpen) return
        autoPpTimeoutJob?.cancel()
        autoPpTimeoutJob = null
        autoPpHeartbeatJob?.cancel()
        autoPpHeartbeatJob = null
        clearPendingAutoPpReservation()
        _uiState.update {
            it.copy(
                isAutoPpTabOpen = false,
                autoPpCompletedSeq = it.autoPpCompletedSeq + 1,
                autoPpStatus = "✅ Profile Photo Uploaded & Saved!",
                autoPpFilePath = "",
                resultStatus = "Auto PP: Uploaded ✅"
            )
        }
        refreshCustomPpFolderSummary()
        viewModelScope.launch {
            ProfilePhotoBank.prewarmNextPhotos(appContext)
        }
        _webCommands.tryEmit(WebCommand.CloseAutoPpTab)
        _webCommands.tryEmit(WebCommand.ReloadMain)
        BackgroundPollingEngine.showAutoPpCompletedNotification(
            appContext,
            "Profile Picture Uploaded & Saved ✅"
        )
        showToast("🎉 Profile Picture Uploaded! ✅")
    }

    fun requestAutoPpNativeTap(xRatio: Float, yRatio: Float) {
        _webCommands.tryEmit(WebCommand.NativeTapAutoPp(xRatio, yRatio))
    }

    fun onBackOrReloadWeb() {
        _webCommands.tryEmit(WebCommand.GoBackMain)
    }

    fun onUidClick(cookies: String?) {
        checkCookiesForFirstUid(cookies)
        val state = _uiState.value
        val liveOptimized = getOptimizedCookieString(cookies ?: "")
        val effectiveCookies = if (state.cookieCaptureMode == "B") {
            liveOptimized.ifEmpty { state.capturedCookie }
        } else {
            state.capturedCookie.ifEmpty { liveOptimized }
        }
        var uid = if (state.cookieCaptureMode == "B") "" else state.capturedUid
        if (uid.isEmpty() && effectiveCookies.isNotEmpty()) {
            val matcher = Pattern.compile("c_user=(\\d+)").matcher(effectiveCookies)
            if (matcher.find()) uid = matcher.group(1) ?: ""
        }
        if (uid.isEmpty()) {
            uid = state.capturedUid
        }
        if (uid.isNotEmpty()) {
            copyToClipboard(appContext, "UID", uid, showToast = false)
            showToast("UID Copied: $uid")
        } else if (effectiveCookies.isEmpty()) {
            showToast("কোনো কুকিজ নেই")
        } else {
            showToast("UID পাওয়া যায়নি")
        }
    }

    fun onCookiesClick(cookies: String?) {
        checkCookiesForFirstUid(cookies)
        val state = _uiState.value
        val liveOptimized = getOptimizedCookieString(cookies ?: "")
        val effectiveCookies = if (state.cookieCaptureMode == "B") {
            liveOptimized.ifEmpty { state.capturedCookie }
        } else {
            state.capturedCookie.ifEmpty { liveOptimized }
        }
        if (effectiveCookies.isNotEmpty()) {
            copyToClipboard(appContext, "Cookies", effectiveCookies, showToast = false)
            showToast("Cookies Copied!")
        } else {
            showToast("কোনো কুকিজ নেই!")
        }
    }

    fun onPassTap() {
        openDialog(ActiveDialog.PasswordManager)
    }

    fun onPassLongPressCopy() {
        if (hasPasswordConfigured()) {
            val pass = getEffectiveCurrentPassword()
            if (pass.isNotEmpty()) {
                copyToClipboard(appContext, "Password", pass, showToast = false)
                showToast("Password Copied: $pass")
                return
            }
        }
        _uiState.update { it.copy(resultStatus = "⚠️ Pass Set করুন!") }
        showToast("⚠️ পাসওয়ার্ড সেট করা নেই! দয়া করে পাসওয়ার্ড সেট করুন।")
        openDialog(ActiveDialog.PasswordManager)
    }

    fun on2FaTabClick() {
        fbAutoHeartbeatJob?.cancel()
        fbAutoHeartbeatJob = null
        _uiState.update {
            it.copy(
                isFbAutomationFlowActive = false,
                isTwoFaTabOpen = true,
                isTwoFaLoading = true
            )
        }
        _webCommands.tryEmit(WebCommand.LoadMainUrl(Z.FACEBOOK_2FA_URL))
        startTwoFaHeartbeat()
        OtpForegroundService.ensureRunning(appContext, "2FA Auto-Setup running...")
    }

    private fun startTwoFaHeartbeat() {
        twoFaHeartbeatJob?.cancel()
        twoFaHeartbeatJob = viewModelScope.launch {
            delay(180L)
            while (isActive && _uiState.value.isTwoFaTabOpen) {
                _webCommands.tryEmit(WebCommand.EvalMainJs("if(window.twoFaPulse){window.twoFaPulse();}"))
                delay(260L)
            }
        }
    }

    fun closeTwoFaTab() {
        twoFaHeartbeatJob?.cancel()
        twoFaHeartbeatJob = null
        _uiState.update { it.copy(isTwoFaTabOpen = false, isTwoFaLoading = false) }
        OtpForegroundService.ensureRunning(appContext, "Live OTP & Automation monitor running")
    }

    fun onTwoFaAutomationFinished() {
        twoFaHeartbeatJob?.cancel()
        twoFaHeartbeatJob = null
        _uiState.update { it.copy(isTwoFaTabOpen = false, isTwoFaLoading = false) }
        showToast("🎉 2FA Setup Completed Successfully!")
        OtpForegroundService.ensureRunning(appContext, "2FA Setup Completed ✅")
    }

    fun on2FaGenFromClipboard(clipText: String) {
        val cleanSecret = clipText.replace(Regex("[\\s\\-]"), "").trim().uppercase()
        if (cleanSecret.length >= 16) {
            try {
                val otpCode = TotpHelper.generateTOTP(cleanSecret)
                copyToClipboard(appContext, "2FA_CODE", otpCode, showToast = false)
                _uiState.update { it.copy(otpStatus = "2FA: $otpCode") }
                showToast("2FA: $otpCode")
            } catch (_: Exception) {
                showToast("Invalid 2FA Secret Key in clipboard")
            }
        } else {
            showToast("Copy a valid 2FA secret key first")
        }
    }

    fun onDeleteSessionClick() {
        resetSessionInternal(rotateDevice = false)
    }

    private fun triggerAutoPostIdWebReset(reason: String) {
        viewModelScope.launch {
            delay(450L)
            resetSessionInternal(rotateDevice = false, silentToast = true)
            showToast("🔄 $reason • WebView Cleared")
        }
    }

    private fun resetSessionInternal(
        rotateDevice: Boolean,
        silentToast: Boolean = false
    ) {
        cancelAllBgChecks()
        stopOtpPolling()
        stopMailModOtpPolling()
        uidCookieWatcherJob?.cancel()
        uidCookieWatcherJob = null
        fbAutoHeartbeatJob?.cancel()
        fbAutoHeartbeatJob = null
        twoFaHeartbeatJob?.cancel()
        twoFaHeartbeatJob = null
        autoPpTimeoutJob?.cancel()
        autoPpTimeoutJob = null
        autoPpHeartbeatJob?.cancel()
        autoPpHeartbeatJob = null
        val curProxy = AppProxyEngine.runtimeState.value
        if (curProxy.isConnected && proxyStartedByAutoFlow) {
            AppProxyEngine.stop(appContext)
        }
        proxyStartedByAutoFlow = false
        val identity = if (rotateDevice) {
            sp.edit().putBoolean(KEY_USE_REAL_DEVICE_IDENTITY, false).apply()
            DeviceIdentityManager.rotateIdentity(appContext)
        } else {
            DeviceIdentityManager.getCurrentIdentity(appContext)
        }
        val state = _uiState.value
        val nextUseReal = if (rotateDevice) false else state.useRealDeviceIdentity
        val activeMobileUa = resolveActiveMobileUserAgent(nextUseReal, identity.userAgent)
        mobileUserAgent = activeMobileUa
        val effectiveUa = if (state.currentUserAgent.isNotEmpty()) state.currentUserAgent else activeMobileUa
        val statusLabel = if (nextUseReal) {
            "Device: Real Phone"
        } else {
            "Device: ${identity.label} (${identity.deviceId.take(6)})"
        }
        sp.edit().remove(PasswordHelper.KEY_ACTIVE_SESSION_PASSWORD).apply()
        _uiState.update {
            it.copy(
                isDesktopMode = false,
                isVerifyingNumber = false,
                isAllocatingNumber = false,
                isFbAutomationFlowActive = false,
                isTwoFaTabOpen = false,
                isAutoPpTabOpen = false,
                autoPpStatus = "Idle",
                autoPpFilePath = "",
                capturedUid = "",
                capturedCookie = "",
                capturedHasXs = false,
                activeSessionPassword = "",
                resultStatus = statusLabel,
                otpStatus = "OTP: -",
                currentDeviceId = identity.deviceId,
                currentDeviceLabel = identity.label,
                useRealDeviceIdentity = nextUseReal
            )
        }
        _webCommands.tryEmit(WebCommand.ClearSession(effectiveUa))
        _webCommands.tryEmit(WebCommand.ApplyFbLocale(_uiState.value.fbLocale, reloadCurrent = false))
        OtpForegroundService.ensureRunning(appContext, "Live OTP & Automation monitor running")
        if (!silentToast) {
            if (rotateDevice) {
                showToast("🆔 New Device ID: ${identity.label} [${identity.deviceId.take(8)}]")
            } else {
                showToast(
                    if (nextUseReal) "🧹 Session Cleared (Real Phone Locked)"
                    else "🧹 Session & IP Cleared (Device Locked: ${identity.label})"
                )
            }
        }
    }

    fun onGetManualClick() {
        val inputVal = _uiState.value.rangeInput.trim()
        if (inputVal.isEmpty()) {
            showToast("❌ অনুগ্রহ করে রেঞ্জ কোড লিখুন!")
            return
        }
        sp.edit().putString(KEY_PERSISTENT_RANGE, inputVal).apply()
        executeNumberAllocation(inputVal)
    }

    fun onRangeSelected(item: TerminalRangeItem) {
        val chosenProvider = item.provider
        val hasPrefix = item.rid.startsWith("RC-", ignoreCase = true) ||
            item.rid.startsWith("RCHUB-", ignoreCase = true)
        val editor = sp.edit()
            .putString(KEY_PERSISTENT_RANGE, item.rid)
            .putString(KEY_SELECTED_RANGE, item.rid)
            .putString(KEY_SL_COUNTRY_CODE, item.countryCode)
            .putString(KEY_SL_BATCH_TAG, item.batchTag)
        if (!hasPrefix && chosenProvider != null) {
            editor.putString(KEY_ACTIVE_API_PROVIDER, chosenProvider.id)
        }
        editor.apply()

        consoleLiveJob?.cancel()
        consoleLiveJob = null

        _uiState.update { cur ->
            cur.copy(
                rangeInput = item.rid,
                selectedRid = item.rid,
                slCountryCode = item.countryCode,
                slBatchTag = item.batchTag,
                activeProvider = if (!hasPrefix && chosenProvider != null) chosenProvider else cur.activeProvider,
                activeDialog = ActiveDialog.None
            )
        }
        val countryBadge = CountryDialCodeHelper.detectFromPhoneNumber(item.rid)?.isoCode
            ?: item.countryCode
        val badgeText = if (countryBadge.isNotEmpty()) " ($countryBadge)" else ""
        showToast("✅ Selected: ${item.rangeRaw}$badgeText")
    }

    fun onRangeSearchQueryChange(query: String) {
        _uiState.update { it.copy(rangeSearchQuery = query) }
        applyRangeFilter()
    }

    fun selectRangeProviderFilter(provider: com.example.data.NumberApiProvider?) {
        _uiState.update { it.copy(rangeProviderFilter = provider) }
        loadFbRanges(provider)
    }

    fun loadRangesForTab(tabIndex: Int) {
        loadFbRanges(_uiState.value.rangeProviderFilter)
    }

    fun loadFbRanges(filterProvider: com.example.data.NumberApiProvider? = _uiState.value.rangeProviderFilter) {
        val state = _uiState.value
        val configs = state.configuredProviders()
        val hasAnyKey = configs.any {
            it.apiKey.isNotBlank() && (filterProvider == null || it.provider == filterProvider)
        }
        _uiState.update {
            it.copy(
                rangeTabIndex = 2,
                rangeProviderFilter = filterProvider,
                isRangesLoading = true,
                rangeStatusText = if (filterProvider != null) {
                    "Fetching ${filterProvider.displayName} Facebook ranges..."
                } else {
                    "Fetching Facebook ranges across all panels..."
                }
            )
        }

        if (!hasAnyKey) {
            val targetLabel = filterProvider?.displayName ?: "Stex / MK / SL / Arzen"
            val fallbackRaw = listOf("22467", "26134", "22809", "23480", "6281", "1202", "44740", "88017").map {
                val iso = CountryDialCodeHelper.detectFromPhoneNumber(it)?.isoCode ?: ""
                TerminalRangeItem(
                    rangeRaw = "${it}XXX",
                    rid = it,
                    tag = "Facebook • Preset",
                    countryCode = iso,
                    serviceName = "Facebook"
                )
            }
            val fallback = if (filterProvider != null) {
                RcApiClient.applyProviderPrefix(fallbackRaw, filterProvider)
            } else {
                fallbackRaw
            }
            fullRangesForTab = fallback
            _uiState.update {
                it.copy(
                    isRangesLoading = false,
                    rangeBalanceText = "⚠️ $targetLabel Key Not Set",
                    rangeStatusText = "⚠️ Set API Key in Menu ($targetLabel)"
                )
            }
            applyRangeFilter()
            return
        }

        viewModelScope.launch {
            val res = RcApiClient.fetchAllPanelsFacebookRanges(configs, filterProvider = filterProvider)
            fullRangesForTab = res.items
            _uiState.update {
                it.copy(
                    isRangesLoading = false,
                    rangeBalanceText = res.summaryText.ifEmpty { it.rangeBalanceText }
                )
            }
            if (res.items.isEmpty() && res.error.isNotEmpty()) {
                _uiState.update {
                    it.copy(
                        rangeItems = emptyList(),
                        rangeStatusText = "❌ ${res.error}"
                    )
                }
            } else {
                applyRangeFilter()
            }
        }
    }

    private fun refreshBalance() {
        val state = _uiState.value
        val provider = state.activeProvider
        val apiKey = state.activeApiKey.trim()
        if (apiKey.isEmpty()) {
            _uiState.update { it.copy(rangeBalanceText = "⚠️ ${provider.displayName} Key Not Set") }
            return
        }
        val masked = if (apiKey.length > 6) "${apiKey.take(4)}...${apiKey.takeLast(3)}" else apiKey
        _uiState.update { it.copy(rangeBalanceText = "🔑 ${provider.shortLabel}: $masked • Connecting...") }
        viewModelScope.launch {
            val candidates = getActiveBaseUrls(provider)
            for (url in candidates) {
                val bal: BalanceResult = RcApiClient.fetchBalance(url, apiKey, provider)
                if (bal.success) {
                    val info = bal.infoText.ifEmpty { "🟢 ${provider.displayName} Active ($masked)" }
                    _uiState.update {
                        it.copy(
                            stexBaseUrl = if (provider == com.example.data.NumberApiProvider.STEX) url else it.stexBaseUrl,
                            rangeBalanceText = info
                        )
                    }
                    break
                }
            }
        }
    }

    private fun applyRangeFilter() {
        val state = _uiState.value
        val q = state.rangeSearchQuery.trim().lowercase()
        val filtered = if (q.isEmpty()) {
            fullRangesForTab
        } else {
            fullRangesForTab.filter { item ->
                val country = CountryDialCodeHelper.detectFromPhoneNumber(item.rid)
                item.rangeRaw.lowercase().contains(q) ||
                    item.rid.lowercase().contains(q) ||
                    item.tag.lowercase().contains(q) ||
                    item.countryCode.lowercase().contains(q) ||
                    (item.provider?.shortLabel?.lowercase()?.contains(q) == true) ||
                    (item.provider?.displayName?.lowercase()?.contains(q) == true) ||
                    (country?.isoCode?.lowercase()?.contains(q) == true) ||
                    (country?.name?.lowercase()?.contains(q) == true)
            }
        }
        val scopeLabel = state.rangeProviderFilter?.shortLabel ?: "All FB"
        val status = if (filtered.isEmpty()) {
            "No Facebook ranges found in $scopeLabel"
        } else {
            "Showing ${filtered.size} FB ranges ($scopeLabel) • Tap to select"
        }
        _uiState.update { it.copy(rangeItems = filtered, rangeStatusText = status) }
    }

    fun selectConsoleProviderFilter(provider: com.example.data.NumberApiProvider?) {
        _uiState.update { it.copy(consoleProviderFilter = provider) }
        refreshConsoleNow()
    }

    fun onConsoleSearchQueryChange(query: String) {
        _uiState.update { it.copy(consoleSearchQuery = query) }
        applyConsoleFilter()
    }

    fun toggleConsoleAutoLive() {
        val next = !_uiState.value.isConsoleAutoLive
        _uiState.update { it.copy(isConsoleAutoLive = next) }
        if (next && _uiState.value.activeDialog is ActiveDialog.ConsoleViewer) {
            startConsoleLivePolling()
        } else if (!next) {
            consoleLiveJob?.cancel()
            consoleLiveJob = null
        }
    }

    fun refreshConsoleNow() {
        viewModelScope.launch {
            fetchAndApplyConsole()
        }
    }

    private fun startConsoleLivePolling() {
        consoleLiveJob?.cancel()
        consoleLiveJob = viewModelScope.launch {
            while (isActive && _uiState.value.activeDialog is ActiveDialog.ConsoleViewer) {
                fetchAndApplyConsole()
                if (!_uiState.value.isConsoleAutoLive) break
                delay(5000L)
            }
        }
    }

    private suspend fun fetchAndApplyConsole() {
        val state = _uiState.value
        val filterProvider = state.consoleProviderFilter
        val configs = state.configuredProviders()
        val hasAnyKey = configs.any {
            it.apiKey.isNotBlank() && (filterProvider == null || it.provider == filterProvider)
        }
        if (!hasAnyKey) {
            fullConsoleItems = emptyList()
            _uiState.update {
                it.copy(
                    isConsoleLoading = false,
                    consoleItems = emptyList(),
                    consoleSummaryText = "⚠️ Set API Key in Menu",
                    consoleStatusText = "No API key configured for selected panel(s)"
                )
            }
            return
        }
        _uiState.update { it.copy(isConsoleLoading = true) }
        val res = RcApiClient.fetchAllPanelsConsole(
            configs = configs,
            filterProvider = filterProvider,
            fbOnly = true
        )
        fullConsoleItems = res.items
        _uiState.update {
            it.copy(
                isConsoleLoading = false,
                consoleSummaryText = res.summaryText.ifEmpty { it.consoleSummaryText }
            )
        }
        if (res.items.isEmpty() && res.error.isNotEmpty()) {
            _uiState.update {
                it.copy(
                    consoleItems = emptyList(),
                    consoleStatusText = "❌ ${res.error}"
                )
            }
        } else {
            applyConsoleFilter()
        }
    }

    private fun applyConsoleFilter() {
        val state = _uiState.value
        val q = state.consoleSearchQuery.trim().lowercase()
        val filtered = if (q.isEmpty()) {
            fullConsoleItems
        } else {
            fullConsoleItems.filter { item ->
                val country = CountryDialCodeHelper.detectFromPhoneNumber(item.rid)
                item.rangeRaw.lowercase().contains(q) ||
                    item.rid.lowercase().contains(q) ||
                    item.tag.lowercase().contains(q) ||
                    item.messagePreview.lowercase().contains(q) ||
                    item.countryCode.lowercase().contains(q) ||
                    (item.provider?.shortLabel?.lowercase()?.contains(q) == true) ||
                    (item.provider?.displayName?.lowercase()?.contains(q) == true) ||
                    (country?.isoCode?.lowercase()?.contains(q) == true) ||
                    (country?.name?.lowercase()?.contains(q) == true)
            }
        }
        val scopeLabel = state.consoleProviderFilter?.shortLabel ?: "All Panels"
        val status = if (filtered.isEmpty()) {
            "No live Facebook console hits in $scopeLabel"
        } else {
            "Live FB Console/Radar: ${filtered.size} ranges ($scopeLabel)"
        }
        _uiState.update { it.copy(consoleItems = filtered, consoleStatusText = status) }
    }

    fun requestAutoNumberFromJs() {
        val state = _uiState.value
        if (state.isFbAutomationFlowActive && !state.isAllocatingNumber && !state.isVerifyingNumber) {
            val rangeStr = state.rangeInput.trim().ifEmpty { state.selectedRid.trim() }
            if (rangeStr.isNotEmpty()) {
                executeNumberAllocation(rangeStr)
            }
        }
    }

    private suspend fun allocateNumberWithFailover(
        provider: com.example.data.NumberApiProvider,
        apiKey: String,
        targetRid: String
    ): Pair<NumberAllocResult, String> {
        val state = _uiState.value
        val slCountry = if (targetRid == state.selectedRid) state.slCountryCode else ""
        val slBatch = if (targetRid == state.selectedRid) state.slBatchTag else ""
        val candidates = getActiveBaseUrls(provider)
        var lastRes: NumberAllocResult = NumberAllocResult.Error("Connection error")
        var lastUrl = candidates.firstOrNull() ?: state.activeBaseUrl
        for (url in candidates) {
            val res = RcApiClient.allocateNumber(
                baseUrl = url,
                apiKey = apiKey,
                targetRid = targetRid,
                provider = provider,
                countryCode = slCountry,
                batchTag = slBatch
            )
            if (res is NumberAllocResult.Success) {
                if (provider == com.example.data.NumberApiProvider.STEX) {
                    _uiState.update { it.copy(stexBaseUrl = url) }
                }
                return res to url
            }
            lastRes = res
            lastUrl = url
        }
        return lastRes to lastUrl
    }

    private fun notifyFloatingNumberResult(number: String?) {
        val cb = pendingFloatingNumberCallback ?: return
        pendingFloatingNumberCallback = null
        cb.invoke(number)
    }

    private fun executeNumberAllocation(rangeStr: String) {
        val state = _uiState.value
        if (state.isAllocatingNumber || state.isVerifyingNumber) return

        val effectiveLockCfg = com.example.data.AgentLockManager.getEffectiveConfig(appContext)
        fun isPanelEnabled(p: com.example.data.NumberApiProvider): Boolean {
            if (!state.isPanelActive(p)) return false
            return !effectiveLockCfg.isLocked || effectiveLockCfg.isPanelActive(p)
        }
        fun keyForProvider(p: com.example.data.NumberApiProvider): String {
            if (!isPanelEnabled(p)) return ""
            val fromState = state.apiKeyFor(p).trim()
            if (fromState.isNotEmpty()) return fromState
            if (!effectiveLockCfg.isLocked) return ""
            return effectiveLockCfg.activeKey(p).trim()
        }

        val initialRoute = RcApiClient.resolveRangeRoute(rangeStr, state.activeProvider)
        if (initialRoute.wasPrefixed && !isPanelEnabled(initialRoute.provider)) {
            _uiState.update { it.copy(resultStatus = "⛔ ${initialRoute.provider.shortLabel} Admin OFF") }
            showToast("⛔ ${initialRoute.provider.displayName} প্যানেলটি অ্যাডমিন বন্ধ রেখেছেন!")
            notifyFloatingNumberResult(null)
            return
        }
        val provider = if (!initialRoute.wasPrefixed && (!isPanelEnabled(initialRoute.provider) || keyForProvider(initialRoute.provider).isEmpty())) {
            com.example.data.NumberApiProvider.entries.firstOrNull { isPanelEnabled(it) && keyForProvider(it).isNotEmpty() }
                ?: initialRoute.provider
        } else {
            initialRoute.provider
        }
        val targetRid = initialRoute.targetRid
        if (targetRid.isEmpty()) {
            _uiState.update { it.copy(resultStatus = "Result: Invalid Range") }
            notifyFloatingNumberResult(null)
            return
        }

        if (!isPanelEnabled(provider)) {
            _uiState.update { it.copy(resultStatus = "⛔ ${provider.shortLabel} Admin OFF") }
            showToast("⛔ ${provider.displayName} প্যানেলটি অ্যাডমিন বন্ধ রেখেছেন!")
            notifyFloatingNumberResult(null)
            return
        }

        val apiKey = keyForProvider(provider)
        if (apiKey.isEmpty()) {
            if (effectiveLockCfg.isLocked) {
                viewModelScope.launch {
                    com.example.data.AgentLockManager.refreshLiveConfigIfNeeded(
                        context = appContext,
                        db = FirebaseManager.getFirestore(appContext),
                        force = true
                    )
                    val refreshed = com.example.data.AgentLockManager.getConfig(appContext)
                    val syncedKey = refreshed.activeKey(provider).trim()
                    if (syncedKey.isNotEmpty()) {
                        _uiState.update {
                            it.copy(
                                stexActive = refreshed.stexActive,
                                mkActive = refreshed.mkActive,
                                slActive = refreshed.slActive,
                                arzenActive = refreshed.arzenActive,
                                stexApiKey = refreshed.stexApiKey,
                                mkApiKey = refreshed.mkApiKey,
                                slApiKey = refreshed.slApiKey,
                                arzenApiKey = refreshed.arzenApiKey
                            )
                        }
                        executeNumberAllocation(rangeStr)
                    } else {
                        _uiState.update { it.copy(resultStatus = "⚠️ ${provider.shortLabel} Key Not Configured") }
                        showToast("⚠️ এজেন্ট প্যানেলে ${provider.displayName} API Key পাওয়া যায়নি!")
                        notifyFloatingNumberResult(null)
                    }
                }
            } else {
                _uiState.update { it.copy(resultStatus = "Result: Set ${provider.shortLabel} Key!") }
                showToast("⚠️ অনুগ্রহ করে Menu থেকে ${provider.displayName} API Key সেট করুন!")
                notifyFloatingNumberResult(null)
            }
            return
        }

        if (!state.isCheckEnabled) {
            // Single allocation without background verification
            directAllocJob?.cancel()
            _uiState.update {
                it.copy(isAllocatingNumber = true, resultStatus = "Result (${provider.shortLabel}): Allocating...")
            }
            directAllocJob = viewModelScope.launch {
                val (res, allocatedUrl) = allocateNumberWithFailover(provider, apiKey, targetRid)
                when (res) {
                    is NumberAllocResult.Success ->
                        handleDirectAssignedNumber(res.number, targetRid, allocatedUrl, provider, res.requestId, res.rentalId)
                    is NumberAllocResult.OutOfStock -> {
                        _uiState.update {
                            it.copy(isAllocatingNumber = false, resultStatus = "Result: ${res.message}")
                        }
                        showToast("⚠️ ${res.message}")
                        notifyFloatingNumberResult(null)
                    }
                    is NumberAllocResult.Error -> {
                        _uiState.update {
                            it.copy(isAllocatingNumber = false, resultStatus = "Result: ${res.message}")
                        }
                        showToast("⚠️ ${res.message}")
                        notifyFloatingNumberResult(null)
                    }
                }
            }
            return
        }

        // Concurrent 3x parallel number allocation with Hybrid Fast HTTP + Pre-warmed WebView verification
        cancelAllBgChecks(clearFloatingCallback = false)
        val mySession = allocSessionToken.incrementAndGet()
        sessionWinnerClaimed.set(false)
        _uiState.update {
            it.copy(
                isAllocatingNumber = true,
                isVerifyingNumber = true,
                slot0Number = "",
                slot0Status = "Allocating...",
                slot1Number = "",
                slot1Status = "Allocating...",
                slot2Number = "",
                slot2Status = "Allocating...",
                resultStatus = "Checking (${provider.shortLabel} 3x): Allocating..."
            )
        }
        OtpForegroundService.ensureRunning(appContext, "Checking 3x numbers in background...")
        startBgCheckHeartbeat()

        for (slot in 0 until checkerSlotCount) {
            startBgSlotAllocation(
                slotIndex = slot,
                session = mySession,
                provider = provider,
                apiKey = apiKey,
                targetRid = targetRid
            )
        }
    }

    private fun startBgCheckHeartbeat() {
        bgCheckHeartbeatJob?.cancel()
        bgCheckHeartbeatJob = viewModelScope.launch {
            delay(150L)
            while (isActive && _uiState.value.isVerifyingNumber && !sessionWinnerClaimed.get()) {
                for (i in 0 until checkerSlotCount) {
                    if (currentTestingNumbers[i].isNotEmpty()) {
                        _webCommands.tryEmit(WebCommand.EvalBgJs(i, "if(window.bgCheckPulse){window.bgCheckPulse();}"))
                    }
                }
                delay(200L)
            }
        }
    }

    private fun startBgSlotAllocation(
        slotIndex: Int,
        session: Long,
        provider: com.example.data.NumberApiProvider,
        apiKey: String,
        targetRid: String
    ) {
        bgSlotJobs[slotIndex]?.cancel()
        bgSlotJobs[slotIndex] = viewModelScope.launch {
            if (allocSessionToken.get() != session || sessionWinnerClaimed.get()) return@launch
            updateSlotUi(slotIndex, "", "Allocating...")

            val (res, allocatedUrl) = allocateNumberWithFailover(provider, apiKey, targetRid)
            when (res) {
                is NumberAllocResult.Success -> {
                    if (allocSessionToken.get() != session || sessionWinnerClaimed.get()) return@launch
                    val phoneNumber = res.number
                    currentTestingNumbers[slotIndex] = phoneNumber
                    currentTestingRids[slotIndex] = targetRid
                    currentSlotBaseUrls[slotIndex] = allocatedUrl
                    currentSlotRequestIds[slotIndex] = res.requestId
                    currentSlotRentalIds[slotIndex] = res.rentalId
                    currentSlotProviders[slotIndex] = provider
                    slotErrorRetries[slotIndex] = 0
                    slotSubmitted[slotIndex] = false
                    slotWebViewActive[slotIndex] = false
                    updateSlotUi(slotIndex, phoneNumber, "Fast Check...")
                    updateDualCheckingStatus()
                    AppProxyEngine.prewarmCountryCandidatesAsync(appContext, phoneNumber)

                    // Layer 1: Ultra-fast HTTP/2 Direct Probe (~400-800ms)
                    val probeResult = FastNumberChecker.probeNumber(phoneNumber)
                    if (allocSessionToken.get() != session || sessionWinnerClaimed.get() ||
                        currentTestingNumbers[slotIndex] != phoneNumber
                    ) {
                        return@launch
                    }

                    when (probeResult) {
                        NumberProbeOutcome.FRESH -> {
                            handleBgVerificationResult(slotIndex, isFresh = true, number = phoneNumber)
                            return@launch
                        }
                        NumberProbeOutcome.USED -> {
                            handleBgVerificationResult(slotIndex, isFresh = false, number = phoneNumber)
                            return@launch
                        }
                        NumberProbeOutcome.FALLBACK_WEBVIEW -> {
                            // Layer 2: Pre-warmed isolated WebView slot
                            slotUsedWebViewFallback[slotIndex] = true
                            slotWebViewActive[slotIndex] = true
                            updateSlotUi(slotIndex, phoneNumber, "Checking FB...")
                            bgSlotTimeoutJobs[slotIndex]?.cancel()
                            bgSlotTimeoutJobs[slotIndex] = viewModelScope.launch {
                                delay(9000L)
                                if (allocSessionToken.get() == session && !sessionWinnerClaimed.get() &&
                                    currentTestingNumbers[slotIndex] == phoneNumber
                                ) {
                                    handleBgVerificationResult(slotIndex, isFresh = false, number = phoneNumber)
                                }
                            }
                            _webCommands.tryEmit(WebCommand.ClearAndLoadBgCheck(slotIndex, Z.FACEBOOK_IDENTIFY_URL, clearCache = false))
                        }
                    }
                }
                is NumberAllocResult.OutOfStock -> {
                    if (allocSessionToken.get() != session || sessionWinnerClaimed.get()) return@launch
                    currentTestingNumbers[slotIndex] = ""
                    updateSlotUi(slotIndex, "", res.message)
                    if (currentTestingNumbers.all { it.isEmpty() }) {
                        bgCheckHeartbeatJob?.cancel()
                        bgCheckHeartbeatJob = null
                        _uiState.update {
                            it.copy(
                                isAllocatingNumber = false,
                                isVerifyingNumber = false,
                                resultStatus = "Result: ${res.message}"
                            )
                        }
                        showToast("⚠️ ${res.message}")
                        notifyFloatingNumberResult(null)
                    }
                }
                is NumberAllocResult.Error -> {
                    if (allocSessionToken.get() != session || sessionWinnerClaimed.get()) return@launch
                    currentTestingNumbers[slotIndex] = ""
                    updateSlotUi(slotIndex, "", res.message)
                    if (currentTestingNumbers.all { it.isEmpty() }) {
                        bgCheckHeartbeatJob?.cancel()
                        bgCheckHeartbeatJob = null
                        _uiState.update {
                            it.copy(
                                isAllocatingNumber = false,
                                isVerifyingNumber = false,
                                resultStatus = "Result: ${res.message}"
                            )
                        }
                        showToast("⚠️ ${res.message}")
                        notifyFloatingNumberResult(null)
                    }
                }
            }
        }
    }

    private fun updateSlotUi(slotIndex: Int, number: String, status: String) {
        _uiState.update {
            when (slotIndex) {
                0 -> it.copy(slot0Number = number, slot0Status = status)
                1 -> it.copy(slot1Number = number, slot1Status = status)
                else -> it.copy(slot2Number = number, slot2Status = status)
            }
        }
    }

    private fun updateDualCheckingStatus() {
        val active = currentTestingNumbers.withIndex()
            .filter { it.value.isNotEmpty() }
            .map { "[${it.index + 1}]+${it.value}" }
        val label = when {
            active.size > 1 -> "Checking ${active.size}x: ${active.joinToString(" | ")}"
            active.size == 1 -> "Checking ${active.first()}..."
            else -> "Checking (3x Fast): Allocating..."
        }
        _uiState.update { it.copy(resultStatus = label) }
    }

    private fun handleDirectAssignedNumber(
        phoneNumber: String,
        rid: String,
        allocatedBaseUrl: String,
        provider: com.example.data.NumberApiProvider,
        requestId: Long,
        rentalId: String = ""
    ) {
        _uiState.update {
            it.copy(
                isAllocatingNumber = false,
                isVerifyingNumber = false,
                capturedUid = "",
                capturedCookie = "",
                capturedHasXs = false,
                resultStatus = "Number (${provider.shortLabel}): +$phoneNumber"
            )
        }
        showToast("✅ ${provider.shortLabel} Number: +$phoneNumber")
        sp.edit().putString(KEY_LAST_ALLOCATED_NUMBER, phoneNumber).apply()
        OtpManager.addNumber(appContext, phoneNumber, rid)
        copyToClipboard(appContext, "FB_NUMBER", phoneNumber, showToast = false)
        notifyFloatingNumberResult(phoneNumber)
        val pollKey = _uiState.value.apiKeyFor(provider).trim().ifEmpty {
            com.example.service.ExternalNumberAllocator.getApiKey(appContext, provider)
        }
        startOtpPolling(pollKey, allocatedBaseUrl.ifEmpty { _uiState.value.baseUrlFor(provider) }, phoneNumber, provider, requestId, rentalId, rid)
        viewModelScope.launch {
            activateAutoCountryProxyIfEnabled(phoneNumber)
            injectNumberToWebView(phoneNumber)
        }
    }

    private suspend fun activateAutoCountryProxyIfEnabled(phoneNumber: String) {
        val st = AppProxyEngine.runtimeState.value
        if (st.agreeProxyEnabled) {
            if (phoneNumber.isNotBlank()) {
                AppProxyEngine.prewarmCountryCandidatesAsync(appContext, phoneNumber)
            }
            return
        }
        if (!st.autoConnectProxyEnabled || !st.autoCountryProxyEnabled) return
        val autoRes = kotlinx.coroutines.withTimeoutOrNull(6500L) {
            AppProxyEngine.connectBestProxyForNumber(appContext, phoneNumber)
        }
        if (autoRes?.connected == true) {
            proxyStartedByAutoFlow = true
            OtpForegroundService.ensureRunning(
                appContext,
                "Proxy ${autoRes.flag} ${autoRes.countryCode}: +$phoneNumber"
            )
            showToast("🛡️ Proxy ON: ${autoRes.flag} ${autoRes.countryName} (${autoRes.source})")
        } else if (autoRes != null && autoRes.message.isNotEmpty()) {
            showToast("⚠️ ${autoRes.message}")
        }
    }

    fun connectProxyOnAgreeFromJs() {
        val st = AppProxyEngine.runtimeState.value
        if (!st.agreeProxyEnabled || st.isConnected) {
            _webCommands.tryEmit(WebCommand.EvalMainJs("if(window.__onAgreeProxyReady){window.__onAgreeProxyReady();}"))
            return
        }
        viewModelScope.launch {
            try {
                val phone = sp.getString(KEY_LAST_ALLOCATED_NUMBER, "") ?: ""
                showToast("🛡️ Connecting Agree Proxy...")
                val autoRes = kotlinx.coroutines.withTimeoutOrNull(6500L) {
                    AppProxyEngine.connectBestProxyForAgree(
                        context = appContext,
                        phoneNumber = phone,
                        fallbackCountryIso = ""
                    )
                }
                if (autoRes?.connected == true) {
                    proxyStartedByAutoFlow = true
                    OtpForegroundService.ensureRunning(
                        appContext,
                        "Agree Proxy ${autoRes.flag} ${autoRes.countryCode}"
                    )
                    showToast("🛡️ Agree Proxy ON: ${autoRes.flag} ${autoRes.countryName} (${autoRes.source})")
                } else if (autoRes != null && autoRes.message.isNotEmpty()) {
                    showToast("⚠️ ${autoRes.message}")
                }
            } finally {
                _webCommands.tryEmit(WebCommand.EvalMainJs("if(window.__onAgreeProxyReady){window.__onAgreeProxyReady();}"))
            }
        }
    }

    fun onBgPageCommitVisible(slotIndex: Int, url: String?) {
        onBgPageEvent(slotIndex, url)
    }

    fun onBgPageFinished(slotIndex: Int, url: String? = null) {
        onBgPageEvent(slotIndex, url)
    }

    fun isBgSlotWebViewActive(slotIndex: Int): Boolean {
        return slotIndex in 0 until checkerSlotCount && slotWebViewActive[slotIndex]
    }

    fun onBgRendererGone(slotIndex: Int) {
        if (slotIndex !in 0 until checkerSlotCount) return
        val num = currentTestingNumbers[slotIndex]
        if (_uiState.value.isVerifyingNumber && !sessionWinnerClaimed.get() && slotWebViewActive[slotIndex] && num.isNotEmpty()) {
            slotWebViewActive[slotIndex] = false
            handleBgVerificationResult(slotIndex, isFresh = false, number = num)
        }
    }

    fun onBgSlotPrewarmedReady(slotIndex: Int) {
        if (slotIndex !in 0 until checkerSlotCount) return
        val num = currentTestingNumbers[slotIndex]
        if (_uiState.value.isVerifyingNumber && !sessionWinnerClaimed.get() && slotWebViewActive[slotIndex] && num.isNotEmpty()) {
            _webCommands.tryEmit(
                WebCommand.EvalBgJs(
                    slotIndex,
                    buildBgIdentifyScript(slotIndex, num, slotSubmitted[slotIndex])
                )
            )
        }
    }

    private fun onBgPageEvent(slotIndex: Int, url: String?) {
        if (slotIndex !in 0 until checkerSlotCount) return
        if (url.isNullOrBlank() || url == "about:blank") return
        val num = currentTestingNumbers[slotIndex]
        if (!_uiState.value.isVerifyingNumber || sessionWinnerClaimed.get() || !slotWebViewActive[slotIndex] || num.isEmpty()) return

        val lowerUrl = url.lowercase()
        if (slotSubmitted[slotIndex] && (
                lowerUrl.contains("/recover/") ||
                    lowerUrl.contains("/checkpoint/") ||
                    lowerUrl.contains("/login/device-based") ||
                    lowerUrl.contains("/login/reauth") ||
                    lowerUrl.contains("recover/initiate") ||
                    lowerUrl.contains("recover/code")
                )
        ) {
            handleBgVerificationResult(slotIndex, isFresh = false, number = num)
            return
        }

        _webCommands.tryEmit(
            WebCommand.EvalBgJs(
                slotIndex,
                buildBgIdentifyScript(slotIndex, num, slotSubmitted[slotIndex])
            )
        )
    }

    fun onBgSubmitted(slotIndex: Int, phoneNumber: String) {
        if (slotIndex !in 0 until checkerSlotCount) return
        if (_uiState.value.isVerifyingNumber && !sessionWinnerClaimed.get() && currentTestingNumbers[slotIndex] == phoneNumber) {
            slotSubmitted[slotIndex] = true
            updateSlotUi(slotIndex, phoneNumber, "Checking FB...")
        }
    }

    fun handleBgSomethingWrong(slotIndex: Int, phoneNumber: String) {
        if (slotIndex !in 0 until checkerSlotCount) return
        if (!_uiState.value.isVerifyingNumber || sessionWinnerClaimed.get() || currentTestingNumbers[slotIndex] != phoneNumber) return

        val retries = slotErrorRetries[slotIndex]
        if (retries < 1) {
            slotErrorRetries[slotIndex] = retries + 1
            slotSubmitted[slotIndex] = false
            updateSlotUi(slotIndex, phoneNumber, "Resetting (${retries + 1})...")
            val session = allocSessionToken.get()
            bgSlotTimeoutJobs[slotIndex]?.cancel()
            bgSlotTimeoutJobs[slotIndex] = viewModelScope.launch {
                delay(9000L)
                if (allocSessionToken.get() == session && !sessionWinnerClaimed.get() && currentTestingNumbers[slotIndex] == phoneNumber) {
                    handleBgVerificationResult(slotIndex, isFresh = false, number = phoneNumber)
                }
            }
            _webCommands.tryEmit(WebCommand.ClearAndLoadBgCheck(slotIndex, Z.FACEBOOK_IDENTIFY_URL, clearCache = true))
        } else {
            handleBgVerificationResult(slotIndex, isFresh = false, number = phoneNumber)
        }
    }

    fun handleBgVerificationResult(slotIndex: Int, isFresh: Boolean, number: String) {
        if (slotIndex !in 0 until checkerSlotCount) return
        if (!_uiState.value.isVerifyingNumber || number != currentTestingNumbers[slotIndex]) return

        bgSlotTimeoutJobs[slotIndex]?.cancel()

        if (isFresh) {
            if (!sessionWinnerClaimed.compareAndSet(false, true)) {
                return
            }
            val rid = currentTestingRids[slotIndex]
            val slotProvider = currentSlotProviders[slotIndex]
            val slotRequestId = currentSlotRequestIds[slotIndex]
            val slotRentalId = currentSlotRentalIds[slotIndex]
            val winningBaseUrl = currentSlotBaseUrls[slotIndex].ifEmpty { _uiState.value.baseUrlFor(slotProvider) }
            updateSlotUi(slotIndex, number, "Fresh ✅")
            cancelAllBgChecks(clearFloatingCallback = false)

            _uiState.update {
                it.copy(
                    isVerifyingNumber = false,
                    isAllocatingNumber = false,
                    capturedUid = "",
                    capturedCookie = "",
                    capturedHasXs = false,
                    resultStatus = "Number (${slotProvider.shortLabel}): +$number (Fresh)"
                )
            }
            showToast("✅ Slot ${slotIndex + 1} Fresh (${slotProvider.shortLabel}): +$number")
            OtpForegroundService.ensureRunning(appContext, "Fresh Number Found: +$number (Waiting OTP)")
            sp.edit().putString(KEY_LAST_ALLOCATED_NUMBER, number).apply()
            OtpManager.addNumber(appContext, number, rid)
            copyToClipboard(appContext, "FB_NUMBER", number, showToast = false)
            notifyFloatingNumberResult(number)
            val pollKey = _uiState.value.apiKeyFor(slotProvider).trim().ifEmpty {
                com.example.service.ExternalNumberAllocator.getApiKey(appContext, slotProvider)
            }
            startOtpPolling(pollKey, winningBaseUrl, number, slotProvider, slotRequestId, slotRentalId, rid)
            viewModelScope.launch {
                activateAutoCountryProxyIfEnabled(number)
                injectNumberToWebView(number)
            }
        } else {
            if (sessionWinnerClaimed.get()) return
            val session = allocSessionToken.get()
            val rid = currentTestingRids[slotIndex].ifEmpty {
                _uiState.value.rangeInput.trim()
            }
            val discardedProvider = currentSlotProviders[slotIndex]
            val discardedRequestId = currentSlotRequestIds[slotIndex]
            val discardedRentalId = currentSlotRentalIds[slotIndex]
            val discardedBaseUrl = currentSlotBaseUrls[slotIndex]
            if (discardedProvider == com.example.data.NumberApiProvider.SL_VIRTUAL && discardedRentalId.isNotEmpty()) {
                val slKey = _uiState.value.slApiKey.trim()
                if (slKey.isNotEmpty()) {
                    viewModelScope.launch {
                        RcApiClient.cancelSlRental(discardedBaseUrl.ifEmpty { Z.SL_BASE_URL }, slKey, discardedRentalId)
                    }
                }
            } else if (discardedProvider == com.example.data.NumberApiProvider.ARZEN_SMS && discardedRequestId > 0L) {
                val arzenKey = _uiState.value.arzenApiKey.trim()
                if (arzenKey.isNotEmpty()) {
                    viewModelScope.launch {
                        RcApiClient.cancelArzenNumber(discardedBaseUrl.ifEmpty { Z.ARZEN_BASE_URL }, arzenKey, discardedRequestId)
                    }
                }
            }
            currentTestingNumbers[slotIndex] = ""
            currentSlotRequestIds[slotIndex] = 0L
            currentSlotRentalIds[slotIndex] = ""
            slotWebViewActive[slotIndex] = false
            updateSlotUi(slotIndex, number, "Used ❌")
            if (slotUsedWebViewFallback[slotIndex]) {
                // Re-warm WebView only for slots that actively hit WebView fallback
                _webCommands.tryEmit(WebCommand.PrewarmBgSlot(slotIndex, Z.FACEBOOK_IDENTIFY_URL))
            }
            _uiState.update { it.copy(resultStatus = "Used: +$number (Retrying Slot ${slotIndex + 1})...") }

            val state = _uiState.value
            val slotProvider = discardedProvider
            val slotKey = state.apiKeyFor(slotProvider).trim()
            bgSlotJobs[slotIndex]?.cancel()
            bgSlotJobs[slotIndex] = viewModelScope.launch {
                delay(20L)
                if (allocSessionToken.get() == session && !sessionWinnerClaimed.get()) {
                    startBgSlotAllocation(
                        slotIndex = slotIndex,
                        session = session,
                        provider = slotProvider,
                        apiKey = slotKey,
                        targetRid = rid
                    )
                }
            }
        }
    }

    private fun cancelAllBgChecks(clearFloatingCallback: Boolean = true) {
        if (clearFloatingCallback) {
            notifyFloatingNumberResult(null)
        }
        directAllocJob?.cancel()
        directAllocJob = null
        allocSessionToken.incrementAndGet()
        bgCheckHeartbeatJob?.cancel()
        bgCheckHeartbeatJob = null
        for (i in 0 until checkerSlotCount) {
            bgSlotJobs[i]?.cancel()
            bgSlotJobs[i] = null
            bgSlotTimeoutJobs[i]?.cancel()
            bgSlotTimeoutJobs[i] = null
            currentTestingNumbers[i] = ""
            currentTestingRids[i] = ""
            currentSlotRequestIds[i] = 0L
            currentSlotRentalIds[i] = ""
            slotErrorRetries[i] = 0
            slotSubmitted[i] = false
            slotWebViewActive[i] = false
            slotUsedWebViewFallback[i] = false
        }
        _webCommands.tryEmit(WebCommand.StopAllBgChecks)
    }

    private fun injectNumberToWebView(finalNumber: String) {
        val injectScript = """
            (function() {
                window.__rcPhoneSubmitted = true;
                var ov = document.getElementById('rc_phone_secure_overlay');
                if (ov && ov.parentNode) {
                    try { ov.parentNode.removeChild(ov); } catch (e) {}
                }
                var pInput = document.querySelector('input[name="reg_email__"]') ||
                    document.querySelector('input[type="tel"]') ||
                    document.querySelector('input[name="contactpoint"]') ||
                    document.querySelector('input[autocomplete="tel"]') ||
                    document.querySelector('input[inputmode="tel"]');
                if (pInput) {
                    pInput.readOnly = false;
                    pInput.removeAttribute('readonly');
                    pInput.style.pointerEvents = '';
                    pInput.removeAttribute('data-rc-phone-locked');
                    var desc = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, "value");
                    var setter = desc ? desc.set : null;
                    if (setter) setter.call(pInput, "$finalNumber"); else pInput.value = "$finalNumber";
                    pInput.dispatchEvent(new Event('input', { bubbles: true }));
                    pInput.dispatchEvent(new Event('change', { bubbles: true }));
                    setTimeout(function() {
                        var subBtn = document.querySelector('button[type="submit"], input[type="submit"]');
                        if (subBtn) subBtn.click();
                    }, 100);
                }
            })();
        """.trimIndent()
        _webCommands.tryEmit(WebCommand.EvalMainJs(injectScript))
    }

    private fun injectReceivedOtpToWebView(otpDigits: String) {
        val js = """
            (function() {
                var href = (window.location && window.location.href ? window.location.href : '').toLowerCase();
                var body = document.body ? (document.body.innerText || '').toLowerCase() : '';
                var looksLikeConfirm = href.indexOf('confirm') !== -1 ||
                    href.indexOf('checkpoint') !== -1 ||
                    body.indexOf('enter the code') !== -1 ||
                    body.indexOf('confirmation code') !== -1 ||
                    body.indexOf('fb-') !== -1 ||
                    document.querySelector('input[name="code"], input[name="n"], input[autocomplete="one-time-code"]');
                if (!looksLikeConfirm) return;
                var inp = document.querySelector('input[name="code"]') ||
                    document.querySelector('input[name="n"]') ||
                    document.querySelector('input[autocomplete="one-time-code"]') ||
                    document.querySelector('input[inputmode="numeric"]') ||
                    document.querySelector('input[type="tel"]') ||
                    document.querySelector('input[type="number"]');
                if (!inp || inp.offsetWidth <= 0 || inp.offsetHeight <= 0) return;
                if ((inp.value || '').trim() === "$otpDigits") return;
                var setter = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, "value").set;
                if (setter) setter.call(inp, "$otpDigits"); else inp.value = "$otpDigits";
                inp.dispatchEvent(new Event('input', { bubbles: true }));
                inp.dispatchEvent(new Event('change', { bubbles: true }));
            })();
        """.trimIndent()
        _webCommands.tryEmit(WebCommand.EvalMainJs(js))
    }

    private fun startOtpPolling(
        apiKey: String,
        basePath: String,
        targetNumber: String,
        provider: com.example.data.NumberApiProvider = com.example.data.NumberApiProvider.STEX,
        requestId: Long = 0L,
        rentalId: String = "",
        rid: String = ""
    ) {
        BackgroundPollingEngine.startOtpPolling(
            context = appContext,
            basePath = basePath,
            apiKey = apiKey,
            targetNumber = targetNumber,
            provider = provider,
            requestId = requestId,
            rentalId = rentalId,
            rid = rid
        )
    }

    private fun stopOtpPolling() {
        BackgroundPollingEngine.stopOtpPolling()
    }

    fun onMailRClick() {
        val mailsText = _uiState.value.mailModList
        if (mailsText.isEmpty()) {
            showToast("⚠️ Mail Mod সেট করা নেই! Menu থেকে Mail Mod যোগ করুন।")
            openDialog(ActiveDialog.MailMod)
            return
        }
        val lines = mailsText.trim().split("\n").map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return

        var currentIndex = sp.getInt(KEY_MAIL_MOD_INDEX, 0)
        if (currentIndex >= lines.size) currentIndex = 0
        val currentLine = lines[currentIndex]
        sp.edit()
            .putInt(KEY_MAIL_MOD_INDEX, currentIndex + 1)
            .putString(KEY_LAST_USED_MAIL_DETAILS, currentLine)
            .apply()

        val parts = currentLine.split("|")
        val email = parts.getOrNull(0)?.trim() ?: ""
        val password = parts.getOrNull(1)?.trim() ?: ""
        val refreshToken = parts.getOrNull(2)?.trim() ?: ""
        val clientId = parts.getOrNull(3)?.trim() ?: ""
        if (email.isEmpty()) return

        copyToClipboard(appContext, "Mail", email, showToast = false)
        _uiState.update { it.copy(otpStatus = "Mail: $email") }
        showToast("Mail Copied: $email")
        startMailModOtpPolling(email, password, refreshToken, clientId)
    }

    private fun startMailModOtpPolling(email: String, pass: String, rToken: String, cId: String) {
        val dvApiKey = _uiState.value.dongVanApiKey.ifEmpty { Z.DEFAULT_DONGVAN_API_KEY }
        BackgroundPollingEngine.startMailModOtpPolling(appContext, email, pass, rToken, cId, dvApiKey)
    }

    private fun stopMailModOtpPolling() {
        BackgroundPollingEngine.stopMailModOtpPolling()
    }

    fun handleTwoFaKeyExtracted(secretKey: String) {
        try {
            val cleanKey = secretKey.trim().uppercase()
            val rawForTotp = cleanKey.replace(Regex("[\\s\\-]"), "")
            val otpCode = TotpHelper.generateTOTP(rawForTotp)

            sp.edit().putString(KEY_LAST_2FA_SECRET, cleanKey).apply()
            _uiState.update { it.copy(last2FaSecret = cleanKey) }

            copyToClipboard(appContext, "2FA_SECRET", cleanKey, showToast = false)
            showToast("Key: $cleanKey\nCode: $otpCode")
            _webCommands.tryEmit(WebCommand.EvalMainJs("window.generatedTotpCode = '$otpCode';"))
        } catch (_: Exception) {}
    }

    fun handleAuto2FaGeneration(secret: String) {
        try {
            val cleanSecret = secret.replace(Regex("[\\s\\-]"), "").trim().uppercase()
            val otpCode = TotpHelper.generateTOTP(cleanSecret)
            showToast("2FA Code: $otpCode")
            val script = """
                (function() {
                    var codeInputs = document.querySelectorAll('input[name="code"], input[id*="code"], input[type="text"], input[inputmode="numeric"]');
                    for(var i=0; i<codeInputs.length; i++) {
                        var inp = codeInputs[i];
                        if(inp.offsetWidth > 0 && inp.offsetHeight > 0) {
                            var desc = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, "value");
                            var setter = desc ? desc.set : null;
                            if (setter) setter.call(inp, "$otpCode"); else inp.value = "$otpCode";
                            inp.dispatchEvent(new Event('input', { bubbles: true }));
                            inp.dispatchEvent(new Event('change', { bubbles: true }));
                            break;
                        }
                    }
                })();
            """.trimIndent()
            _webCommands.tryEmit(WebCommand.EvalMainJs(script))
        } catch (_: Exception) {}
    }

    fun onSaveSheetClick(rawCookies: String?) {
        checkCookiesForFirstUid(rawCookies)
        val state = _uiState.value
        val liveOptimized = getOptimizedCookieString(rawCookies ?: "")
        val cookies = if (state.cookieCaptureMode == "B") {
            liveOptimized.ifEmpty { state.capturedCookie }
        } else {
            state.capturedCookie.ifEmpty { liveOptimized }
        }
        var uid = if (state.cookieCaptureMode == "B") "" else state.capturedUid
        if (uid.isEmpty() && cookies.isNotEmpty()) {
            val matcher = Pattern.compile("c_user=(\\d+)").matcher(cookies)
            if (matcher.find()) uid = matcher.group(1) ?: ""
        }
        if (uid.isEmpty()) {
            uid = state.capturedUid
        }
        if (uid.isEmpty()) {
            showToast("UID পাওয়া যায়নি!")
            return
        }

        val existingData = _uiState.value.savedSheetData
        val rows = existingData.trim().split("\n").filter { it.isNotEmpty() }
        for (row in rows) {
            val parts = row.split(",")
            if (parts.isNotEmpty() && extractCleanUid(parts[0]) == uid) {
                showToast("⚠️ UID $uid ইতিমধ্যে সেভ করা আছে!")
                return
            }
        }

        val mode = _uiState.value.sheetModeType
        if (mode == 2 || mode == 4 || mode == 5 || mode == 6) {
            openDialog(ActiveDialog.TwoFaSavePrompt(uid = uid, cookies = cookies, mode = mode))
            return
        }

        val password = getEffectiveCurrentPassword()
        val safeCookie = "\"$cookies\""
        val lastMail = sp.getString(KEY_LAST_USED_MAIL_DETAILS, "") ?: ""
        val newRow = when (mode) {
            1 -> "$uid,$password,$safeCookie\n"
            3 -> "$uid,$password,$safeCookie,\"$lastMail\"\n"
            else -> "$uid,$password,$safeCookie\n"
        }
        appendSheetRow(newRow)
    }

    fun saveTwoFaPromptRow(uid: String, cookies: String, mode: Int, secretKey: String) {
        val cleanSecret = secretKey.trim()
        if (cleanSecret.isEmpty()) {
            showToast("2FA Secret Key দিন!")
            return
        }
        val password = getEffectiveCurrentPassword()
        val lastMail = sp.getString(KEY_LAST_USED_MAIL_DETAILS, "") ?: ""
        val newRow = when (mode) {
            2 -> "$uid,$password,$cleanSecret\n"
            4 -> "$uid,$password,\"$cookies\",$cleanSecret\n"
            5 -> "$uid,$password,$cleanSecret,\"$cookies\"\n"
            6 -> "$uid,$password,$cleanSecret,\"$lastMail\"\n"
            else -> "$uid,$password,\"$cookies\"\n"
        }
        appendSheetRow(newRow)
        dismissDialog()
    }

    private fun appendSheetRow(newRow: String) {
        val updated = _uiState.value.savedSheetData + newRow
        sp.edit().putString(KEY_SAVED_SHEET, updated).apply()
        _uiState.update { it.copy(savedSheetData = updated) }
        showToast("✅ শিটে সেভ হয়েছে! (View Sheet থেকে ডাউনলোড করতে পারবেন)")
        triggerAutoPostIdWebReset("Account Saved")
    }

    fun clearSheetData() {
        sp.edit()
            .remove(KEY_SAVED_SHEET)
            .remove(KEY_UID_CHECK_STATUSES)
            .remove(KEY_SHEET_COL_COUNT)
            .apply()
        _uiState.update { it.copy(savedSheetData = "", uidCheckStatuses = emptyMap()) }
        showToast("Cleared!")
    }

    fun extractCleanUid(rawCol: String): String {
        val stripped = rawCol.trim().replace("\"", "")
        return Regex("\\d{4,25}").find(stripped)?.value ?: stripped
    }

    private fun loadUidCheckStatuses(): Map<String, String> {
        val raw = sp.getString(KEY_UID_CHECK_STATUSES, "") ?: ""
        if (raw.isBlank()) return emptyMap()
        return try {
            val obj = org.json.JSONObject(raw)
            val map = LinkedHashMap<String, String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = obj.optString(k)
                if (k.isNotBlank() && (v == "LIVE" || v == "DEAD")) {
                    map[k] = v
                }
            }
            map
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun saveUidCheckStatuses(map: Map<String, String>) {
        try {
            val obj = org.json.JSONObject()
            map.forEach { (k, v) -> obj.put(k, v) }
            sp.edit().putString(KEY_UID_CHECK_STATUSES, obj.toString()).apply()
        } catch (_: Exception) {}
    }

    fun startSheetUidCheck() {
        val rows = _uiState.value.savedSheetData.trim().split("\n").filter { it.isNotBlank() }
        val uids = rows.mapNotNull { row ->
            val col0 = row.split(",").firstOrNull().orEmpty()
            extractCleanUid(col0).takeIf { it.isNotBlank() && it.any(Char::isDigit) }
        }.distinct()

        if (uids.isEmpty()) {
            showToast("⚠️ শিটে কোনো UID নেই!")
            return
        }

        autoUidCheckCloseJob?.cancel()
        uidCheckJob?.cancel()

        _uiState.update {
            it.copy(
                isUidCheckTabOpen = true,
                uidCheckSubmittedList = uids,
                uidCheckLiveCount = 0,
                uidCheckDeadCount = 0,
                uidCheckStatusText = "Checking 0/${uids.size} UIDs..."
            )
        }

        uidCheckJob = viewModelScope.launch {
            val semaphore = Semaphore(12)
            val liveCount = AtomicInteger(0)
            val deadCount = AtomicInteger(0)
            val checkedCount = AtomicInteger(0)
            val total = uids.size
            val resultsLock = Any()
            val merged = LinkedHashMap(_uiState.value.uidCheckStatuses)

            val jobs = uids.map { uid ->
                async(Dispatchers.IO) {
                    semaphore.withPermit {
                        val isLive = checkFacebookUidLiveDirect(uid)
                        val done = checkedCount.incrementAndGet()
                        val liveNow: Int
                        val deadNow: Int
                        val snapshot: Map<String, String>
                        synchronized(resultsLock) {
                            merged[uid] = if (isLive) "LIVE" else "DEAD"
                            liveNow = if (isLive) liveCount.incrementAndGet() else liveCount.get()
                            deadNow = if (!isLive) deadCount.incrementAndGet() else deadCount.get()
                            snapshot = LinkedHashMap(merged)
                        }
                        if (done % 3 == 0 || done == total) {
                            _uiState.update {
                                it.copy(
                                    uidCheckStatuses = snapshot,
                                    uidCheckLiveCount = liveNow,
                                    uidCheckDeadCount = deadNow,
                                    uidCheckStatusText = "Checking $done/$total • ✅ $liveNow | ❌ $deadNow"
                                )
                            }
                        }
                    }
                }
            }

            jobs.awaitAll()

            val finalLive = liveCount.get()
            val finalDead = deadCount.get()
            withContext(Dispatchers.IO) {
                saveUidCheckStatuses(merged)
            }
            _uiState.update {
                it.copy(
                    isUidCheckTabOpen = false,
                    uidCheckStatuses = LinkedHashMap(merged),
                    uidCheckLiveCount = finalLive,
                    uidCheckDeadCount = finalDead,
                    uidCheckStatusText = "✅ Done: $finalLive Live ✅ • $finalDead Dead ❌"
                )
            }
            showToast("✅ Check Done: $finalLive Live ✅ | $finalDead Dead ❌")
        }
    }

    private fun checkFacebookUidLiveDirect(uid: String): Boolean {
        val cleanUid = uid.trim()
        if (cleanUid.isEmpty()) return false

        // Primary: Graph API JSON metadata check (fast, zero image byte download)
        for (attempt in 0..1) {
            try {
                val url = URL("https://graph.facebook.com/$cleanUid/picture?type=normal&redirect=false")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 5_000
                    readTimeout = 5_000
                    useCaches = false
                    setRequestProperty("User-Agent", "Mozilla/5.0")
                    setRequestProperty("Accept", "application/json")
                }
                val code = conn.responseCode
                if (code == 200) {
                    val body = BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
                    conn.disconnect()
                    val data = JSONObject(body).optJSONObject("data")
                    if (data != null) {
                        val picUrl = data.optString("url", "")
                        val width = data.optInt("width", 0)
                        val height = data.optInt("height", 0)
                        if (picUrl.isNotEmpty() && !picUrl.contains("rsrc.php", ignoreCase = true) &&
                            (picUrl.contains("100x100") || picUrl.contains("scontent", ignoreCase = true) || (width == 100 && height == 100))
                        ) {
                            return true
                        }
                    }
                    return false
                } else if (code == 400 || code == 404) {
                    conn.disconnect()
                    return false
                }
                conn.disconnect()
            } catch (_: Exception) {
                if (attempt == 0) {
                    try { Thread.sleep(100L) } catch (_: InterruptedException) {}
                }
            }
        }

        // Fallback: HTTP 302 Location check without following redirects
        return try {
            val url = URL("https://graph.facebook.com/$cleanUid/picture?type=normal")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "HEAD"
                instanceFollowRedirects = false
                connectTimeout = 5_000
                readTimeout = 5_000
                useCaches = false
            }
            val code = conn.responseCode
            val loc = conn.getHeaderField("Location").orEmpty()
            conn.disconnect()
            (code in 300..399) && loc.isNotEmpty() && !loc.contains("rsrc.php", ignoreCase = true) &&
                (loc.contains("100x100") || loc.contains("scontent", ignoreCase = true))
        } catch (_: Exception) {
            false
        }
    }

    fun closeUidCheckTab(reopenSheet: Boolean = false) {
        autoUidCheckCloseJob?.cancel()
        autoUidCheckCloseJob = null
        uidCheckJob?.cancel()
        uidCheckJob = null
        _uiState.update {
            it.copy(
                isUidCheckTabOpen = false,
                activeDialog = if (reopenSheet) ActiveDialog.SheetPreview else it.activeDialog
            )
        }
        _webCommands.tryEmit(WebCommand.CloseUidCheckTab)
    }

    fun onUidCheckPageFinished(url: String?) {}

    fun onUidCheckProgress(statusText: String) {
        if (_uiState.value.isUidCheckTabOpen && statusText.isNotBlank()) {
            _uiState.update { it.copy(uidCheckStatusText = statusText) }
        }
    }

    fun onUidCheckResultsUpdated(liveRaw: String, deadRaw: String, isFinished: Boolean) {}

    fun exportSheetCsv() {
        val data = _uiState.value.savedSheetData
        if (data.trim().isEmpty()) {
            showToast("⚠️ শিটে কোনো ডাটা নেই!")
            return
        }
        _webCommands.tryEmit(WebCommand.ExportCsv(data))
    }

    fun copyAllSheetExcelFormat() {
        val sheetData = _uiState.value.savedSheetData
        if (sheetData.trim().isEmpty()) {
            showToast("কোনো ডাটা নেই!")
            return
        }
        val rows = sheetData.trim().split("\n").filter { it.isNotEmpty() }
        val formattedSheetData = rows.joinToString("\n") { row ->
            val parts = mutableListOf<String>()
            var inQuotes = false
            val currentField = StringBuilder()
            for (i in row.indices) {
                val c = row[i]
                if (c == '"') {
                    inQuotes = !inQuotes
                    currentField.append(c)
                } else if (c == ',' && !inQuotes) {
                    parts.add(currentField.toString().trim())
                    currentField.clear()
                } else {
                    currentField.append(c)
                }
            }
            parts.add(currentField.toString().trim())
            parts.joinToString("\t")
        }
        copyToClipboard(appContext, "ALL_ACCOUNTS_EXCEL", formattedSheetData, showToast = false)
        showToast("✅ Copied for Excel/Google Sheets!")
    }

    fun onMainWebPageFinished(url: String?) {
        val stateSnapshot = _uiState.value
        if (stateSnapshot.isFbAutomationFlowActive && !url.isNullOrBlank()) {
            val limitedRedirect = normalizeLimitedFacebookUrl(url, stateSnapshot.fbLocale)
            if (limitedRedirect != null && !limitedRedirect.equals(url, ignoreCase = true)) {
                _webCommands.tryEmit(WebCommand.LoadMainUrl(limitedRedirect))
                return
            }
        }
        if (url != null && url.contains(Z.FB_DOMAIN)) {
            _webCommands.tryEmit(WebCommand.EvalMainJs(buildAgreeProxyHookScript()))
        }
        val isRegPage = url != null && (
            url.contains(Z.FB_LIMITED_REG_PATH) ||
                url.contains(Z.FB_REG_PATH) ||
                url.contains("mreg") ||
                url.contains("r.php") ||
                url.contains("/registration")
            )
        if (isRegPage || (stateSnapshot.isFbAutomationFlowActive && url != null && url.contains(Z.FB_DOMAIN))) {
            _webCommands.tryEmit(WebCommand.EvalMainJs(buildFbAutomationScript()))
        }
        val isTwoFaUrl = url != null && (
            url.contains("accountscenter.facebook.com", ignoreCase = true) ||
                url.contains("two_factor", ignoreCase = true)
            )
        if (isTwoFaUrl || (stateSnapshot.isTwoFaTabOpen && url != null && url.contains(Z.FB_DOMAIN))) {
            _uiState.update { it.copy(isTwoFaLoading = false) }
            _webCommands.tryEmit(WebCommand.EvalMainJs(buildTwoFaAutomationScript()))
        }
    }

    private fun buildAgreeProxyHookScript(): String {
        return """
            (function() {
                if (window.__rcAgreeHookAttached) return;
                window.__rcAgreeHookAttached = true;
                var agreeWords = [
                    'i agree', 'agree', 'আমি সম্মত', 'সম্মত', 'मैं सहमत हूँ', 'सहमत',
                    'متفق ہوں', 'موافقم', 'saya setuju', 'setuju', 'sumasang-ayon',
                    'acepto', 'j’accepte', 'j\'accepte', 'concordo', 'ich stimme zu',
                    'accetto', 'kabul ediyorum', 'tôi đồng ý', 'ฉันตกลง', 'أوافق',
                    'согласен', 'принимаю', 'погоджуюся', 'zgadzam się', 'akkoord',
                    '동의', '同意', '同意する', 'অ্যাগ্রি'
                ];
                function isAgreeEl(el) {
                    if (!el) return null;
                    var btn = el.closest ? el.closest('button, input[type="submit"], a[role="button"], div[role="button"], span[role="button"]') : null;
                    var target = btn || el;
                    var txt = (target.innerText || target.value || target.getAttribute('aria-label') || '').trim().toLowerCase();
                    if (!txt || txt.length > 50) return null;
                    for (var i = 0; i < agreeWords.length; i++) {
                        if (txt === agreeWords[i]) return target;
                    }
                    return null;
                }
                window.__onAgreeProxyReady = function() {
                    var pending = window.__pendingAgreeTarget;
                    window.__pendingAgreeTarget = null;
                    window.__agreeProxyInFlight = false;
                    if (pending) {
                        window.__agreeProxyBypassClick = true;
                        try { pending.click(); } catch (e) {}
                        setTimeout(function() { window.__agreeProxyBypassClick = false; }, 1200);
                    }
                };
                document.addEventListener('click', function(e) {
                    if (window.__agreeProxyBypassClick) return;
                    if (!window.AndroidBridge || !window.AndroidBridge.isAgreeProxyEnabled || !window.AndroidBridge.isAgreeProxyEnabled()) return;
                    var agreeBtn = isAgreeEl(e.target);
                    if (!agreeBtn) return;
                    if (window.__agreeProxyInFlight) {
                        e.preventDefault();
                        e.stopPropagation();
                        return;
                    }
                    e.preventDefault();
                    e.stopPropagation();
                    window.__agreeProxyInFlight = true;
                    window.__pendingAgreeTarget = agreeBtn;
                    window.AndroidBridge.connectProxyOnAgree();
                }, true);
            })();
        """.trimIndent()
    }

    fun onTwoFaPageCommitVisible() {
        _uiState.update { it.copy(isTwoFaLoading = false) }
    }

    fun onTwoFaPageFinished() {
        _uiState.update { it.copy(isTwoFaLoading = false) }
        _webCommands.tryEmit(WebCommand.EvalTwoFaJs(buildTwoFaAutomationScript()))
    }

    private fun buildAutoPpAutomationScript(isFileReady: Boolean = true): String {
        val initialReady = if (isFileReady) "true" else "false"
        return """
            (function() {
                // Keep page visibility spoofed active so React / timers never freeze when app is backgrounded
                try {
                    Object.defineProperty(document, 'hidden', { get: function() { return false; }, configurable: true });
                    Object.defineProperty(document, 'visibilityState', { get: function() { return 'visible'; }, configurable: true });
                    document.hasFocus = function() { return true; };
                } catch (e) {}

                window.autoPpFileReady = $initialReady || !!window.autoPpFileReady;

                if (window.autoPpRunnerActive) {
                    if (typeof window.autoPpPulse === 'function') window.autoPpPulse();
                    return;
                }
                window.autoPpRunnerActive = true;

                var startMs = Date.now();
                var step = {
                    clickedAvatar: false,
                    avatarTryAt: 0,
                    avatarRetries: 0,
                    clickedChoose: false,
                    chooseTryAt: 0,
                    chooseRetries: 0,
                    triggeredUpload: false,
                    uploadTryAt: 0,
                    uploadRetries: 0,
                    fileChosenAt: 0,
                    saveSeenAt: 0,
                    clickedSave: false,
                    saveWaitAt: 0,
                    saveRetries: 0,
                    dialogClosedCount: 0,
                    done: false
                };

                function report(msg) {
                    if (window.AutoPpBridge && typeof window.AutoPpBridge.onStatus === 'function') {
                        window.AutoPpBridge.onStatus(msg);
                    }
                }

                function failUpload(reason) {
                    if (step.done) return;
                    step.done = true;
                    if (window.AutoPpBridge && typeof window.AutoPpBridge.onFailed === 'function') {
                        window.AutoPpBridge.onFailed(reason || 'Upload failed');
                    }
                }

                function getBtnText(el) {
                    if (!el) return '';
                    var direct = (el.innerText || el.textContent || el.value || el.getAttribute('aria-label') || '').trim();
                    if (direct) return direct;
                    var childAria = el.querySelector ? el.querySelector('[aria-label]') : null;
                    return childAria ? (childAria.getAttribute('aria-label') || '').trim() : '';
                }

                function getElAria(el) {
                    if (!el) return '';
                    var own = (el.getAttribute('aria-label') || '').trim();
                    var child = el.querySelector ? el.querySelector('[aria-label]') : null;
                    var childTxt = child ? (child.getAttribute('aria-label') || '').trim() : '';
                    return (own + ' ' + childTxt).trim();
                }

                function isVisible(el) {
                    if (!el) return false;
                    try {
                        var cs = window.getComputedStyle ? window.getComputedStyle(el) : null;
                        if (cs && (cs.display === 'none' || cs.visibility === 'hidden' || cs.opacity === '0')) return false;
                    } catch (e) {}
                    var rect = el.getBoundingClientRect ? el.getBoundingClientRect() : null;
                    return !!(rect && rect.width > 0 && rect.height > 0);
                }

                function isEnabled(el) {
                    return el && !el.disabled && el.getAttribute('aria-disabled') !== 'true';
                }

                function dispatchDomClick(el) {
                    if (!el) return;
                    try {
                        var rect = el.getBoundingClientRect();
                        var cx = rect.left + rect.width / 2;
                        var cy = rect.top + rect.height / 2;
                        var opts = { bubbles: true, cancelable: true, view: window, clientX: cx, clientY: cy };
                        if (typeof PointerEvent === 'function') {
                            el.dispatchEvent(new PointerEvent('pointerdown', opts));
                        }
                        el.dispatchEvent(new MouseEvent('mousedown', opts));
                        if (typeof PointerEvent === 'function') {
                            el.dispatchEvent(new PointerEvent('pointerup', opts));
                        }
                        el.dispatchEvent(new MouseEvent('mouseup', opts));
                    } catch (e) {}
                    try { el.click(); } catch (e) {}
                }

                function tapElement(el, preferNativeTap) {
                    if (!el) return;
                    try {
                        var preRect = el.getBoundingClientRect();
                        var preVh = window.innerHeight || document.documentElement.clientHeight || 800;
                        if (preRect.top < 10 || preRect.bottom > preVh - 10) {
                            el.scrollIntoView({ behavior: 'instant', block: 'center', inline: 'center' });
                        }
                    } catch (e) {}
                    if (preferNativeTap && window.AutoPpBridge && typeof window.AutoPpBridge.tapAtRatio === 'function') {
                        var rect = el.getBoundingClientRect();
                        var vv = window.visualViewport;
                        var vLeft = vv ? vv.pageLeft : window.scrollX;
                        var vTop = vv ? vv.pageTop : window.scrollY;
                        var vw = vv ? vv.width : (window.innerWidth || document.documentElement.clientWidth || 1);
                        var vh = vv ? vv.height : (window.innerHeight || document.documentElement.clientHeight || 1);
                        var docX = rect.left + window.scrollX + rect.width / 2;
                        var docY = rect.top + window.scrollY + rect.height / 2;
                        var xRatio = (docX - vLeft) / vw;
                        var yRatio = (docY - vTop) / vh;
                        if (xRatio > 0.01 && xRatio < 0.99 && yRatio > 0.01 && yRatio < 0.99) {
                            window.AutoPpBridge.tapAtRatio(xRatio, yRatio);
                            return;
                        }
                    }
                    dispatchDomClick(el);
                }

                // Multilingual Save patterns (all 54+ Facebook locales)
                var SAVE_RE = /^(Save|Save photo|Save picture|Save changes|Done|সেভ করুন|সংরক্ষণ করুন|সেভ|পরিবর্তন সেভ করুন|সম্পন্ন|सहेजें|सेव करें|बदलाव सहेजें|Simpan|Simpan foto|Selesai|حفظ|حفظ الصورة|حفظ التغييرات|تم|Guardar|Guardar foto|Listo|Enregistrer|Enregistrer la photo|Terminé|Salvar|Salvar foto|Concluir|Speichern|Foto speichern|Fertig|Salva|Salva foto|Fine|Kaydet|Fotoğrafı kaydet|Bitti|Lưu|Lưu ảnh|Xong|บันทึก|บันทึกรูปภาพ|เสร็จสิ้น|Simpan gambar|I-save|I-save ang larawan|Tapos na|Сохранить|Сохранить фото|Готово|Зберегти|Зберегти світлину|মহفوظ|محفوظ کریں|تصویر محفوظ کریں|ذخیره|ذخیره عکس|बचत गर्नुहोस्|फोटो बचत गर्नुहोस्|सुरक्षित करा|சேமி|படத்தைச் சேமி|సేవ్ చేయి|ફોટો સાચવો|સાચવો|ਰੱਖਿਅਤ ਕਰੋ|ಫೋಟೋ ಉಳಿಸಿ|ಉಳಿಸಿ|സംരക്ഷിക്കുക|සුරකින්න|သိမ်းဆည်းရန်|រក្សាទុក|保存|儲存|儲存相片|完成|保存する|저장|사진 저장|Zapisz|Zapisz zdjęcie|Opslaan|Foto opslaan|Spara|Lagre|Gem|Tallenna|Uložit|Mentés|Salvează|Αποθήκευση|שמור|Hifadhi|Ajiye|አስቀምጥ|Stoor)$/i;

                // Multilingual Upload Photo patterns (matches optional '+' prefix & all 54+ locales)
                var UPLOAD_RE = /(upload(\s+a)?\s*(photo|picture|image)|upload from device|^\+?\s*upload$|ছবি আপলোড|ফটো আপলোড|ডিভাইস থেকে আপলোড|फ़ोटो अपलोड|तस्वीर अपलोड|unggah foto|muat naik foto|تحميل صورة|تحميل الصورة|رفع صورة|subir foto|cargar foto|importer une photo|ajouter une photo|télécharger une photo|carregar foto|enviar foto|foto hochladen|bild hochladen|carica foto|fotoğraf yükle|tải ảnh lên|อัปโหลดรูป|อัปโหลดภาพ|mag-upload ng larawan|загрузить фото|завантажити світлину|завантажити фото|تصویر اپ لوڈ|بارگذاری عکس|آپلود عکس|फोटो अपलोड|புகைப்படத்தைப் பதிவேற்றவும்|புகைப்படம் பதிவேற்று|ఫోటోను అప్‌లోడ్|ફોટો અપલોડ|ਫੋਟੋ ਅੱਪਲੋਡ|ಫೋಟೋ ಅಪ್‌ಲೋಡ್|ഫോട്ടോ അപ്‌ലോಡ್|ඡායාරූපය උඩුගත|ဓာတ်ပုံတင်|ផ្ទុករូបភាពឡើង|上传照片|上傳相片|上載相片|写真をアップロード|사진 업로드|prześlij zdjęcie|dodaj zdjęcie|foto uploaden|ladda upp foto|last opp bilde|upload billede|overfør billede|lataa kuva|nahrát fotku|nahrát fotografii|fénykép feltöltése|încarcă o fotografie|μεταφόρτωση φωτογραφίας|העלאת תמונה|pakia picha|loda hoto|ፎቶ ስቀል|laai foto op)/i;

                // Multilingual Choose Profile Picture patterns (all 54+ Facebook locales)
                var CHOOSE_PP_RE = /(Choose profile picture|Select profile picture|Update profile picture|Add profile picture|Add a profile picture|Change profile picture|Edit profile picture|Choose from photos|Select photo|প্রোফাইল ছবি বাছাই করুন|প্রোফাইল ছবি বেছে নিন|প্রোফাইল ছবি পরিবর্তন করুন|প্রোফাইল ছবি আপডেট করুন|প্রোফাইল ছবি যোগ করুন|প্রোফাইল পিকচার পরিবর্তন করুন|प्रोफ़ाइल फ़ोटो चुनें|प्रोफ़ाइल फ़ोटो अपडेट करें|प्रोफ़ाइल चित्र बदलें|Pilih foto profil|Pilih gambar profil|Kemas kini gambar profil|اختيار صورة الملف الشخصي|اختر صورة الملف الشخصي|تحديث صورة الملف الشخصي|Elegir foto de perfil|Cambiar foto de perfil|Actualizar foto de perfil|Choisir une photo de profil|Mettre à jour la photo de profil|Selecionar foto do perfil|Escolher foto do perfil|Atualizar foto do perfil|Profilbild auswählen|Profilbild ändern|Profilbild aktualisieren|Scegli immagine del profilo|Seleziona immagine del profilo|Profil fotoğrafı seç|Profil fotoğrafını güncelle|Chọn ảnh đại diện|Cập nhật ảnh đại diện|เลือกรูปโปรไฟล์|อัปเดตรูปโปรไฟล์|Pumili ng larawan sa profile|Выбрать фото профиля|Обновить фото профиля|Вибрати світлину профілю|Оновити світлину профілю|پروفائل تصویر منتخب کریں|پروفائل تصویر تبدیل کریں|انتخاب تصویر پروفایل|به‌روزرسانی تصویر پروفایل|प्रोफाइल तस्बिर छान्नुहोस्|प्रोफाइल फोटो निवडा|சுயவிவரப் படத்தைத் தேர்ந்தெடு|ప్రొఫైల్ చిత్రాన్ని ఎంచుకోండి|પ્રોફાઇલ ચિત્ર પસંદ કરો|ਪ੍ਰੋફਾਈਲ ਤਸਵੀਰ ਚੁਣੋ|ಪ್ರೊಫೈల్ ಚಿತ್ರ ಆಯ್ಕೆಮಾಡಿ|പ്രൊఫൈൽ ചിത്രം തിരഞ്ഞെടുക്കുക|පැතිකඩ පින්තූරය තෝරන්න|ပရိုဖိုင်ပုံ ရွေးချယ်ရန်|ជ្រើសរើសរូបភាពប្រវត្តិរូប|选择头像|更換大頭貼照|選擇大頭貼照|プロフィール写真を選択|프로필 사진 선택|Wybierz zdjęcie profilowe|Profielfoto kiezen|Välj profilbild|Velg profilbilde|Vælg profilbillede|Valitse profiilikuva|Vybrat profilový obrázek|Profilkép kiválasztása|Alege poza de profil|Επιλογή φωτογραφίας προφίλ|בחר תמונת פרופיל|Chagua picha ya wasifu|Zaɓi hoton bayanan martaba|የመገለጫ ፎቶ ይምረጡ|Kies profielfoto)/i;

                var VIEW_SKIP_RE = /(see profile|view profile|প্রোফাইল ছবি দেখুন|দেখুন|देखें|lihat foto|عرض صورة|مشاهدة صورة|ver foto|voir la photo|ansehen|visualizar|vedi|gör|xem|ดู|tingnan|посмотреть|смотреть фото|переглянути|دیکھیں|مشاهده|हेर्नुहोस्|पहा|பார்|చూడు|જુઓ|ਵੇਖੋ|ನೋಡಿ|കാണുക|බලන්න|ကြည့်|មើល|查看|檢視|見る|보기|zobacz|bekijk|visa|se profilbilde|se profilbillede|näytä|zobrazit|megtekintés|vezi|προβολή|הצג|tazama|duba|ተመልከት|bekyk)/i;

                var CLOSE_OR_CANCEL_RE = /^(close|cancel|skip|back|not now|বাতিল|বন্ধ করুন|রদ|এখন না|रद्द|batal|tutup|إلغاء|إغلاق|cancelar|cerrar|annuler|fermer|abbrechen|schließen|annulla|chiudi|iptal|kapat|hủy|đóng|ยกเลิก|ปิด|kanselahin|отмена|закрыть|скасувати|منسوخ|لغو|रद्द गर्नुहोस्|ரத்து|రద్దు|રદ કરો|ਰੱਦ ਕਰੋ|ರದ್ದು|റദ്ദാക്കുക|අවලංගු|ပယ်ဖျက်|បោះបង់|取消|關閉|关闭|キャンセル|閉じる|취소|닫기|anuluj|annuleren|avbryt|lukk|annuller|peruuta|zrušit|mégse|anulare|άκυρο|ביטול|ghairi|soke|ሰርዝ|kanselleer)$/i;

                var COVER_SKIP_RE = /(cover photo|cover picture|add cover|edit cover|কভার ছবি|কভার ফটো|कवर फ़ोटो|foto sampul|صورة الغلاف|foto de portada|photo de couverture|foto da capa|titelbild|immagine di copertina|kapak fotoğrafı|ảnh bìa|รูปหน้าปก|larawan sa cover|обложки|обкладинки|كور فوٹو|عکس کاور|封面|カバー写真|커버 사진|zdjęcie w tle|omslagfoto|omslagsbild|forsidebillede|kansikuva|úvodní fotka|borítókép|fotografia de copertă|φωτογραφία εξωφύλλου|תמונת נושא|picha ya jalada)/i;
                var UPLOAD_SKIP_RE = /(use avatar|create avatar|avatar profile|add frame|suggested photos|take photo|অ্যাভাটার|ফ্রেম|अवतार|फ्रेम|إنشاء أفاتار|أفاتار|إطار|crear avatar|créer un avatar|usar avatar|avatar erstellen|rahmen|sugeridas|fotos sugeridas|disarankan|gợi ý|ภาพแนะนำ|рекомендуемые|アバター|アバターを使用|아바타|使用虛擬替身|使用头像|使用虛擬人偶)/i;

                var AVATAR_ARIA_RE = /(profile picture|profile photo|update profile|add a profile|add profile|change profile|edit profile|profile avatar|profile image|প্রোফাইল ছবি|প্রোফাইল পিকচার|प्रोफ़ाइल फ़ोटो|प्रोफ़ाइल चित्र|foto profil|gambar profil|صورة الملف الشخصي|foto del perfil|foto de perfil|photo de profil|profilbild|immagine del profilo|profil fotoğrafı|ảnh đại diện|รูปโปรไฟล์|larawan sa profile|фото профиля|світлина профілю|پروفائل تصویر|تصویر پروفایل|प्रोफाइल तस्बिर|प्रोफाइल फोटो|சுயவிவரப் படம்|ప్రొఫైల్ చిత్రం|પ્રોફાઇલ ચિત્ર|ਪ੍ਰੋફਾਈਲ ਤਸਵੀਰ|ಪ್ರೊફೈల్ ಚಿತ್ರ|പ്രൊఫൈൽ ചിത്രം|පැතිකඩ පින්තූරය|ပရိုဖိုင်ပုံ|រូបភាពប្រវត្តិរូប|头像|大頭貼|プロフィール写真|프로필 사진|zdjęcie profilowe|profielfoto|profilbilde|profilbillede|profiilikuva|profilový obrázek|profilkép|poză de profil|φωτογραφία προφίλ|תמונת פרופיל|picha ya wasifu|hoton bayanan martaba|የመገለጫ ፎቶ)/i;

                var UPLOAD_ERROR_RE = /(something went wrong|couldn't upload|could not upload|unable to upload|error uploading|try again|invalid photo|আপলোড করা যায়নি|সমস্যা হয়েছে|ব্যর্থ|त्रुटि|gagal|حدث خطأ|error al subir|impossible d'importer|fehler beim hochladen|caricamento non riuscito|yüklenemedi|không thể tải lên|อัปโหลดไม่สำเร็จ|ошибка загрузки|помилка|خطا|アップに失敗|업로드 실패|上传失败|上傳失敗)/i;

                function isPrimaryAccentBtn(el) {
                    try {
                        var cs = window.getComputedStyle(el);
                        var bg = cs ? cs.backgroundColor : '';
                        var m = bg.match(/rgba?\((\d+),\s*(\d+),\s*(\d+)/i);
                        if (m) {
                            var r = parseInt(m[1], 10), g = parseInt(m[2], 10), b = parseInt(m[3], 10);
                            if (b > 160 && b > r + 40) return true;
                            if (b >= 220 && b > r + 8 && g >= 200) return true;
                        }
                        var fg = cs ? cs.color : '';
                        var fm = fg.match(/rgba?\((\d+),\s*(\d+),\s*(\d+)/i);
                        if (fm) {
                            var fr = parseInt(fm[1], 10), fb = parseInt(fm[3], 10);
                            if (fb > 160 && fb > fr + 40) return true;
                        }
                    } catch (e) {}
                    return false;
                }

                function dialogHasPreviewImage(dialog) {
                    if (!dialog) return false;
                    if (dialog.querySelector('img[src^="blob:"], img[src^="data:"], canvas, [role="slider"], input[type="range"]')) return true;
                    var imgs = dialog.querySelectorAll('img');
                    for (var i = 0; i < imgs.length; i++) {
                        var r = imgs[i].getBoundingClientRect();
                        if (r.width >= 120 && r.height >= 120) return true;
                    }
                    return false;
                }

                function getVisibleDialogs() {
                    var all = document.querySelectorAll('div[role="dialog"], [role="alertdialog"], [aria-modal="true"]');
                    var out = [];
                    for (var i = 0; i < all.length; i++) {
                        var d = all[i];
                        if (!isVisible(d)) continue;
                        var r = d.getBoundingClientRect();
                        if (r.width >= 180 && r.height >= 100) {
                            out.push(d);
                        }
                    }
                    return out;
                }

                function isPpDialog(d) {
                    if (!d) return false;
                    if (d.querySelector('input[type="file"]')) return true;
                    if (dialogHasPreviewImage(d)) return true;
                    var btns = d.querySelectorAll('div[role="button"], button, label, h1, h2, [role="heading"]');
                    for (var i = 0; i < btns.length; i++) {
                        var t = getBtnText(btns[i]);
                        if (!t) continue;
                        if (UPLOAD_RE.test(t) || SAVE_RE.test(t) || CHOOSE_PP_RE.test(t)) return true;
                    }
                    return false;
                }

                function findPpDialog(dialogs) {
                    for (var i = dialogs.length - 1; i >= 0; i--) {
                        if (isPpDialog(dialogs[i])) return dialogs[i];
                    }
                    return null;
                }

                function findSaveButtonStructural(dialog) {
                    if (!dialog) return null;
                    var dRect = dialog.getBoundingClientRect();
                    var isRtl = false;
                    try {
                        isRtl = (window.getComputedStyle(dialog).direction === 'rtl' || document.documentElement.dir === 'rtl');
                    } catch (e) {}
                    var btns = dialog.querySelectorAll('div[role="button"], button');
                    var bestPrimary = null;
                    var bestBottom = null;
                    var bestScore = -99999;
                    for (var i = 0; i < btns.length; i++) {
                        var b = btns[i];
                        if (!isVisible(b) || !isEnabled(b)) continue;
                        var txt = getBtnText(b);
                        if (CLOSE_OR_CANCEL_RE.test(txt)) continue;
                        if (SAVE_RE.test(txt)) return b;
                        var r = b.getBoundingClientRect();
                        if (r.width < 56 || r.height < 28) continue;
                        if (r.top >= dRect.top + dRect.height * 0.58) {
                            var horizScore = isRtl ? -r.left : r.left;
                            var score = (isPrimaryAccentBtn(b) ? 10000 : 0) + r.top + horizScore;
                            if (isPrimaryAccentBtn(b)) {
                                if (score > bestScore) { bestScore = score; bestPrimary = b; }
                            } else if (!bestBottom) {
                                bestBottom = b;
                            } else {
                                var prevR = bestBottom.getBoundingClientRect();
                                if (isRtl ? (r.left < prevR.left) : (r.left > prevR.left)) {
                                    bestBottom = b;
                                }
                            }
                        }
                    }
                    return bestPrimary || bestBottom;
                }

                function findUploadButtonStructural(dialog) {
                    if (!dialog) return null;
                    var dRect = dialog.getBoundingClientRect();
                    var btns = dialog.querySelectorAll('div[role="button"], button, label, a[role="button"]');
                    var candidates = [];
                    for (var i = 0; i < btns.length; i++) {
                        var b = btns[i];
                        if (!isVisible(b) || !isEnabled(b)) continue;
                        var txt = getBtnText(b);
                        if (CLOSE_OR_CANCEL_RE.test(txt) || UPLOAD_SKIP_RE.test(txt)) continue;
                        var r = b.getBoundingClientRect();
                        if (r.width <= 48 && r.height <= 48 && r.top < dRect.top + 80) continue;
                        if (r.width >= 80 && r.height >= 28 && r.top < dRect.bottom - 20) {
                            if (UPLOAD_RE.test(txt)) return b;
                            if (isPrimaryAccentBtn(b) || b.querySelector('i, svg')) {
                                candidates.push({ el: b, primary: isPrimaryAccentBtn(b), top: r.top });
                            }
                        }
                    }
                    if (candidates.length > 0) {
                        candidates.sort(function(a, b) {
                            if (a.primary !== b.primary) return a.primary ? -1 : 1;
                            return a.top - b.top;
                        });
                        return candidates[0].el;
                    }
                    return null;
                }

                function findAvatarStructural() {
                    var btns = document.querySelectorAll('[role="main"] [role="button"], [role="main"] button, [role="main"] a[href*="profile"], [role="main"] [aria-label]');
                    if (!btns || btns.length === 0) {
                        btns = document.querySelectorAll('[role="button"], button, a[href*="profile"], [aria-label]');
                    }
                    var best = null;
                    var bestScore = -9999;
                    for (var i = 0; i < btns.length; i++) {
                        var el = btns[i];
                        if (!isVisible(el)) continue;
                        var aria = getElAria(el);
                        if (COVER_SKIP_RE.test(aria)) continue;
                        var r = el.getBoundingClientRect();
                        if (r.top < 40 || r.top > 1150) continue;
                        if (AVATAR_ARIA_RE.test(aria)) {
                            if (r.width >= 28 && r.width <= 260 && r.height >= 28 && r.height <= 260) {
                                var ariaScore = 1000 + (r.width >= 90 ? 200 : 0) - r.top;
                                if (ariaScore > bestScore) {
                                    bestScore = ariaScore;
                                    best = el;
                                }
                                continue;
                            }
                        }
                        if (r.width >= 96 && r.width <= 240 && r.height >= 96 && r.height <= 240) {
                            if (el.querySelector('svg, image, img')) {
                                var bigScore = 600 - r.top;
                                if (bigScore > bestScore) {
                                    bestScore = bigScore;
                                    best = el;
                                }
                            }
                        } else if (r.width >= 30 && r.width <= 64 && r.height >= 30 && r.height <= 64 && r.top >= 110 && r.top <= 720) {
                            if (el.querySelector('i, svg')) {
                                var camScore = 300 - r.top;
                                if (camScore > bestScore) {
                                    bestScore = camScore;
                                    best = el;
                                }
                            }
                        }
                    }
                    return best;
                }

                var isRunningStep = false;
                function autoPpLoop() {
                    if (step.done || isRunningStep) return;
                    isRunningStep = true;
                    try {
                        var now = Date.now();

                        if (window.autoPpFileChosen && step.fileChosenAt === 0) {
                            step.fileChosenAt = now;
                        }

                        // Check login gate
                        var loginPass = document.querySelector('input[name="pass"], input#pass');
                        var loginEmail = document.querySelector('input[name="email"], input#email');
                        if ((loginPass && loginEmail && isVisible(loginPass)) ||
                            window.location.href.indexOf('/login') !== -1) {
                            report("LOGIN_REQUIRED");
                            return;
                        }

                        var visibleDialogs = getVisibleDialogs();
                        var ppDialog = findPpDialog(visibleDialogs);

                        // Dismiss cookie consent or non-PP blocking modals if present
                        if (!ppDialog && visibleDialogs.length > 0) {
                            for (var dIdx = 0; dIdx < visibleDialogs.length; dIdx++) {
                                var modalBtns = visibleDialogs[dIdx].querySelectorAll('button, div[role="button"]');
                                for (var c = 0; c < modalBtns.length; c++) {
                                    var cTxt = getBtnText(modalBtns[c]);
                                    if (isVisible(modalBtns[c]) && isEnabled(modalBtns[c]) &&
                                        /(allow all cookies|accept all|allow essential|accept cookies|সব কুকি অনুমোদন|सभी कुकीज़|izinkan semua cookie|السماح بملفات|permitir todas|autoriser tous|alle cookies|accetta tutti|aceitar todos|not now|এখন না)/i.test(cTxt)) {
                                        dispatchDomClick(modalBtns[c]);
                                        return;
                                    }
                                }
                            }
                        }

                        // Step 5: Verify REAL Save completion (never fake success on timeout!)
                        if (step.clickedSave) {
                            if (ppDialog) {
                                step.dialogClosedCount = 0;
                                var dAlert = ppDialog.querySelector('[role="alert"]');
                                var dAlertTxt = dAlert ? getBtnText(dAlert) : '';
                                if (dAlertTxt && UPLOAD_ERROR_RE.test(dAlertTxt)) {
                                    failUpload('Facebook rejected photo');
                                    return;
                                }
                                var stillSpinning = !!ppDialog.querySelector('[role="progressbar"], [aria-busy="true"]');
                                var waitElapsed = now - step.saveWaitAt;
                                if (!stillSpinning && waitElapsed >= 1200 * (step.saveRetries + 1) && step.saveRetries < 4) {
                                    var retrySave = findSaveButtonStructural(ppDialog);
                                    if (retrySave) {
                                        step.saveRetries++;
                                        dispatchDomClick(retrySave);
                                        if (step.saveRetries > 1) tapElement(retrySave, true);
                                    }
                                }
                                if (waitElapsed > 35000) {
                                    failUpload('Save did not finish');
                                }
                                return;
                            }

                            var pageAlert = document.querySelector('[role="alert"]');
                            var pageAlertTxt = pageAlert ? getBtnText(pageAlert) : '';
                            if (pageAlertTxt && UPLOAD_ERROR_RE.test(pageAlertTxt) && isVisible(pageAlert)) {
                                failUpload('Upload error on page');
                                return;
                            }

                            step.dialogClosedCount++;
                            if (step.dialogClosedCount >= 2 && window.autoPpFileChosen) {
                                step.done = true;
                                report("Profile Picture Upload Completed!");
                                if (window.AutoPpBridge && typeof window.AutoPpBridge.onCompleted === 'function') {
                                    window.AutoPpBridge.onCompleted();
                                }
                            }
                            return;
                        }

                        // Step 4: Look for Save button ONLY after file chooser actually supplied the photo
                        if (window.autoPpFileChosen) {
                            if (ppDialog) {
                                var isUploading = !!ppDialog.querySelector('[role="progressbar"], [aria-busy="true"]');
                                if (isUploading) {
                                    return;
                                }
                                var saveBtn = null;
                                var saveCandidates = ppDialog.querySelectorAll('div[role="button"], button');
                                for (var i = 0; i < saveCandidates.length; i++) {
                                    var sBtn = saveCandidates[i];
                                    var sTxt = getBtnText(sBtn);
                                    if (isVisible(sBtn) && isEnabled(sBtn) && SAVE_RE.test(sTxt)) {
                                        saveBtn = sBtn;
                                        break;
                                    }
                                }
                                if (!saveBtn && (now - step.fileChosenAt) >= 650 && dialogHasPreviewImage(ppDialog)) {
                                    saveBtn = findSaveButtonStructural(ppDialog);
                                }
                                if (saveBtn) {
                                    step.clickedSave = true;
                                    step.saveWaitAt = now;
                                    report("Saving Profile Picture...");
                                    dispatchDomClick(saveBtn);
                                    return;
                                }
                            }
                            if ((now - step.fileChosenAt) > 30000) {
                                failUpload('Save button not found');
                                return;
                            }
                        }

                        // Retry upload trigger if file chooser wasn't called yet
                        if (step.triggeredUpload && !window.autoPpFileChosen && (now - step.uploadTryAt) >= 800 && step.uploadRetries < 8) {
                            step.triggeredUpload = false;
                            step.uploadRetries++;
                        }

                        // Step 3: Inside Profile Picture dialog ONLY, native-tap Upload photo
                        if (ppDialog && !step.triggeredUpload && !window.autoPpFileChosen) {
                            if (!window.autoPpFileReady) {
                                return;
                            }
                            var uploadBtns = ppDialog.querySelectorAll('div[role="button"], button, label, a[role="button"]');
                            for (var u = 0; u < uploadBtns.length; u++) {
                                var ub = uploadBtns[u];
                                if (!isVisible(ub) || !isEnabled(ub)) continue;
                                var uTxt = getBtnText(ub);
                                if (uTxt.length > 0 && uTxt.length < 64 && !CLOSE_OR_CANCEL_RE.test(uTxt) && !UPLOAD_SKIP_RE.test(uTxt) && UPLOAD_RE.test(uTxt)) {
                                    step.triggeredUpload = true;
                                    step.uploadTryAt = now;
                                    report("Auto Uploading Photo...");
                                    tapElement(ub, true);
                                    return;
                                }
                            }

                            var structUpload = findUploadButtonStructural(ppDialog);
                            if (structUpload) {
                                step.triggeredUpload = true;
                                step.uploadTryAt = now;
                                report("Auto Uploading Photo...");
                                tapElement(structUpload, true);
                                return;
                            }
                        }

                        // Retry Choose menu item if dialog didn't appear
                        if (step.clickedChoose && !ppDialog && !window.autoPpFileChosen && (now - step.chooseTryAt) >= 650 && step.chooseRetries < 6) {
                            step.clickedChoose = false;
                            step.chooseRetries++;
                        }

                        // Step 2: Click "Choose profile picture" / "Update profile picture" from the open menu
                        var openMenu = document.querySelector('[role="menu"]');
                        if (openMenu && isVisible(openMenu) && !step.clickedChoose && !ppDialog) {
                            var menuItems = openMenu.querySelectorAll('div[role="menuitem"], a[role="menuitem"], div[role="button"], a');
                            for (var m = 0; m < menuItems.length; m++) {
                                var mi = menuItems[m];
                                var mTxt = getBtnText(mi);
                                if (isVisible(mi) && isEnabled(mi) && mTxt.length > 0 && mTxt.length < 70 &&
                                    !VIEW_SKIP_RE.test(mTxt) && !COVER_SKIP_RE.test(mTxt) &&
                                    (CHOOSE_PP_RE.test(mTxt) || UPLOAD_RE.test(mTxt))) {
                                    step.clickedChoose = true;
                                    step.chooseTryAt = now;
                                    report("Selecting Choose Profile Picture...");
                                    var isDirectUpload = UPLOAD_RE.test(mTxt);
                                    if (isDirectUpload || step.chooseRetries > 0) {
                                        tapElement(mi, true);
                                    } else {
                                        dispatchDomClick(mi);
                                    }
                                    return;
                                }
                            }

                            var popupItems = openMenu.querySelectorAll('[role="menuitem"], [role="button"], a');
                            var validPopupItems = [];
                            for (var p = 0; p < popupItems.length; p++) {
                                var pi = popupItems[p];
                                if (!isVisible(pi) || !isEnabled(pi)) continue;
                                var pTxt = getBtnText(pi);
                                if (CLOSE_OR_CANCEL_RE.test(pTxt) || COVER_SKIP_RE.test(pTxt) || UPLOAD_SKIP_RE.test(pTxt)) continue;
                                validPopupItems.push({ el: pi, txt: pTxt });
                            }
                            if (validPopupItems.length > 0) {
                                var nonView = [];
                                for (var nv = 0; nv < validPopupItems.length; nv++) {
                                    if (!VIEW_SKIP_RE.test(validPopupItems[nv].txt)) {
                                        nonView.push(validPopupItems[nv].el);
                                    }
                                }
                                var chosenMenuEl = null;
                                if (nonView.length > 0 && nonView.length < validPopupItems.length) {
                                    chosenMenuEl = nonView[0];
                                } else if (validPopupItems.length >= 2) {
                                    // Existing profile photo menus always place "See profile picture" first & "Choose profile picture" second
                                    chosenMenuEl = validPopupItems[1].el;
                                } else {
                                    chosenMenuEl = validPopupItems[0].el;
                                }
                                if (chosenMenuEl) {
                                    step.clickedChoose = true;
                                    step.chooseTryAt = now;
                                    report("Selecting Choose Profile Picture...");
                                    if (step.chooseRetries > 0) {
                                        tapElement(chosenMenuEl, true);
                                    } else {
                                        dispatchDomClick(chosenMenuEl);
                                    }
                                    return;
                                }
                            }
                        }

                        // Retry Avatar click ONLY if neither menu nor dialog opened yet
                        if (step.clickedAvatar && (!openMenu || !isVisible(openMenu)) && !step.clickedChoose && !ppDialog && (now - step.avatarTryAt) >= 750 && step.avatarRetries < 6) {
                            step.clickedAvatar = false;
                            step.avatarRetries++;
                        }

                        // Step 1: On Profile page, click profile avatar / camera icon
                        if (!step.clickedAvatar && (!openMenu || !isVisible(openMenu)) && !ppDialog) {
                            var avatarTarget = findAvatarStructural();
                            if (isVisible(avatarTarget)) {
                                step.clickedAvatar = true;
                                step.avatarTryAt = now;
                                report("Opening Profile Picture Picker...");
                                if (step.avatarRetries > 0) {
                                    tapElement(avatarTarget, true);
                                } else {
                                    dispatchDomClick(avatarTarget);
                                }
                                return;
                            }
                        }

                        if ((now - startMs) > 75000 && !step.clickedSave) {
                            if (!step.clickedAvatar) {
                                failUpload('Avatar not found');
                            } else if (!ppDialog && !step.clickedChoose) {
                                failUpload('Picker menu not found');
                            } else if (!window.autoPpFileChosen) {
                                failUpload('Upload button timeout');
                            } else {
                                failUpload('Profile picker timeout');
                            }
                        }
                    } finally {
                        isRunningStep = false;
                    }
                }

                window.autoPpPulse = autoPpLoop;

                if (window.MutationObserver && document.body) {
                    var obsScheduled = false;
                    var obs = new MutationObserver(function() {
                        if (step.done || obsScheduled) return;
                        obsScheduled = true;
                        setTimeout(function() {
                            obsScheduled = false;
                            autoPpLoop();
                        }, 10);
                    });
                    obs.observe(document.body, { childList: true, subtree: true });
                }

                setInterval(autoPpLoop, 50);
                autoPpLoop();
            })();
        """.trimIndent()
    }

    private fun getNextNameFromStore(preferredGender: String): Triple<String, String, String> {
        val targetGender = if (preferredGender.equals("female", ignoreCase = true)) "female" else "male"
        val customNamesStr = _uiState.value.customNamesList
        if (customNamesStr.trim().isNotEmpty()) {
            val allLines = customNamesStr.trim().split("\n").map { it.trim() }.filter { it.isNotEmpty() }
            if (allLines.isNotEmpty()) {
                val matchingLines = allLines.filter { line ->
                    val parts = if (line.contains("|")) line.split("|") else line.split(" ")
                    val g = parts.getOrNull(2)?.trim()?.lowercase().orEmpty()
                    if (targetGender == "female") g.startsWith("f") else g.startsWith("m")
                }
                val pool = if (matchingLines.isNotEmpty()) matchingLines else allLines
                var currentIndex = sp.getInt(KEY_NAME_INDEX, 0)
                if (currentIndex >= pool.size) currentIndex = 0
                val line = pool[currentIndex]
                sp.edit().putInt(KEY_NAME_INDEX, currentIndex + 1).apply()

                val parts = if (line.contains("|")) line.split("|") else line.split(" ")
                val fName = parts.getOrNull(0)?.trim() ?: if (targetGender == "female") "Mary" else "David"
                val lName = parts.getOrNull(1)?.trim() ?: if (targetGender == "female") "Miller" else "Smith"
                return Triple(fName, lName, targetGender)
            }
        }

        val prefKey = "default_name_seq_$targetGender"
        val currentIndex = sp.getInt(prefKey, 0)
        sp.edit().putInt(prefKey, currentIndex + 1).apply()

        val rangeInput = _uiState.value.rangeInput.trim().ifEmpty { _uiState.value.selectedRid.trim() }
        return DefaultNameBank.getName(targetGender, currentIndex, rangeInput)
    }

    private fun getOptimizedCookieString(rawCookies: String): String {
        if (rawCookies.isEmpty()) return ""
        val cookiesList = rawCookies.split(";").map { it.trim() }.filter { it.isNotEmpty() }
        val sortedCookies = cookiesList.sortedWith { c1, c2 ->
            getCookiePriority(c1).compareTo(getCookiePriority(c2))
        }
        return sortedCookies.joinToString("; ")
    }

    private fun getCookiePriority(cookie: String): Int {
        val name = cookie.substringBefore("=").trim().lowercase()
        return when {
            name.contains("datr") -> 1
            name.contains("c_user") -> 2
            name.contains("xs") -> 3
            name.contains("sb") -> 4
            name.contains("fr") -> 5
            else -> 10
        }
    }

    internal fun buildFbAutomationScript(): String {
        val random = Random()
        val selectedGender = if (_uiState.value.autoCreateGender.equals("female", ignoreCase = true)) "female" else "male"
        val (fName, lName, genderType) = getNextNameFromStore(selectedGender)
        val safeFName = fName.replace("\\", "\\\\").replace("\"", "\\\"").replace("'", "\\'")
        val safeLName = lName.replace("\\", "\\\\").replace("\"", "\\\"").replace("'", "\\'")
        val genderValue = if (genderType == "female") "1" else "2"
        val birthYear = 1996 + random.nextInt(8)
        val birthMonth = 1 + random.nextInt(12)
        val birthDay = 1 + random.nextInt(28)
        val savedPassLiteral = JSONObject.quote(getEffectiveCurrentPassword())
        val speed = _uiState.value.speedMultiplier.toDouble()
        val safeLocaleParam = try {
            java.net.URLEncoder.encode(_uiState.value.fbLocale.ifBlank { "en_US" }, "UTF-8")
        } catch (_: Exception) {
            "en_US"
        }

        val dynamicSpeedInterval = (760.0 / speed).toInt().coerceIn(360, 2800)
        val stepClickDelay = (760.0 / speed).toInt().coerceIn(360, 2800)

        return """
            (function() {
                try {
                    Object.defineProperty(document, 'hidden', { get: function() { return false; }, configurable: true });
                    Object.defineProperty(document, 'visibilityState', { get: function() { return 'visible'; }, configurable: true });
                    document.hasFocus = function() { return true; };
                } catch (e) {}
                if (window.fbAutoRunnerStarted) {
                    if (typeof window.fbAutoPulse === 'function') window.fbAutoPulse();
                    return;
                }
                window.fbAutoRunnerStarted = true;

                function isPageBusy() {
                    try {
                        var spinners = document.querySelectorAll('[role="progressbar"], [aria-busy="true"], [data-visualcompletion="loading-state"]');
                        for (var i = 0; i < spinners.length; i++) {
                            var s = spinners[i];
                            if (s.offsetWidth > 0 && s.offsetHeight > 0) return true;
                        }
                    } catch (e) {}
                    return false;
                }

                function setVal(element, value) {
                    if (!element) return;
                    try { element.focus(); } catch (e) {}
                    try {
                        var valueSetter = Object.getOwnPropertyDescriptor(element, 'value')?.set ||
                            Object.getOwnPropertyDescriptor(Object.getPrototypeOf(element), 'value')?.set ||
                            Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value')?.set;
                        if (valueSetter) valueSetter.call(element, value); else element.value = value;
                    } catch (e) {
                        try { element.value = value; } catch (e2) {}
                    }
                    try { element.dispatchEvent(new Event('input', { bubbles: true })); } catch (e) {}
                    try { element.dispatchEvent(new Event('change', { bubbles: true })); } catch (e) {}
                    try { element.dispatchEvent(new Event('blur', { bubbles: true })); } catch (e) {}
                    if ((element.value || '') !== value) {
                        try { element.value = value; element.dispatchEvent(new Event('input', { bubbles: true })); } catch (e3) {}
                    }
                }

                function performDomClick(el) {
                    if (!el) return;
                    try {
                        if (typeof el.scrollIntoView === 'function') {
                            el.scrollIntoView({ block: 'center', inline: 'center' });
                        }
                    } catch (e) {}

                    var rect = el.getBoundingClientRect();
                    var clientX = rect.left + rect.width / 2;
                    var clientY = rect.top + rect.height / 2;

                    try {
                        var downEvt = new PointerEvent('pointerdown', { bubbles: true, cancelable: true, clientX: clientX, clientY: clientY, pointerType: 'touch', isPrimary: true });
                        el.dispatchEvent(downEvt);
                    } catch (e) {
                        try {
                            var mDown = new MouseEvent('mousedown', { bubbles: true, cancelable: true, clientX: clientX, clientY: clientY });
                            el.dispatchEvent(mDown);
                        } catch (e2) {}
                    }

                    try {
                        var touchObj = null;
                        if (typeof Touch !== 'undefined') {
                            try {
                                touchObj = new Touch({ identifier: Date.now(), target: el, clientX: clientX, clientY: clientY });
                            } catch (e) {}
                        }
                        var touchStart = touchObj ?
                            new TouchEvent('touchstart', { bubbles: true, cancelable: true, touches: [touchObj], targetTouches: [touchObj], changedTouches: [touchObj] }) :
                            document.createEvent('Event');
                        if (!touchObj) touchStart.initEvent('touchstart', true, true);
                        el.dispatchEvent(touchStart);
                    } catch (e) {}

                    try {
                        var upEvt = new PointerEvent('pointerup', { bubbles: true, cancelable: true, clientX: clientX, clientY: clientY, pointerType: 'touch', isPrimary: true });
                        el.dispatchEvent(upEvt);
                    } catch (e) {
                        try {
                            var mUp = new MouseEvent('mouseup', { bubbles: true, cancelable: true, clientX: clientX, clientY: clientY });
                            el.dispatchEvent(mUp);
                        } catch (e2) {}
                    }

                    try {
                        var touchEnd = touchObj ?
                            new TouchEvent('touchend', { bubbles: true, cancelable: true, touches: [], targetTouches: [], changedTouches: [touchObj] }) :
                            document.createEvent('Event');
                        if (!touchObj) touchEnd.initEvent('touchend', true, true);
                        el.dispatchEvent(touchEnd);
                    } catch (e) {}

                    try {
                        var clickEvt = new MouseEvent('click', { bubbles: true, cancelable: true, view: window, clientX: clientX, clientY: clientY });
                        el.dispatchEvent(clickEvt);
                    } catch (e) {}

                    try {
                        el.click();
                    } catch (e) {}
                }

                // Multilingual Next / Sign Up / Continue keywords covering all Facebook supported languages
                var positiveWords = [
                    'next', 'sign up', 'continue', 'get started', 'create',
                    'পরবর্তী', 'সাইন আপ', 'চালিয়ে যান', 'এগিয়ে যান',
                    'आगे', 'साइन अप', 'जारी रखें',
                    'lanjut', 'lanjutkan', 'daftar', 'berikutnya',
                    'siguiente', 'registrarte', 'continuar',
                    'suivant', 's’inscrire', 's\'inscrire', 'continuer',
                    'avançar', 'avancar', 'cadastre-se', 'cadastrar', 'continuar',
                    'weiter', 'registrieren', 'fortfahren',
                    'avanti', 'iscriviti', 'continua',
                    'ileri', 'kaydol', 'devam',
                    'tiếp', 'đăng ký', 'tiếp tục',
                    'ถัดไป', 'สมัคร', 'ดำเนินการต่อ',
                    'التالي', 'تسجيل', 'متابعة', 'إنشاء',
                    'далее', 'регистрация', 'продолжить',
                    'далі', 'реєстрація',
                    'seterusnya', 'daftar',
                    'susunod', 'mag-sign up', 'magpatuloy',
                    '次へ', '登録', '次へ進む',
                    '다음', '가입', '계속',
                    '下一步', '註冊', '注册', '继续', '繼續',
                    'آگے', 'سائن اپ', 'جاری رکھیں',
                    'بعدی', 'ثبت نام', 'ادامه',
                    'अर्को', 'साइन अप',
                    'पुढे', 'नोंदणी',
                    'அடுத்து', 'பதிவு',
                    'తదుపరి', 'సైన్ అప్',
                    'આગળ', 'સાઇન અપ',
                    'ਅੱਗੇ', 'ਸਾਈਨ ਅੱਪ',
                    'ಮುಂದೆ', 'ಸೈನ್ ಅಪ್',
                    'അടുത്തത്', 'സൈൻ അപ്പ്',
                    'ඉදිරියට', 'ලියාපදිංචි',
                    'ရှေ့သို့', 'बनाएं',
                    'dalej', 'zarejestruj', 'volgende', 'nästa', 'neste', 'næste', 'seuraava', 'další', 'tovább', 'înainte', 'επόμενο'
                ];

                var negativeWords = [
                    'log in', 'login', 'already have', 'back', 'cancel', 'forgot', 'find your account', 'help', 'terms', 'cookies',
                    'লগ ইন', 'ফিরে যান', 'বাতিল', 'পাসওয়ার্ড ভুলে গেছেন', 'ভুলে গেছেন',
                    'masuk', 'kembali', 'iniciar sesión', 'volver', 'se connecter', 'retour',
                    'entrar', 'voltar', 'anmelden', 'zurück', 'accedi', 'giriş', 'geri',
                    'đăng nhập', 'เข้าสู่ระบบ', 'تسجيل الدخول', 'войти', 'назад'
                ];

                function triggerNext() {
                    var selectors = [
                        'button[type="submit"]',
                        'input[type="submit"]',
                        'button[name="submit"]',
                        'button[name="websubmit"]',
                        'button[data-sigil*="submit"]',
                        'button[data-sigil*="next"]',
                        'div[role="button"][data-sigil*="next"]',
                        'button[class*="submit"]',
                        'button[class*="next"]',
                        'div[role="button"]',
                        'a[role="button"]'
                    ];
                    var fallbackSubmit = null;
                    for (var s = 0; s < selectors.length; s++) {
                        var buttons = document.querySelectorAll(selectors[s]);
                        for (var i = 0; i < buttons.length; i++) {
                            var b = buttons[i];
                            if (b.offsetWidth > 0 && b.offsetHeight > 0 && !b.disabled) {
                                var text = (b.innerText || b.value || b.getAttribute('aria-label') || '').trim().toLowerCase();
                                var isNeg = negativeWords.some(function(w) { return text.includes(w); });
                                if (isNeg) continue;
                                var isPos = positiveWords.some(function(w) { return text.includes(w); });
                                if (isPos) {
                                    performDomClick(b);
                                    return true;
                                }
                                if (!fallbackSubmit && b.name !== 'login' && (b.type === 'submit' || b.tagName === 'BUTTON' || b.getAttribute('data-sigil'))) {
                                    fallbackSubmit = b;
                                }
                            }
                        }
                    }
                    if (fallbackSubmit && fallbackSubmit.name !== 'login') {
                        var fbText = (fallbackSubmit.innerText || fallbackSubmit.value || '').trim().toLowerCase();
                        if (!negativeWords.some(function(w) { return fbText.includes(w); })) {
                            performDomClick(fallbackSubmit);
                            return true;
                        }
                    }
                    return false;
                }

                var done = { name: false, firstName: false, lastName: false, birthday: false, phoneReq: false, phoneNext: false, gender: false, pass: false, agree: false };

                function hasRegFormFields() {
                    return !!(
                        document.querySelector('input[name="firstname"], input[name="first_name"], input[data-sigil*="firstname"]') ||
                        document.querySelector('input[name="lastname"], input[name="last_name"], input[data-sigil*="lastname"]') ||
                        document.querySelector('select[name="birthday_year"], #year, select[name="birthday_month"]') ||
                        document.querySelector('input[name="birthday"], input[type="date"]') ||
                        findWebPhoneInput() ||
                        document.querySelector('input[name="sex"]') ||
                        document.querySelector('input[type="password"], input[name="reg_passwd__"]')
                    );
                }

                function isMbasicLink(el) {
                    if (!el || !el.getAttribute) return false;
                    var href = (el.getAttribute('href') || '').toLowerCase();
                    return href.indexOf('mbasic.facebook.com') !== -1 || href.indexOf('mbasic_registration') !== -1;
                }

                function findMbasicCreateButton() {
                    if (hasRegFormFields()) return null;

                    var directSelectors = [
                        'a[data-sigil*="m_reg_button"]',
                        'a[data-sigil*="reg_button"]',
                        'a[data-sigil*="signup_button"]',
                        'button[data-sigil*="m_reg_button"]',
                        '#signup-button',
                        '[id*="signup-button"]',
                        'a[href*="/reg/"]',
                        'a[href*="/r.php"]',
                        'a[href*="/registration"]',
                        'a[href*="reg?"]'
                    ];
                    for (var s = 0; s < directSelectors.length; s++) {
                        var els = document.querySelectorAll(directSelectors[s]);
                        for (var i = 0; i < els.length; i++) {
                            var el = els[i];
                            if (el.offsetWidth > 0 && el.offsetHeight > 0 && !isMbasicLink(el)) {
                                var t = (el.innerText || el.value || el.getAttribute('aria-label') || '').trim().toLowerCase();
                                if (!negativeWords.some(function(w) { return t.includes(w); })) {
                                    return el;
                                }
                            }
                        }
                    }

                    var btns = document.querySelectorAll('a, button, input[type="submit"], input[type="button"], div[role="button"], span[role="button"]');
                    var createKeywords = [
                        'create new account', 'create account', 'create an account', 'new account', 'sign up for facebook', 'sign up',
                        'নতুন একাউন্ট তৈরি করুন', 'নতুন অ্যাকাউন্ট তৈরি করুন', 'নতুন অ্যাকাউন্ট তৈরি', 'নতুন একাউন্ট তৈরি', 'নতুন একাউন্ট খুলুন', 'অ্যাকাউন্ট তৈরি করুন', 'একাউন্ট তৈরি করুন', 'নতুন অ্যাকাউন্ট', 'নতুন একাউন্ট',
                        'नया अकाउंट बनाएं', 'नया खाता बनाएं', 'खाता बनाएं', 'अकाउंट बनाएं',
                        'buat akun baru', 'buat akun', 'bikin akun baru',
                        'crear cuenta nueva', 'crear nueva cuenta', 'crear cuenta',
                        'criar nova conta', 'criar conta',
                        'créer un nouveau compte', 'créer un compte', 'créer nouveau compte',
                        'neues konto erstellen', 'konto erstellen',
                        'crea nuovo account', 'crea un nuevo account', 'crea un account',
                        'yeni hesap oluştur', 'hesap oluştur',
                        'tạo tài khoản mới', 'tạo tài khoản',
                        'สร้างบัญชีใหม่', 'สร้างบัญชี',
                        'إنشاء حساب جديد', 'إنشاء حساب',
                        'создать новый аккаунт', 'создать аккаунт',
                        'نیا اکاؤنٹ بنائیں', 'نیا اکاؤنٹ',
                        '创建新账户', '创建新帐户', '创建帐户', '建立新帳號',
                        '新しいアカウントを作成', 'アカウントを作成',
                        '새 계정 만들기', '계정 만들기',
                        'nieuwe account maken', 'skapa nytt konto', 'opprett ny konto', 'opret ny konto', 'luo uusi tili', 'utwórz nowe konto', 'creare cont nou'
                    ];

                    for (var j = 0; j < btns.length; j++) {
                        var b = btns[j];
                        if (b.offsetWidth <= 0 || b.offsetHeight <= 0) continue;
                        var text = (b.innerText || b.value || b.getAttribute('aria-label') || '').trim().toLowerCase();
                        if (!text || text.length > 70) continue;
                        var isNeg = negativeWords.some(function(w) { return text.includes(w); });
                        if (isNeg) continue;
                        if (createKeywords.some(function(k) { return text.indexOf(k) !== -1; })) {
                            return b;
                        }
                    }
                    return null;
                }

                function findMbasicGetStartedButton() {
                    if (hasRegFormFields()) return null;

                    var startedKeywords = [
                        'get started', 'get start', 'start', 'continue', 'next',
                        'শুরু করুন', 'চালিয়ে যান', 'এগিয়ে যান', 'যোগ দিন', 'শুরু',
                        'शुरू करें', 'आगे बढ़ें', 'जारी रखें', 'आगे',
                        'mulai', 'lanjutkan', 'berikutnya',
                        'empezar', 'comenzar', 'continuar', 'siguiente',
                        'commencer', 'démarrer', 'continuer', 'suivant',
                        'começar', 'iniciar', 'avançar', 'continuar',
                        'loslegen', 'starten', 'weiter', 'fortfahren',
                        'inizia', 'continua', 'avanti',
                        'başlayın', 'başla', 'devam', 'ileri',
                        'bắt đầu', 'tiếp tục', 'tiếp',
                        'เริ่มต้น', 'ดำเนินการต่อ', 'ถัดไป',
                        'ابدأ', 'بدء', 'متابعة', 'التالي',
                        'начать', 'далее', 'продолжить',
                        'شروع کریں', 'آگے बढ़یں', 'جاری رکھیں',
                        '开始', '继续', '下一步',
                        '次へ', '始める',
                        '시작하기', '시작', '계속'
                    ];

                    var selectors = [
                        'button[type="submit"]',
                        'input[type="submit"]',
                        'button[data-sigil*="next"]',
                        'div[role="button"][data-sigil*="next"]',
                        'button[class*="submit"]',
                        'button[class*="next"]',
                        'div[role="button"]',
                        'a[role="button"]',
                        'button'
                    ];

                    for (var s = 0; s < selectors.length; s++) {
                        var els = document.querySelectorAll(selectors[s]);
                        for (var i = 0; i < els.length; i++) {
                            var b = els[i];
                            if (b.offsetWidth <= 0 || b.offsetHeight <= 0 || b.disabled) continue;
                            var text = (b.innerText || b.value || b.getAttribute('aria-label') || '').trim().toLowerCase();
                            if (!text || text.length > 50) continue;
                            var isNeg = negativeWords.some(function(w) { return text.includes(w); });
                            if (isNeg) continue;
                            if (startedKeywords.some(function(k) { return text.indexOf(k) !== -1; })) {
                                return b;
                            }
                        }
                    }
                    return null;
                }

                function findWebPhoneInput() {
                    var el = document.querySelector('input[type="tel"]') ||
                        document.querySelector('input[autocomplete="tel"]') ||
                        document.querySelector('input[inputmode="tel"]') ||
                        document.querySelector('input[name="reg_email__"]') ||
                        document.querySelector('input[name="contactpoint"]');
                    if (!el || el.offsetWidth <= 0 || el.offsetHeight <= 0) return null;
                    var cs = null;
                    try { cs = getComputedStyle(el); } catch (e) {}
                    if (cs && (cs.display === 'none' || cs.visibility === 'hidden' || cs.opacity === '0')) return null;
                    var r = el.getBoundingClientRect();
                    if (!r || r.width < 20 || r.height < 14 || r.bottom < 0 || r.top > window.innerHeight) return null;
                    var t = (el.type || '').toLowerCase();
                    var im = (el.getAttribute('inputmode') || '').toLowerCase();
                    if (t === 'email' || im === 'email' || t === 'password') return null;
                    return el;
                }

                function unlockWebPhoneInputCurtain() {
                    var existing = document.getElementById('rc_phone_secure_overlay');
                    if (existing && existing.parentNode) {
                        try { existing.parentNode.removeChild(existing); } catch (e) {}
                    }
                    var locked = document.querySelectorAll('input[data-rc-phone-locked="1"]');
                    for (var i = 0; i < locked.length; i++) {
                        try {
                            locked[i].readOnly = false;
                            locked[i].removeAttribute('readonly');
                            locked[i].style.pointerEvents = '';
                            locked[i].removeAttribute('data-rc-phone-locked');
                        } catch (e) {}
                    }
                }

                function lockWebPhoneInputWithCurtain(target) {
                    if (!target) {
                        unlockWebPhoneInputCurtain();
                        return;
                    }
                    try {
                        target.setAttribute('data-rc-phone-locked', '1');
                        if (!target.readOnly) {
                            target.readOnly = true;
                            target.setAttribute('readonly', 'readonly');
                        }
                        target.style.pointerEvents = 'none';
                        if (document.activeElement === target) target.blur();
                    } catch (e) {}
                    var existing = document.getElementById('rc_phone_secure_overlay');
                    var parentDiv = target.closest('div[role="group"], label') || target.parentElement;
                    if (!parentDiv) return;
                    if (existing) {
                        if (existing.parentNode !== parentDiv) {
                            try { existing.parentNode.removeChild(existing); } catch (e) {}
                        } else {
                            return;
                        }
                    }
                    try {
                        if (getComputedStyle(parentDiv).position === 'static') {
                            parentDiv.style.position = 'relative';
                        }
                        var overlay = document.createElement('div');
                        overlay.id = 'rc_phone_secure_overlay';
                        overlay.style.cssText = 'position:absolute;inset:-2px;width:calc(100% + 4px);min-height:48px;height:calc(100% + 4px);background:#0B1220;color:#38BDF8;border:1.5px solid #38BDF8;z-index:999999;display:flex;flex-direction:column;align-items:center;justify-content:center;border-radius:10px;font-weight:700;font-size:12.5px;pointer-events:auto;user-select:none;';
                        overlay.innerHTML = '🔒 Auto Number Shield Active<span style="font-size:10.5px;color:#94A3B8;font-weight:400;">Manual input disabled • Auto filling</span>';
                        ['touchstart', 'touchend', 'mousedown', 'mouseup', 'click', 'focus'].forEach(function(evt) {
                            overlay.addEventListener(evt, function(ev) {
                                ev.preventDefault();
                                ev.stopPropagation();
                            }, true);
                        });
                        parentDiv.appendChild(overlay);
                    } catch (e) {}
                }

                function stepRunner() {
                    var now = Date.now();
                    if (window.__rcStepLockUntil && now < window.__rcStepLockUntil) {
                        return;
                    }
                    if (isPageBusy()) {
                        return;
                    }
                    var currentHost = (window.location && window.location.hostname ? window.location.hostname : '').toLowerCase();
                    var currentPath = (window.location && window.location.pathname ? window.location.pathname : '').toLowerCase();
                    if (currentHost === 'mbasic.facebook.com' ||
                        ((currentHost === 'm.facebook.com' || currentHost === 'www.facebook.com' || currentHost === 'facebook.com') &&
                            (currentPath === '' || currentPath === '/' || currentPath.indexOf('/reg') === 0 || currentPath.indexOf('/r.php') === 0 || currentPath.indexOf('/login') === 0 || currentPath.indexOf('/registration') === 0))
                    ) {
                        window.location.replace('${Z.FACEBOOK_REG_URL}locale=$safeLocaleParam');
                        return;
                    }

                    // Step 1: Detect and click Create Account on limited.facebook.com landing / login page
                    var mbasicCreate = findMbasicCreateButton();
                    if (mbasicCreate) {
                        if (!window.__rcLastCreateClick || (now - window.__rcLastCreateClick) > 3200) {
                            window.__rcLastCreateClick = now;
                            window.__rcStepLockUntil = now + 1100;
                            window.__rcCreateClicked = true;
                            if (isMbasicLink(mbasicCreate)) {
                                window.location.replace('${Z.FACEBOOK_REG_URL}locale=$safeLocaleParam');
                            } else {
                                performDomClick(mbasicCreate);
                            }
                        }
                        return;
                    }

                    // Step 2: Detect and click Get Started on the Join Facebook splash screen
                    var mbasicStarted = findMbasicGetStartedButton();
                    if (mbasicStarted) {
                        if (!window.__rcLastGetStartedClick || (now - window.__rcLastGetStartedClick) > 2800) {
                            window.__rcLastGetStartedClick = now;
                            window.__rcStepLockUntil = now + 1000;
                            window.__rcGetStartedClicked = true;
                            performDomClick(mbasicStarted);
                        }
                        return;
                    }

                    // Step 3: Handle phone number curtain lock
                    var phoneInputTarget = findWebPhoneInput();
                    if (phoneInputTarget && !done.phoneNext && !window.__rcPhoneSubmitted && (phoneInputTarget.value || '').length < 6) {
                        lockWebPhoneInputWithCurtain(phoneInputTarget);
                    } else {
                        unlockWebPhoneInputCurtain();
                    }

                    // Step 4: First Name and Last Name inputs (both unified and split screen supported)
                    var fNameInput = document.querySelector('input[name="firstname"], input[name="first_name"], input[data-sigil*="firstname"]');
                    var lNameInput = document.querySelector('input[name="lastname"], input[name="last_name"], input[data-sigil*="lastname"]');
                    if (fNameInput && fNameInput.offsetWidth > 0 && (!fNameInput.value || !done.name)) {
                        done.name = true;
                        done.firstName = true;
                        window.__rcStepLockUntil = now + 900;
                        setVal(fNameInput, "$safeFName");
                        if (lNameInput && lNameInput.offsetWidth > 0) {
                            done.lastName = true;
                            setVal(lNameInput, "$safeLName");
                        }
                        setTimeout(function() { triggerNext(); }, $stepClickDelay);
                        return;
                    } else if (lNameInput && lNameInput.offsetWidth > 0 && (!lNameInput.value || !done.lastName)) {
                        done.lastName = true;
                        window.__rcStepLockUntil = now + 900;
                        setVal(lNameInput, "$safeLName");
                        setTimeout(function() { triggerNext(); }, $stepClickDelay);
                        return;
                    }

                    // Step 5: Birthday selection
                    var year = document.querySelector('select[name="birthday_year"], #year');
                    var month = document.querySelector('select[name="birthday_month"], #month');
                    var day = document.querySelector('select[name="birthday_day"], #day');
                    var birthdayInput = document.querySelector('input[name="birthday"], input[type="date"]');
                    if (year && year.offsetWidth > 0 && !done.birthday) {
                        done.birthday = true;
                        window.__rcStepLockUntil = now + 900;
                        year.value = '$birthYear';
                        if (month) month.value = '$birthMonth';
                        if (day) day.value = '$birthDay';
                        year.dispatchEvent(new Event('change', { bubbles: true }));
                        if (month) month.dispatchEvent(new Event('change', { bubbles: true }));
                        if (day) day.dispatchEvent(new Event('change', { bubbles: true }));
                        setTimeout(function() { triggerNext(); }, $stepClickDelay);
                        return;
                    } else if (birthdayInput && birthdayInput.offsetWidth > 0 && !done.birthday) {
                        done.birthday = true;
                        window.__rcStepLockUntil = now + 900;
                        var bMonthStr = '$birthMonth'.padStart(2, '0');
                        var bDayStr = '$birthDay'.padStart(2, '0');
                        setVal(birthdayInput, '$birthYear-' + bMonthStr + '-' + bDayStr);
                        setTimeout(function() { triggerNext(); }, $stepClickDelay);
                        return;
                    }

                    // Step 6: Phone number request & submission
                    var phoneInput = findWebPhoneInput();
                    if (phoneInput) {
                        if (phoneInput.value.length < 5 && !done.phoneReq) {
                            done.phoneReq = true;
                            if (window.AndroidBridge) window.AndroidBridge.requestAutoNumber();
                        } else if (phoneInput.value.length >= 6 && !done.phoneNext) {
                            done.phoneNext = true;
                            window.__rcPhoneSubmitted = true;
                            window.__rcStepLockUntil = now + 1000;
                            unlockWebPhoneInputCurtain();
                            setTimeout(function() { triggerNext(); }, $stepClickDelay);
                        }
                        return;
                    }

                    // Step 7: Gender selection
                    if (!done.gender) {
                        var genderRadio = document.querySelector('input[name="sex"][value="$genderValue"]');
                        var genderLabel = genderRadio ? (genderRadio.closest('label') || genderRadio.parentElement) : null;
                        var isRadioAreaVisible = genderRadio && (
                            (genderRadio.offsetWidth > 0 && genderRadio.offsetHeight > 0) ||
                            (genderLabel && genderLabel.offsetWidth > 0 && genderLabel.offsetHeight > 0)
                        );
                        if (isRadioAreaVisible) {
                            done.gender = true;
                            window.__rcStepLockUntil = now + 900;
                            if (genderLabel && genderLabel !== genderRadio) {
                                try { genderLabel.click(); } catch (e) {}
                            }
                            try { genderRadio.click(); } catch (e) {}
                            genderRadio.checked = true;
                            genderRadio.dispatchEvent(new Event('input', { bubbles: true }));
                            genderRadio.dispatchEvent(new Event('change', { bubbles: true }));
                            setTimeout(function() { triggerNext(); }, $stepClickDelay);
                            return;
                        }
                        var roleRadios = document.querySelectorAll('div[role="radio"], [role="radiogroup"] [role="button"], span[role="radio"]');
                        if (roleRadios && roleRadios.length >= 2) {
                            var femaleRe = /^(female|woman|নারী|মহিলা|স্ত্রী|महिला|स्त्री|perempuan|wanita|أنثى|mujer|femme|feminino|weiblich|donna|kadın|nữ|ผู้หญิง|babae|женский|жіноча|خاتون|زن|महिला|பெண்|మహిళ|સ્ત્રી|ਔਰਤ|ಮಹಿಳೆ|സ്ത്രീ|ස්ත්‍රී|အမျိုးသမီး|ស្រី|女|女性|여|여성|kobieta|vrouw|kvinna|kvinne|kvinde|nainen|žena|nő|femeie|γυναίκα|נקבה|mwanamke|mace|ሴት|vroulik)$/i;
                            var maleRe = /^(male|man|পুরুষ|ছেলে|पुरुष|laki-laki|pria|lelaki|ذكر|hombre|homme|masculino|männlich|uomo|erkek|nam|ผู้ชาย|lalaki|мужской|чоловіча|مرد|पुरुष|ஆண்|పురుషుడు|પુરુષ|ਪੁਰਸ਼|ಪುരുಷ|പുരുഷൻ|පුරුෂ|အမျိုးသား|ប្រុស|男|男性|남|남성|mężczyzna|man|mand|mies|muž|férfi|bărbat|άνδρας|זכר|mwanamume|namiji|ወንድ|manlik)$/i;
                            var targetRe = ("$genderType" === "female") ? femaleRe : maleRe;
                            var hasFemale = false, hasMale = false, matchedRoleEl = null;
                            for (var rIdx = 0; rIdx < roleRadios.length; rIdx++) {
                                var rr = roleRadios[rIdx];
                                if (rr.offsetWidth <= 0 && rr.offsetHeight <= 0) continue;
                                var rTxt = (rr.innerText || rr.getAttribute('aria-label') || '').trim();
                                if (femaleRe.test(rTxt)) hasFemale = true;
                                if (maleRe.test(rTxt)) hasMale = true;
                                if (targetRe.test(rTxt)) matchedRoleEl = rr;
                            }
                            if (hasFemale && hasMale && matchedRoleEl) {
                                done.gender = true;
                                window.__rcStepLockUntil = now + 900;
                                try { matchedRoleEl.click(); } catch (e) {}
                                matchedRoleEl.dispatchEvent(new Event('change', { bubbles: true }));
                                setTimeout(function() { triggerNext(); }, $stepClickDelay);
                                return;
                            }
                        }
                    }

                    // Step 8: Password input
                    var passInput = document.querySelector('input[type="password"], input[name="reg_passwd__"]');
                    if (passInput && passInput.offsetWidth > 0 && !done.pass) {
                        var p = $savedPassLiteral;
                        if (!p || p.trim() === "") {
                            if (window.AndroidBridge && !window.passAlertTriggered) {
                                window.passAlertTriggered = true;
                                window.AndroidBridge.notifyMissingPassword();
                            }
                            return;
                        }
                        if (passInput.value.length === 0) {
                            done.pass = true;
                            window.__rcStepLockUntil = now + 900;
                            setVal(passInput, p);
                            setTimeout(function() { triggerNext(); }, $stepClickDelay);
                        }
                        return;
                    }

                    // Step 9: Agree / Terms submission
                    if (!done.agree) {
                        var agreeList = [
                            'i agree', 'agree', 'আমি সম্মত', 'সম্মত', 'আমি একমত', 'একমত', 'मैं सहमत हूँ', 'सहमत',
                            'متفق ہوں', 'موافقم', 'saya setuju', 'setuju', 'sumasang-ayon',
                            'acepto', 'j’accepte', 'j\'accepte', 'concordo', 'ich stimme zu',
                            'accetto', 'kabul ediyorum', 'tôi đồng ý', 'ฉันตกลง', 'أوافق',
                            'согласен', 'принимаю', 'погоджуюся', 'zgadzam się', 'akkoord',
                            '동의', '同意', '同意する', 'অ্যাগ্রি', 'সাইন আপ'
                        ];
                        var agreeBtns = document.querySelectorAll('button, input[type="submit"], div[role="button"], a[role="button"]');
                        for (var aIdx = 0; aIdx < agreeBtns.length; aIdx++) {
                            var ab = agreeBtns[aIdx];
                            if (ab.offsetWidth <= 0 || ab.offsetHeight <= 0 || ab.disabled) continue;
                            var aTxt = (ab.innerText || ab.value || ab.getAttribute('aria-label') || '').trim().toLowerCase();
                            if (agreeList.indexOf(aTxt) !== -1) {
                                done.agree = true;
                                window.__rcStepLockUntil = now + 1200;
                                setTimeout(function() { performDomClick(ab); }, $stepClickDelay);
                                return;
                            }
                        }
                    }
                }

                window.fbAutoPulse = function() { try { stepRunner(); } catch (e) {} };
                setInterval(stepRunner, $dynamicSpeedInterval);
                try {
                    var fbObs = new MutationObserver(function() {
                        if (!window.__fbMutPending) {
                            window.__fbMutPending = true;
                            setTimeout(function() { window.__fbMutPending = false; stepRunner(); }, 180);
                        }
                    });
                    if (document.documentElement) fbObs.observe(document.documentElement, { childList: true, subtree: true });
                } catch (e) {}
                stepRunner();
            })();
        """.trimIndent()
    }

    private fun buildBgIdentifyScript(
        slotIndex: Int,
        phoneNumber: String,
        alreadySubmitted: Boolean
    ): String {
        val initSubmitted = if (alreadySubmitted) "true" else "false"
        return """
            (function() {
                try {
                    Object.defineProperty(document, 'hidden', { get: function() { return false; }, configurable: true });
                    Object.defineProperty(document, 'visibilityState', { get: function() { return 'visible'; }, configurable: true });
                    document.hasFocus = function() { return true; };
                } catch (e) {}
                if (window.bgScriptAttached) {
                    if ($initSubmitted) window.bgHasSubmitted = true;
                    if (typeof window.bgCheckPulse === 'function') window.bgCheckPulse();
                    return;
                }
                window.bgScriptAttached = true;
                window.bgHasSubmitted = window.bgHasSubmitted || $initSubmitted;

                var exactNotFound = "the phone number or email address that you've entered doesn't match an account.";
                var partialNotFound = "doesn't match an account";
                var otherNotFound = "no search results";

                function setVal(el, val) {
                    var setter = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value')?.set ||
                        Object.getOwnPropertyDescriptor(Object.getPrototypeOf(el), 'value')?.set;
                    if (setter) setter.call(el, val); else el.value = val;
                    el.dispatchEvent(new Event('input', { bubbles: true }));
                    el.dispatchEvent(new Event('change', { bubbles: true }));
                }

                function checkStatus() {
                    var href = (window.location && window.location.href ? window.location.href : '').toLowerCase();
                    if (window.bgHasSubmitted && (
                        href.indexOf('/recover/') !== -1 ||
                        href.indexOf('/checkpoint/') !== -1 ||
                        href.indexOf('/login/device-based') !== -1 ||
                        href.indexOf('/login/reauth') !== -1 ||
                        href.indexOf('recover/initiate') !== -1 ||
                        href.indexOf('recover/code') !== -1
                    )) {
                        if (window.BgCheckBridge && !window.bgReported) {
                            window.bgReported = true;
                            window.BgCheckBridge.onCheckResult($slotIndex, false, "$phoneNumber");
                        }
                        return true;
                    }

                    var bodyText = document.body ? (document.body.innerText || '').toLowerCase() : '';
                    if (bodyText.indexOf("something went wrong") !== -1 ||
                        bodyText.indexOf("sorry, something went wrong") !== -1 ||
                        bodyText.indexOf("please try again later") !== -1 ||
                        bodyText.indexOf("you're temporarily blocked") !== -1 ||
                        bodyText.indexOf("misusing this feature") !== -1) {
                        if (window.BgCheckBridge && !window.bgReported) {
                            window.bgReported = true;
                            window.BgCheckBridge.onSomethingWrong($slotIndex, "$phoneNumber");
                        }
                        return true;
                    }

                    var errBox = document.querySelector('#login_identify_search_error_msg, div[role="alert"], div[data-sigil="m_login_notice"], .uiBoxRed, #error_box');
                    var errText = errBox ? (errBox.innerText || '').toLowerCase() : '';
                    if (bodyText.indexOf(exactNotFound) !== -1 ||
                        bodyText.indexOf(partialNotFound) !== -1 ||
                        bodyText.indexOf(otherNotFound) !== -1 ||
                        bodyText.indexOf("your search did not return any results") !== -1 ||
                        bodyText.indexOf("couldn't find your account") !== -1 ||
                        bodyText.indexOf("we couldn't find") !== -1 ||
                        bodyText.indexOf("couldn't find an account") !== -1 ||
                        bodyText.indexOf("didn't match any account") !== -1 ||
                        bodyText.indexOf("no account found") !== -1 ||
                        bodyText.indexOf("no accounts found") !== -1 ||
                        bodyText.indexOf("no account matches") !== -1 ||
                        bodyText.indexOf("unable to find") !== -1 ||
                        bodyText.indexOf("try again with other information") !== -1 ||
                        errText.indexOf(partialNotFound) !== -1 ||
                        errText.indexOf("no search results") !== -1 ||
                        errText.indexOf("couldn't find") !== -1 ||
                        errText.indexOf("no account") !== -1 ||
                        errText.indexOf("invalid") !== -1) {
                        if (window.BgCheckBridge && !window.bgReported) {
                            window.bgReported = true;
                            window.BgCheckBridge.onCheckResult($slotIndex, true, "$phoneNumber");
                        }
                        return true;
                    }

                    var hasRecoverUi = (
                        bodyText.indexOf("choose a way to log in") !== -1 ||
                        bodyText.indexOf("send code via") !== -1 ||
                        bodyText.indexOf("we'll send you a code") !== -1 ||
                        bodyText.indexOf("we found") !== -1 ||
                        bodyText.indexOf("try another way") !== -1 ||
                        bodyText.indexOf("enter your password") !== -1 ||
                        bodyText.indexOf("reset your password") !== -1 ||
                        bodyText.indexOf("is this your account") !== -1 ||
                        bodyText.indexOf("choose your account") !== -1 ||
                        bodyText.indexOf("select your account") !== -1 ||
                        bodyText.indexOf("these accounts matched") !== -1 ||
                        bodyText.indexOf("confirm via") !== -1 ||
                        bodyText.indexOf("log in as") !== -1 ||
                        bodyText.indexOf("account has been disabled") !== -1 ||
                        bodyText.indexOf("your account is locked") !== -1 ||
                        !!document.querySelector('input[name="recover_method"], input[name="cuid"], a[href*="/recover/"], form[action*="/recover/"]')
                    );
                    var hasSearchInput = !!document.querySelector('input[name="email"], input#identify_email');
                    if (hasRecoverUi || (window.bgHasSubmitted && !hasSearchInput && !!document.querySelector('input[type="password"]'))) {
                        if (window.BgCheckBridge && !window.bgReported) {
                            window.bgReported = true;
                            window.BgCheckBridge.onCheckResult($slotIndex, false, "$phoneNumber");
                        }
                        return true;
                    }
                    return false;
                }

                function tick() {
                    if (window.bgReported) return true;
                    if (checkStatus()) return true;

                    if (!window.bgHasSubmitted) {
                        var input = document.querySelector('input[name="email"]') ||
                            document.querySelector('input#identify_email') ||
                            document.querySelector('input[type="tel"]') ||
                            document.querySelector('input[type="text"]');

                        if (input) {
                            window.bgHasSubmitted = true;
                            setVal(input, "$phoneNumber");
                            if (window.BgCheckBridge && typeof window.BgCheckBridge.onSubmitted === 'function') {
                                window.BgCheckBridge.onSubmitted($slotIndex, "$phoneNumber");
                            }

                            var submitBtn = document.querySelector('button[type="submit"]') ||
                                document.querySelector('input[type="submit"]') ||
                                document.querySelector('#did_submit') ||
                                document.querySelector('button[name="did_submit"]');
                            if (submitBtn) {
                                submitBtn.click();
                            } else {
                                var form = input.closest('form');
                                if (form) form.submit();
                            }
                        }
                    }
                    return false;
                }

                window.bgCheckPulse = function() {
                    if (tick() && window.bgFastPoll) {
                        clearInterval(window.bgFastPoll);
                        window.bgFastPoll = null;
                    }
                };

                if (tick()) return;

                try {
                    var bgObs = new MutationObserver(function() {
                        if (window.bgReported) { bgObs.disconnect(); return; }
                        window.bgCheckPulse();
                    });
                    if (document.documentElement) {
                        bgObs.observe(document.documentElement, { childList: true, subtree: true, characterData: true });
                    }
                } catch (e) {}

                if (!window.bgFastPoll) {
                    window.bgFastPoll = setInterval(function() {
                        if (tick()) {
                            clearInterval(window.bgFastPoll);
                            window.bgFastPoll = null;
                        }
                    }, 25);
                }
            })();
        """.trimIndent()
    }

    private fun buildTwoFaAutomationScript(): String {
        val rawPass = getEffectiveCurrentPassword()
        val quotedPass = JSONObject.quote(rawPass)
        return """
            (function() {
                try {
                    Object.defineProperty(document, 'hidden', { get: function() { return false; }, configurable: true });
                    Object.defineProperty(document, 'visibilityState', { get: function() { return 'visible'; }, configurable: true });
                    document.hasFocus = function() { return true; };
                } catch (e) {}
                window.__twoFaSavedPass = $quotedPass;
                if (window.twoFaRunnerActive) {
                    if (typeof window.twoFaPulse === 'function') window.twoFaPulse();
                    return;
                }
                window.twoFaRunnerActive = true;

                var state = {
                    profile: false,
                    passAttempts: 0,
                    lastPassTryAt: 0,
                    lastTriedPass: '',
                    passFailed: false,
                    missingPassNotified: false,
                    method: false,
                    key: false,
                    enter: false,
                    code: false,
                    done: false
                };

                function isVisible(el) {
                    if (!el) return false;
                    var rect = el.getBoundingClientRect ? el.getBoundingClientRect() : null;
                    return (el.offsetWidth > 0 || el.offsetHeight > 0 || (rect && rect.width > 0 && rect.height > 0));
                }

                function setVal(el, val) {
                    try { el.focus(); } catch (e) {}
                    try {
                        var tracker = el._valueTracker;
                        if (tracker && typeof tracker.setValue === 'function') {
                            tracker.setValue(el.value === val ? '' : el.value);
                        }
                    } catch (e) {}
                    var s = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value')?.set ||
                            Object.getOwnPropertyDescriptor(Object.getPrototypeOf(el), 'value')?.set;
                    if (s) s.call(el, val); else el.value = val;
                    try {
                        el.dispatchEvent(new InputEvent('beforeinput', { bubbles: true, cancelable: true, inputType: 'insertText', data: val }));
                    } catch (e) {}
                    try {
                        el.dispatchEvent(new InputEvent('input', { bubbles: true, cancelable: true, inputType: 'insertText', data: val }));
                    } catch (e) {
                        el.dispatchEvent(new Event('input', { bubbles: true }));
                    }
                    el.dispatchEvent(new Event('change', { bubbles: true }));
                    try {
                        el.dispatchEvent(new KeyboardEvent('keydown', { bubbles: true, key: 'a', code: 'KeyA' }));
                        el.dispatchEvent(new KeyboardEvent('keyup', { bubbles: true, key: 'a', code: 'KeyA' }));
                    } catch (e) {}
                }

                function triggerClick(el) {
                    if (!el) return false;
                    try {
                        if (typeof PointerEvent === 'function') {
                            el.dispatchEvent(new PointerEvent('pointerdown', { bubbles: true, cancelable: true, pointerId: 1, pointerType: 'touch' }));
                        }
                        ['mousedown', 'mouseup'].forEach(function(evtName) {
                            el.dispatchEvent(new MouseEvent(evtName, { bubbles: true, cancelable: true, view: window }));
                        });
                        if (typeof PointerEvent === 'function') {
                            el.dispatchEvent(new PointerEvent('pointerup', { bubbles: true, cancelable: true, pointerId: 1, pointerType: 'touch' }));
                        }
                    } catch (e) {}
                    try { el.click(); } catch (e) {}
                    return true;
                }

                function isEnabledBtn(el) {
                    if (!el || !isVisible(el)) return false;
                    if (el.disabled) return false;
                    if (el.getAttribute('aria-disabled') === 'true') return false;
                    return true;
                }

                function clickBtn(reg) {
                    var btns = document.querySelectorAll('button, div[role="button"], input[type="submit"], a[role="button"]');
                    for (var i = 0; i < btns.length; i++) {
                        var b = btns[i];
                        if (!isEnabledBtn(b)) continue;
                        var t = (b.innerText || b.textContent || b.value || b.getAttribute('aria-label') || '').trim();
                        if (reg.test(t)) {
                            return triggerClick(b);
                        }
                    }
                    return false;
                }

                function clickPasswordSubmit(passInput) {
                    var continueReg = /Continue|চালিয়ে যান|এগিয়ে যান|Submit|জমা|নিশ্চিত|Log in|Sign in|Next|পরবর্তী|Lanjutkan|Siguiente|Suivant|Weiter|Avanti|Continuar|Tiếp tục|التالي|Далее/i;
                    if (clickBtn(continueReg)) return true;
                    var container = (passInput.closest && (passInput.closest('form') || passInput.closest('div[role="dialog"]'))) || null;
                    if (container) {
                        var skipReg = /forgot|ভুলে|back|ফিরে|close|বন্ধ|cancel|বাতিল|show|hide|দেখান|লুকান|see/i;
                        var candidates = container.querySelectorAll('button[type="submit"], input[type="submit"], button, div[role="button"]');
                        for (var k = candidates.length - 1; k >= 0; k--) {
                            var sub = candidates[k];
                            if (!isEnabledBtn(sub)) continue;
                            var subText = (sub.innerText || sub.textContent || sub.value || sub.getAttribute('aria-label') || '').trim();
                            if (subText && !skipReg.test(subText)) {
                                return triggerClick(sub);
                            }
                        }
                    }
                    try {
                        passInput.dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter', code: 'Enter', keyCode: 13, which: 13, bubbles: true, cancelable: true }));
                        passInput.dispatchEvent(new KeyboardEvent('keypress', { key: 'Enter', code: 'Enter', keyCode: 13, which: 13, bubbles: true, cancelable: true }));
                        passInput.dispatchEvent(new KeyboardEvent('keyup', { key: 'Enter', code: 'Enter', keyCode: 13, which: 13, bubbles: true, cancelable: true }));
                    } catch (e) {}
                    return false;
                }

                function findReal2FaSecretKey() {
                    var bodyText = document.body ? (document.body.innerText || '') : '';
                    var match = bodyText.match(/\b([A-Z2-7]{4}[\s\-]+[A-Z2-7]{4}[\s\-]+[A-Z2-7]{4}[\s\-]+[A-Z2-7]{4}[\s\-]+[A-Z2-7]{4}[\s\-]+[A-Z2-7]{4}[\s\-]+[A-Z2-7]{4}[\s\-]+[A-Z2-7]{4})\b/i);
                    if (match && match[1]) {
                        return match[1].trim();
                    }
                    return null;
                }

                function twoFaLoop() {
                    var body = document.body ? (document.body.innerText || '') : '';
                    var bodyLower = body.toLowerCase();

                    // 1. Check password prompt FIRST so profile cards/headers on the password dialog are never misclicked
                    var passInputs = document.querySelectorAll('input[type="password"], input[name="pass"], input[name="password"], input[autocomplete="current-password"], input[aria-label*="Password" i], input[placeholder*="Password" i], input[aria-label*="পাসওয়ার্ড"], input[placeholder*="পাসওয়ার্ড"]');
                    for (var i = 0; i < passInputs.length; i++) {
                        var passInput = passInputs[i];
                        if (isVisible(passInput) && !passInput.disabled && !passInput.readOnly) {
                            var passToUse = (window.__twoFaSavedPass || '').trim();
                            if (passToUse && passToUse !== state.lastTriedPass) {
                                state.lastTriedPass = passToUse;
                                state.passFailed = false;
                                state.passAttempts = 0;
                                state.missingPassNotified = false;
                            }
                            if (!passToUse) {
                                if (!state.missingPassNotified) {
                                    state.missingPassNotified = true;
                                    if (window.TwoFaBridge && typeof window.TwoFaBridge.onMissingPassword === 'function') {
                                        window.TwoFaBridge.onMissingPassword();
                                    }
                                }
                                return;
                            }
                            if (bodyLower.indexOf('incorrect password') !== -1 ||
                                bodyLower.indexOf('wrong password') !== -1 ||
                                bodyLower.indexOf('password you entered is incorrect') !== -1 ||
                                bodyLower.indexOf('পাসওয়ার্ড ভুল') !== -1 ||
                                bodyLower.indexOf('সঠিক নয়') !== -1) {
                                state.passFailed = true;
                                return;
                            }
                            var busySpinner = document.querySelector('div[role="progressbar"], [aria-busy="true"]');
                            if (busySpinner && isVisible(busySpinner)) {
                                return;
                            }
                            var now = Date.now();
                            if (!state.passFailed && state.passAttempts < 6 && (now - state.lastPassTryAt > 1800)) {
                                state.lastPassTryAt = now;
                                state.passAttempts++;
                                setVal(passInput, passToUse);
                                (function(targetInp) {
                                    setTimeout(function() {
                                        clickPasswordSubmit(targetInp);
                                    }, 400);
                                })(passInput);
                            }
                            return;
                        }
                    }

                    // 2. Check 2FA method radio selection
                    var radios = document.querySelectorAll('input[type="radio"]');
                    if (radios.length > 0 && !state.method && !findReal2FaSecretKey()) {
                        state.method = true;
                        var rad = radios[0];
                        rad.click(); rad.checked = true; rad.dispatchEvent(new Event('change', { bubbles: true }));
                        setTimeout(function() { clickBtn(/Continue|Next|চালিয়ে যান|পরবর্তী|Lanjutkan|Siguiente|Suivant|Weiter|Avanti|Continuar|Tiếp tục|التالي|Далее/i); }, 400);
                        return;
                    }

                    // 3. Extract 2FA secret key
                    if (!state.key) {
                        var realKey = findReal2FaSecretKey();
                        if (realKey) {
                            state.key = true;
                            if (window.TwoFaBridge) {
                                window.TwoFaBridge.onKeyFound(realKey);
                            }
                            setTimeout(function() {
                                if (clickBtn(/Enter code|Next|কোড লিখুন|পরবর্তী|Continue|চালিয়ে যান|Lanjutkan|Siguiente|Suivant|Weiter|Avanti|Continuar|Tiếp tục|التالي|Далее/i)) {
                                    state.enter = true;
                                }
                            }, 600);
                            return;
                        }
                    }

                    // 4. Fill 6-digit TOTP code
                    if (window.generatedTotpCode && !state.code) {
                        var inputs = document.querySelectorAll('input[type="text"], input[inputmode="numeric"], input[name*="code"], input[placeholder*="6"]');
                        var codeInput = null;
                        for (var j = 0; j < inputs.length; j++) {
                            var inp = inputs[j];
                            if (isVisible(inp) && !inp.closest('form')?.querySelector('input[type="password"]')) {
                                codeInput = inp;
                                break;
                            }
                        }
                        if (codeInput) {
                            state.code = true;
                            setVal(codeInput, window.generatedTotpCode);
                            setTimeout(function() {
                                clickBtn(/Next|Continue|চালিয়ে যান|পরবর্তী|Submit|নিশ্চিত|Lanjutkan|Confirm|Siguiente|Suivant|Weiter|Avanti|Continuar|Tiếp tục|التالي|Далее/i);
                            }, 500);
                            return;
                        }
                    }

                    // 5. Done button
                    if (!state.done) {
                        if (clickBtn(/^Done$|^সম্পন্ন$|^সমাপ্ত$|^Selesai$|^Listo$|^Terminé$|^Fertig$|^Concluído$|^Готово$|^تم$/i)) {
                            state.done = true;
                            if (window.TwoFaBridge && typeof window.TwoFaBridge.on2FaFinished === 'function') {
                                window.TwoFaBridge.on2FaFinished();
                            }
                            return;
                        }
                    }

                    // 6. Account / Profile selector row (only when no password/radio/key/code screen is visible)
                    if (!state.profile) {
                        var rows = document.querySelectorAll('div[role="listitem"] div[role="button"], div[role="button"][tabindex="0"]');
                        for (var i = 0; i < rows.length; i++) {
                            var rText = (rows[i].innerText || '').toLowerCase();
                            var isHelper = rText.includes('forgot') || rText.includes('help') || rText.includes('learn more') || rText.includes('privacy') || rText.includes('terms') || rText.includes('back') || rText.includes('close');
                            if (!isHelper && (rText.includes('facebook') || rows[i].querySelector('img')) && isVisible(rows[i])) {
                                state.profile = true;
                                triggerClick(rows[i]);
                                return;
                            }
                        }
                    }
                }

                window.twoFaPulse = function() { try { twoFaLoop(); } catch (e) {} };
                setInterval(twoFaLoop, 300);
                try {
                    var twoFaObs = new MutationObserver(function() {
                        if (!window.__twoFaMutPending) {
                            window.__twoFaMutPending = true;
                            setTimeout(function() { window.__twoFaMutPending = false; twoFaLoop(); }, 30);
                        }
                    });
                    if (document.documentElement) twoFaObs.observe(document.documentElement, { childList: true, subtree: true });
                } catch (e) {}
                twoFaLoop();
            })();
        """.trimIndent()
    }

    private fun checkOverlayPermissionOnBubbleEnable(enabled: Boolean) {
        OtpForegroundService.syncBubbles(appContext)
        if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(appContext)) {
            openDialog(ActiveDialog.PermissionManager)
        }
    }

    fun toggleBubbleFirstName(enabled: Boolean) {
        sp.edit().putBoolean(KEY_BUBBLE_FIRST_NAME, enabled).apply()
        _uiState.update { it.copy(showBubbleFirstName = enabled) }
        checkOverlayPermissionOnBubbleEnable(enabled)
    }
    fun toggleBubbleLastName(enabled: Boolean) {
        sp.edit().putBoolean(KEY_BUBBLE_LAST_NAME, enabled).apply()
        _uiState.update { it.copy(showBubbleLastName = enabled) }
        checkOverlayPermissionOnBubbleEnable(enabled)
    }
    fun toggleBubbleGen(enabled: Boolean) {
        sp.edit().putBoolean(KEY_BUBBLE_GEN, enabled).apply()
        _uiState.update { it.copy(showBubbleGen = enabled) }
        checkOverlayPermissionOnBubbleEnable(enabled)
    }
    fun toggleBubbleSheet(enabled: Boolean) {
        sp.edit().putBoolean(KEY_BUBBLE_SHEET, enabled).apply()
        _uiState.update { it.copy(showBubbleSheet = enabled) }
        checkOverlayPermissionOnBubbleEnable(enabled)
    }
    fun toggleBubbleNumber(enabled: Boolean) {
        sp.edit().putBoolean(KEY_BUBBLE_NUMBER, enabled).apply()
        _uiState.update { it.copy(showBubbleNumber = enabled) }
        checkOverlayPermissionOnBubbleEnable(enabled)
    }
    fun toggleBubbleAutoLite(enabled: Boolean) {
        sp.edit().putBoolean(KEY_BUBBLE_AUTO_LITE, enabled).apply()
        _uiState.update { it.copy(showBubbleAutoLite = enabled) }
        if (!enabled) {
            com.example.service.FbLiteAccessibilityService.stopAutomation(appContext)
        }
        OtpForegroundService.syncBubbles(appContext)
        if (enabled) {
            val snap = com.example.service.PermissionStatusHelper.snapshot(appContext)
            if (!snap.overlayGranted || !snap.accessibilityGranted) {
                openDialog(ActiveDialog.PermissionManager)
            }
        }
    }
    fun toggleBubbleProxy(enabled: Boolean) {
        sp.edit().putBoolean(KEY_BUBBLE_PROXY, enabled).apply()
        _uiState.update { it.copy(showBubbleProxy = enabled) }
        checkOverlayPermissionOnBubbleEnable(enabled)
    }

    fun syncFromPrefs() {
        val latestSheet = sp.getString(KEY_SAVED_SHEET, "") ?: ""
        val latest2Fa = sp.getString(KEY_LAST_2FA_SECRET, "") ?: ""
        val passCfg = PasswordHelper.readConfig(sp)
        _uiState.update { cur ->
            if (cur.savedSheetData != latestSheet ||
                cur.last2FaSecret != latest2Fa ||
                cur.savedPassword != passCfg.manualPassword ||
                cur.isRandomPassword != passCfg.isRandomPassword ||
                cur.usePasswordDate != passCfg.useDateSuffix ||
                cur.passwordDateSuffix != passCfg.dateSuffix ||
                cur.activeSessionPassword != passCfg.activeSessionPassword
            ) {
                cur.copy(
                    savedSheetData = latestSheet,
                    last2FaSecret = latest2Fa,
                    savedPassword = passCfg.manualPassword,
                    isRandomPassword = passCfg.isRandomPassword,
                    usePasswordDate = passCfg.useDateSuffix,
                    passwordDateSuffix = passCfg.dateSuffix,
                    activeSessionPassword = passCfg.activeSessionPassword
                )
            } else {
                cur
            }
        }
    }

    fun onBubbleFirstNameClick() {
        val state = _uiState.value
        val gender = state.autoCreateGender
        val activeRange = state.rangeInput.trim().ifEmpty { state.selectedRid.trim() }
        val idx = sp.getInt("bubble_name_idx", 0)
        val triple = DefaultNameBank.getName(gender, idx, activeRange)
        sp.edit()
            .putInt("bubble_current_pair_idx", idx)
            .putInt("bubble_name_idx", idx + 1)
            .apply()
        copyToClipboard(appContext, "First Name", triple.first, showToast = false)
        showToast("First Name Copied: ${triple.first}")
    }

    fun onBubbleLastNameClick() {
        val state = _uiState.value
        val gender = state.autoCreateGender
        val activeRange = state.rangeInput.trim().ifEmpty { state.selectedRid.trim() }
        val pairIdx = sp.getInt("bubble_current_pair_idx", sp.getInt("bubble_name_idx", 0))
        val triple = DefaultNameBank.getName(gender, pairIdx, activeRange)
        copyToClipboard(appContext, "Last Name", triple.second, showToast = false)
        showToast("Last Name Copied: ${triple.second}")
    }

    fun onBubbleGenClick(clipText: String = "") {
        val clipSecret = clipText.replace(Regex("[\\s\\-]"), "").trim().uppercase()
        val isClipValidSecret = clipSecret.length >= 16 && clipSecret.matches(Regex("^[A-Z2-7]+=*$"))
        val storedSecret = _uiState.value.last2FaSecret
            .ifEmpty { sp.getString(KEY_LAST_2FA_SECRET, "") ?: "" }
            .replace(Regex("[\\s\\-]"), "")
            .trim()
            .uppercase()

        val activeSecret = when {
            isClipValidSecret -> clipSecret
            storedSecret.length >= 16 -> storedSecret
            else -> ""
        }

        if (activeSecret.isNotEmpty()) {
            try {
                val code = TotpHelper.generateTOTP(activeSecret)
                copyToClipboard(appContext, "2FA Code", code, showToast = false)
                _uiState.update { it.copy(otpStatus = "2FA: $code") }
                showToast("Auth 2FA: $code")
                return
            } catch (_: Exception) {}
        }

        val rndCode = String.format(java.util.Locale.US, "%06d", Random().nextInt(1000000))
        copyToClipboard(appContext, "Auth Code", rndCode, showToast = false)
        _uiState.update { it.copy(otpStatus = "Auth: $rndCode") }
        showToast("Auth Code: $rndCode")
    }

    fun onBubbleSheetClick() {
        openDialog(ActiveDialog.SheetEditor)
    }

    fun onBubbleNumberClick() {
        val state = _uiState.value
        if (state.isAllocatingNumber || state.isVerifyingNumber) {
            showToast("⏳ নাম্বার রিকোয়েস্ট চলছে...")
            return
        }
        val targetRange = state.rangeInput.trim().ifEmpty { state.selectedRid.trim() }
        if (targetRange.isEmpty()) {
            showToast("❌ অনুগ্রহ করে রেঞ্জ কোড লিখুন!")
            return
        }
        if (state.rangeInput.trim().isEmpty()) {
            _uiState.update { it.copy(rangeInput = targetRange) }
        }
        sp.edit().putString(KEY_PERSISTENT_RANGE, targetRange).apply()
        executeNumberAllocation(targetRange)
    }

    fun onBubbleAutoLiteClick() {
        if (!com.example.service.PermissionStatusHelper.isAccessibilityServiceEnabled(appContext)) {
            showToast("⚠️ Permission Manager থেকে Accessibility চালু করুন!")
            openDialog(ActiveDialog.PermissionManager)
            return
        }
        if (!hasPasswordConfigured()) {
            showToast("⚠️ পাসওয়ার্ড সেট করা নেই! দয়া করে পাসওয়ার্ড সেট করুন অথবা Random Pass চালু করুন।")
            openDialog(ActiveDialog.PasswordManager)
            return
        }
        if (com.example.service.FbLiteAccessibilityService.isAutomationRunning.value) {
            com.example.service.FbLiteAccessibilityService.stopAutomation(appContext)
            return
        }
        val pm = appContext.packageManager
        val candidatePackages = com.example.service.FbLiteAccessibilityService.discoverInstalledTargetPackages(appContext)
        val launchIntent = candidatePackages.firstNotNullOfOrNull { pkg ->
            try {
                pm.getLaunchIntentForPackage(pkg)
            } catch (_: Throwable) {
                null
            }
        }
        val started = com.example.service.FbLiteAccessibilityService.startAutomation(appContext)
        if (!started) {
            showToast("⚠️ Accessibility Service সংযুক্ত হচ্ছে, আবার চাপ দিন!")
            return
        }
        if (launchIntent != null) {
            launchIntent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                appContext.startActivity(launchIntent)
            } catch (_: Throwable) {
                showToast("🚀 Auto Create ON — আপনার FB / Messenger / Clone অ্যাপটি ওপেন করুন!")
            }
        } else {
            showToast("🚀 Auto Create ON — আপনার FB / Messenger / Clone অ্যাপটি ওপেন করুন!")
        }
    }

    fun onBubbleProxyClick() {
        proxyStartedByAutoFlow = false
        val current = AppProxyEngine.runtimeState.value
        if (current.isConnected || current.isEnabled) {
            disconnectAppProxy()
            return
        }
        if (current.isAutoResolving) {
            showToast("⏳ Proxy কানেক্ট হচ্ছে...")
            return
        }
        val savedCandidate = current.activeProfile.takeIf { it.isValid }
            ?: current.savedProfiles.firstOrNull { it.isValid }
        if (savedCandidate != null) {
            connectAppProxy(savedCandidate)
            return
        }
        viewModelScope.launch {
            val phone = sp.getString(KEY_LAST_ALLOCATED_NUMBER, "") ?: ""
            showToast("🛡️ Connecting Proxy...")
            val autoRes = kotlinx.coroutines.withTimeoutOrNull(8500L) {
                AppProxyEngine.connectBestProxyForAgree(
                    context = appContext,
                    phoneNumber = phone,
                    fallbackCountryIso = ""
                )
            }
            if (autoRes?.connected == true) {
                OtpForegroundService.ensureRunning(
                    appContext,
                    "Proxy ${autoRes.flag} ${autoRes.countryCode}"
                )
                if (!com.example.service.FbLiteVpnService.isPermissionGranted(appContext)) {
                    _vpnPermissionRequests.tryEmit(Unit)
                }
                showToast("🛡️ Proxy ON: ${autoRes.flag} ${autoRes.countryName} (${autoRes.source})")
            } else {
                showToast(autoRes?.message?.ifBlank { "⚠️ Proxy সেট করা নেই" } ?: "⚠️ Proxy সেট করা নেই")
                openProxySettingsDialog()
            }
        }
    }

    private fun parseCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            if (ch == '"') {
                if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                    cur.append('"')
                    i++
                } else {
                    inQuotes = !inQuotes
                }
            } else if (ch == ',' && !inQuotes) {
                result.add(cur.toString().trim())
                cur.setLength(0)
            } else {
                cur.append(ch)
            }
            i++
        }
        result.add(cur.toString().trim())
        return result
    }

    fun getSheetEditorColCount(): Int {
        val savedCols = sp.getInt(KEY_SHEET_COL_COUNT, 5).coerceAtLeast(1)
        val raw = _uiState.value.savedSheetData
        if (raw.isBlank()) return savedCols
        val maxParsed = raw.trim().split("\n")
            .filter { it.isNotBlank() }
            .maxOfOrNull { parseCsvLine(it).size } ?: 0
        return maxOf(savedCols, maxParsed).coerceAtLeast(1)
    }

    fun getSheetEditorRows(): List<List<String>> {
        val colsCount = getSheetEditorColCount()
        val raw = _uiState.value.savedSheetData
        if (raw.isBlank()) return List(6) { List(colsCount) { "" } }
        val rows = raw.trim().split("\n").filter { it.isNotBlank() }
        val parsed = rows.map { rowStr ->
            val cols = parseCsvLine(rowStr)
            List(colsCount) { idx -> cols.getOrElse(idx) { "" } }
        }
        return if (parsed.size < 6) {
            parsed + List(6 - parsed.size) { List(colsCount) { "" } }
        } else {
            parsed
        }
    }

    fun saveSheetEditorRows(rows: List<List<String>>, colCount: Int = 5) {
        val safeCols = colCount.coerceAtLeast(1)
        val sb = StringBuilder()
        for (row in rows) {
            if (row.any { it.isNotBlank() }) {
                val formattedCols = (0 until safeCols).map { idx ->
                    val cell = row.getOrElse(idx) { "" }.trim().replace("\"", "\"\"")
                    if (cell.isEmpty()) "" else "\"$cell\""
                }
                sb.append(formattedCols.joinToString(",")).append("\n")
            }
        }
        val updated = sb.toString()
        sp.edit()
            .putString(KEY_SAVED_SHEET, updated)
            .putInt(KEY_SHEET_COL_COUNT, safeCols)
            .apply()
        _uiState.update { it.copy(savedSheetData = updated, activeDialog = ActiveDialog.None) }
        showToast("✅ Sheet Saved Successfully!")
    }

    fun showToast(msg: String) {
        Handler(Looper.getMainLooper()).post {
            Toast.makeText(appContext, msg, Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCleared() {
        OtpForegroundService.unregisterBubbleNumberHandler(bubbleNumberHandler)
        pendingFloatingNumberCallback = null
        uidCookieWatcherJob?.cancel()
        fbAutoHeartbeatJob?.cancel()
        twoFaHeartbeatJob?.cancel()
        bgCheckHeartbeatJob?.cancel()
        autoPpTimeoutJob?.cancel()
        autoPpHeartbeatJob?.cancel()
        autoUidCheckCloseJob?.cancel()
        uidCheckJob?.cancel()
        agentLockObserverJob?.cancel()
        appUpdateObserverJob?.cancel()
        appUpdateDownloadJob?.cancel()
        broadcastNoticesJob?.cancel()
        walletProfileJob?.cancel()
        walletHistoryJob?.cancel()
        walletPaymentMethodsJob?.cancel()
        walletMinWithdrawJob?.cancel()
        cancelAllBgChecks()
        super.onCleared()
    }

    companion object {
        private const val PREF_NAME = "FBToolSecretStore"
        private const val KEY_PASSWORD = "permanent_password"
        private const val KEY_SAVED_SHEET = "saved_excel_sheet_data_v12"
        private const val KEY_SHEET_COL_COUNT = "saved_excel_sheet_col_count_v1"
        private const val KEY_UID_CHECK_STATUSES = "uid_check_statuses_v1"
        private const val KEY_PERSISTENT_RANGE = "persistent_range_input"
        private const val KEY_SHEET_MODE = "sheet_mode_type_v1"
        private const val KEY_SPEED_MULTIPLIER = "automation_speed_multiplier_v1"
        private const val KEY_LAST_ALLOCATED_NUMBER = "last_allocated_number_v1"
        private const val KEY_LAST_2FA_SECRET = "last_saved_2fa_secret_key"
        private const val KEY_ACTIVE_API_PROVIDER = "active_api_provider_v1"
        private const val KEY_STEX_API_KEY = "stex_api_key"
        private const val KEY_RC_API_KEY = "rc_api_key"
        private const val KEY_MK_API_KEY = "mk_api_key"
        private const val KEY_SL_API_KEY = "sl_api_key"
        private const val KEY_ARZEN_API_KEY = "arzen_api_key"
        private const val KEY_SL_COUNTRY_CODE = "selected_sl_country_code_v1"
        private const val KEY_SL_BATCH_TAG = "selected_sl_batch_tag_v1"
        private const val KEY_USER_SAVED_RC_API_KEY = "user_saved_rc_api_key_v1"
        private const val KEY_RC_BASE_URL = "rc_base_url_v1"
        private const val KEY_CHECK_VERIFICATION = "is_number_verification_enabled_v1"
        private const val KEY_SELECTED_RANGE = "selected_range_rid"
        private const val KEY_SAVED_MAIL_MOD_LIST = "saved_mail_mod_list_v1"
        private const val KEY_MAIL_MOD_INDEX = "saved_mail_mod_index_v1"
        private const val KEY_LAST_USED_MAIL_DETAILS = "last_used_mail_full_details_v1"
        private const val KEY_DONGVAN_API_KEY = "dongvan_api_key_v1"
        private const val KEY_CUSTOM_NAMES_LIST = "saved_custom_names_list_v1"
        private const val KEY_NAME_INDEX = "saved_custom_name_index_v1"
        private const val KEY_IS_DARK_THEME = "is_dark_theme_v1"
        private const val KEY_FB_LOCALE = "selected_fb_locale_v1"
        private const val KEY_AUTO_CREATE_GENDER = "auto_create_gender_v1"
        private const val KEY_AUTO_CREATE_PLATFORM = "auto_create_platform_v1"
        private const val KEY_USE_REAL_DEVICE_IDENTITY = "use_real_phone_device_v1"
        private const val KEY_COOKIE_CAPTURE_MODE = "cookie_capture_mode_v1"
        private const val KEY_BUBBLE_FIRST_NAME = "shortcut_bubble_firstname_v1"
        private const val KEY_BUBBLE_LAST_NAME = "shortcut_bubble_lastname_v1"
        private const val KEY_BUBBLE_GEN = "shortcut_bubble_gen_v1"
        private const val KEY_BUBBLE_SHEET = "shortcut_bubble_sheet_v1"
        private const val KEY_BUBBLE_NUMBER = "shortcut_bubble_number_v1"
        private const val KEY_BUBBLE_AUTO_LITE = "shortcut_bubble_autolite_v1"
        private const val KEY_BUBBLE_PROXY = "shortcut_bubble_proxy_v1"

        const val DESKTOP_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36"
    }
}
