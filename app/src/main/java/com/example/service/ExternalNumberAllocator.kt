package com.example.service

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.OtpForegroundService
import com.example.data.AgentLockManager
import com.example.data.FastNumberChecker
import com.example.data.NumberAllocResult
import com.example.data.NumberApiProvider
import com.example.data.NumberProbeOutcome
import com.example.data.OtpManager
import com.example.data.RcApiClient
import com.example.data.Z
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume

sealed class ExternalNumberOutcome {
    data class Success(val number: String, val isCheckedFresh: Boolean) : ExternalNumberOutcome()
    data class Failure(val message: String) : ExternalNumberOutcome()
}

object ExternalNumberAllocator {

    private const val PREF_NAME = "FBToolSecretStore"
    private const val PREF_ACTIVE_PROVIDER = "active_api_provider_v1"
    private const val PREF_STEX_API_KEY = "stex_api_key"
    private const val PREF_RC_API_KEY = "rc_api_key"
    private const val PREF_MK_API_KEY = "mk_api_key"
    private const val PREF_SL_API_KEY = "sl_api_key"
    private const val PREF_ARZEN_API_KEY = "arzen_api_key"
    private const val PREF_SL_COUNTRY_CODE = "selected_sl_country_code_v1"
    private const val PREF_SL_BATCH_TAG = "selected_sl_batch_tag_v1"
    private const val PREF_PERSISTENT_RANGE = "persistent_range_input"
    private const val PREF_SELECTED_RANGE = "selected_range_rid"
    private const val PREF_CHECK_VERIFICATION = "is_number_verification_enabled_v1"
    private const val PREF_LAST_ALLOCATED_NUMBER = "last_allocated_number_v1"

    fun isCheckEnabled(context: Context): Boolean {
        val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return sp.getBoolean(PREF_CHECK_VERIFICATION, true)
    }

    fun getRawRange(context: Context): String {
        val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return (sp.getString(PREF_PERSISTENT_RANGE, "") ?: "").trim()
            .ifEmpty { (sp.getString(PREF_SELECTED_RANGE, "") ?: "").trim() }
    }

    fun getTargetRange(context: Context): String {
        val route = resolveEffectiveRoute(context, getRawRange(context))
        return route.targetRid
    }

    fun getActiveProvider(context: Context): NumberApiProvider {
        val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val saved = NumberApiProvider.fromId(sp.getString(PREF_ACTIVE_PROVIDER, null))
        if (getApiKey(context, saved).isNotEmpty()) return saved
        return NumberApiProvider.entries.firstOrNull { getApiKey(context, it).isNotEmpty() } ?: saved
    }

    fun resolveEffectiveRoute(context: Context, rawRange: String): com.example.data.ResolvedRangeRoute {
        val fallbackProvider = getActiveProvider(context)
        val route = RcApiClient.resolveRangeRoute(rawRange, fallbackProvider)
        if (!route.wasPrefixed && getApiKey(context, route.provider).isEmpty()) {
            val configured = NumberApiProvider.entries.firstOrNull { getApiKey(context, it).isNotEmpty() }
            if (configured != null) {
                return route.copy(provider = configured)
            }
        }
        return route
    }

    fun isPanelActive(context: Context, provider: NumberApiProvider): Boolean {
        val config = AgentLockManager.getEffectiveConfig(context)
        return if (config.isLocked) config.isPanelActive(provider) else true
    }

    fun getApiKey(context: Context, provider: NumberApiProvider = getActiveProvider(context)): String {
        val config = AgentLockManager.getEffectiveConfig(context)
        if (config.isLocked) {
            return config.activeKey(provider)
        }
        val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return when (provider) {
            NumberApiProvider.STEX -> {
                if (sp.contains(PREF_STEX_API_KEY)) {
                    (sp.getString(PREF_STEX_API_KEY, "") ?: "").trim()
                } else {
                    val legacy = (sp.getString(PREF_RC_API_KEY, "") ?: "").trim()
                    if (legacy.isNotEmpty() && legacy != Z.DEFAULT_RC_API_KEY.trim()) legacy else ""
                }
            }
            NumberApiProvider.MK_NETWORK -> (sp.getString(PREF_MK_API_KEY, "") ?: "").trim()
            NumberApiProvider.SL_VIRTUAL -> (sp.getString(PREF_SL_API_KEY, "") ?: "").trim()
            NumberApiProvider.ARZEN_SMS -> (sp.getString(PREF_ARZEN_API_KEY, "") ?: "").trim()
        }
    }

    private fun getBaseUrl(provider: NumberApiProvider): String {
        return when (provider) {
            NumberApiProvider.STEX -> Z.STEX_BASE_URL.trim().trimEnd('/')
            NumberApiProvider.MK_NETWORK -> Z.MK_BASE_URL.trim().trimEnd('/')
            NumberApiProvider.SL_VIRTUAL -> Z.SL_BASE_URL.trim().trimEnd('/')
            NumberApiProvider.ARZEN_SMS -> Z.ARZEN_BASE_URL.trim().trimEnd('/')
        }
    }

    /**
     * Allocates (and optionally 2x/Fast-checks) a phone number using the active Provider, Range & Check setting.
     * Supports RC-<range> (MK Network) and RCHUB-<range> (Arzen SMS) prefix routing.
     * Prefers MainViewModel handler when MainActivity is alive so in-app UI & 3x WebView check stay synced;
     * falls back to direct headless allocation + FastNumberChecker when MainActivity is not alive.
     */
    suspend fun requestNumber(context: Context): ExternalNumberOutcome {
        val appCtx = context.applicationContext
        val rawRange = getRawRange(appCtx)
        val isLocked = AgentLockManager.getConfig(appCtx).isLocked
        if (isLocked) {
            val initialRoute = resolveEffectiveRoute(appCtx, rawRange)
            val missingKey = getApiKey(appCtx, initialRoute.provider).isEmpty()
            try {
                AgentLockManager.refreshLiveConfigIfNeeded(
                    appCtx,
                    com.example.data.FirebaseManager.getFirestore(appCtx),
                    force = missingKey
                )
            } catch (_: Throwable) {}
        }
        val route = resolveEffectiveRoute(appCtx, rawRange)
        val provider = route.provider
        val targetRid = route.targetRid
        if (targetRid.isEmpty()) {
            return ExternalNumberOutcome.Failure("❌ অনুগ্রহ করে রেঞ্জ কোড লিখুন!")
        }
        val effectiveLock = AgentLockManager.getEffectiveConfig(appCtx)
        if (effectiveLock.isLocked && !effectiveLock.isPanelActive(provider)) {
            return ExternalNumberOutcome.Failure("⛔ ${provider.displayName} প্যানেলটি অ্যাডমিন বন্ধ রেখেছেন!")
        }
        val apiKey = getApiKey(appCtx, provider)
        if (apiKey.isEmpty()) {
            return if (effectiveLock.isLocked) {
                ExternalNumberOutcome.Failure("⚠️ এজেন্ট থেকে ${provider.displayName} API Key এখনো সেট করা হয়নি!")
            } else {
                ExternalNumberOutcome.Failure("⚠️ অনুগ্রহ করে Menu থেকে ${provider.displayName} API Key সেট করুন!")
            }
        }
        val checkEnabled = isCheckEnabled(appCtx)

        if (OtpForegroundService.hasBubbleNumberHandler()) {
            val vmNumber = suspendCancellableCoroutine<String?> { cont ->
                val dispatched = OtpForegroundService.requestNumberViaHandler { result ->
                    if (cont.isActive) cont.resume(result)
                }
                if (!dispatched && cont.isActive) {
                    cont.resume(null)
                }
            }
            return if (!vmNumber.isNullOrBlank()) {
                ExternalNumberOutcome.Success(vmNumber, checkEnabled)
            } else {
                ExternalNumberOutcome.Failure("⚠️ নাম্বার পাওয়া যায়নি")
            }
        }

        val sp = appCtx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val baseUrl = getBaseUrl(provider)
        val slCountry = (sp.getString(PREF_SL_COUNTRY_CODE, "") ?: "").trim()
        val slBatch = (sp.getString(PREF_SL_BATCH_TAG, "") ?: "").trim()

        if (!checkEnabled) {
            return when (val res = RcApiClient.allocateNumber(baseUrl, apiKey, targetRid, provider, slCountry, slBatch)) {
                is NumberAllocResult.Success -> {
                    saveAndPollNumber(appCtx, sp, res.number, targetRid, baseUrl, apiKey, provider, res.requestId, res.rentalId)
                    ExternalNumberOutcome.Success(res.number, isCheckedFresh = false)
                }
                is NumberAllocResult.OutOfStock -> ExternalNumberOutcome.Failure("⚠️ ${res.message}")
                is NumberAllocResult.Error -> ExternalNumberOutcome.Failure("⚠️ ${res.message}")
            }
        }

        val won = AtomicBoolean(false)
        var winner: NumberAllocResult.Success? = null
        var lastError: String? = null
        coroutineScope {
            for (round in 0 until 6) {
                if (won.get()) break
                val probes = (0 until 3).map {
                    async(Dispatchers.IO) {
                        if (won.get()) return@async null
                        when (val alloc = RcApiClient.allocateNumber(baseUrl, apiKey, targetRid, provider, slCountry, slBatch)) {
                            is NumberAllocResult.Success -> {
                                val outcome = FastNumberChecker.probeNumber(alloc.number)
                                if (outcome == NumberProbeOutcome.FRESH && won.compareAndSet(false, true)) {
                                    alloc
                                } else {
                                    if (provider == NumberApiProvider.SL_VIRTUAL && alloc.rentalId.isNotEmpty()) {
                                        RcApiClient.cancelSlRental(baseUrl, apiKey, alloc.rentalId)
                                    } else if (provider == NumberApiProvider.ARZEN_SMS && alloc.requestId > 0L) {
                                        RcApiClient.cancelArzenNumber(baseUrl, apiKey, alloc.requestId)
                                    }
                                    null
                                }
                            }
                            is NumberAllocResult.OutOfStock -> {
                                lastError = alloc.message
                                null
                            }
                            is NumberAllocResult.Error -> {
                                lastError = alloc.message
                                null
                            }
                        }
                    }
                }.awaitAll()
                winner = probes.firstOrNull { it != null && it.number.isNotBlank() }
                if (winner != null) break
            }
        }

        val found = winner
        return if (found != null && found.number.isNotBlank()) {
            saveAndPollNumber(appCtx, sp, found.number, targetRid, baseUrl, apiKey, provider, found.requestId, found.rentalId)
            ExternalNumberOutcome.Success(found.number, isCheckedFresh = true)
        } else {
            ExternalNumberOutcome.Failure("⚠️ ${lastError ?: "Fresh number পাওয়া যায়নি, আবার চেষ্টা করুন"}")
        }
    }

    private fun saveAndPollNumber(
        context: Context,
        sp: android.content.SharedPreferences,
        phoneNumber: String,
        rid: String,
        baseUrl: String,
        apiKey: String,
        provider: NumberApiProvider,
        requestId: Long,
        rentalId: String
    ) {
        sp.edit().putString(PREF_LAST_ALLOCATED_NUMBER, phoneNumber).apply()
        OtpManager.addNumber(context, phoneNumber, rid)
        BackgroundPollingEngine.startOtpPolling(
            context = context,
            basePath = baseUrl,
            apiKey = apiKey,
            targetNumber = phoneNumber,
            provider = provider,
            requestId = requestId,
            rentalId = rentalId,
            rid = rid
        )
    }
}

data class AppPermissionSnapshot(
    val overlayGranted: Boolean,
    val accessibilityGranted: Boolean,
    val notificationsGranted: Boolean,
    val batteryUnrestricted: Boolean,
    val vpnGranted: Boolean
) {
    val grantedCount: Int
        get() = listOf(
            overlayGranted,
            accessibilityGranted,
            notificationsGranted,
            batteryUnrestricted,
            vpnGranted
        ).count { it }

    val totalCount: Int = 5
    val allGranted: Boolean get() = grantedCount == totalCount
}

object PermissionStatusHelper {

    fun snapshot(context: Context): AppPermissionSnapshot {
        val overlay = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)
        val accessibility = isAccessibilityServiceEnabled(context)
        val notifications = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
        val batteryUnrestricted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
                pm?.isIgnoringBatteryOptimizations(context.packageName) == true
            } catch (_: Throwable) {
                false
            }
        } else {
            true
        }
        val vpn = FbLiteVpnService.isPermissionGranted(context)
        return AppPermissionSnapshot(
            overlayGranted = overlay,
            accessibilityGranted = accessibility,
            notificationsGranted = notifications,
            batteryUnrestricted = batteryUnrestricted,
            vpnGranted = vpn
        )
    }

    fun isAccessibilityServiceEnabled(context: Context): Boolean {
        if (FbLiteAccessibilityService.isServiceConnected.value) return true
        return try {
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: ""
            val fullName = "${context.packageName}/${FbLiteAccessibilityService::class.java.name}"
            val shortName = "${context.packageName}/.service.${FbLiteAccessibilityService::class.java.simpleName}"
            enabledServices.split(':').any { entry ->
                entry.equals(fullName, ignoreCase = true) || entry.equals(shortName, ignoreCase = true)
            }
        } catch (_: Throwable) {
            false
        }
    }
}
