package com.example.data

import android.content.Context
import android.util.Base64
import androidx.core.content.ContextCompat
import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewFeature
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.ServerSocket
import java.net.Socket
import java.net.URI
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

enum class ProxyProtocol(val label: String, val defaultPort: Int) {
    SOCKS5("SOCKS5", 1080),
    HTTP("HTTP", 8080),
    HTTPS("HTTPS", 443),
    SOCKS4("SOCKS4", 1080);

    companion object {
        fun fromString(raw: String?): ProxyProtocol {
            return entries.firstOrNull {
                it.name.equals(raw?.trim(), ignoreCase = true)
            } ?: SOCKS5
        }
    }
}

private val KEYED_COUNTRY_REGEX = Regex(
    "(?i)(country|cr|cc|geo|region|loc|ctry)([-_.:=+;/]+)([A-Za-z]{2})(?=$|[-_.:=+;/@,~])"
)
private val TRAILING_COUNTRY_REGEX = Regex("^(.+[-_.:=+;/,~])([A-Za-z]{2})$")

data class ProxyProfile(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val protocol: ProxyProtocol = ProxyProtocol.SOCKS5,
    val host: String = "",
    val port: Int = 1080,
    val username: String = "",
    val password: String = "",
    val bypassRcApi: Boolean = true,
    val countryCode: String = ""
) {
    val isValid: Boolean
        get() = host.isNotBlank() && port in 1..65535

    val hasCountryTemplate: Boolean
        get() = host.contains("{country}", true) || host.contains("{cc}", true) ||
            username.contains("{country}", true) || username.contains("{cc}", true) ||
            password.contains("{country}", true) || password.contains("{cc}", true)

    fun detectDynamicCountryTag(): String? {
        if (hasCountryTemplate) return "{country}"
        for (field in listOf(username, password)) {
            if (field.isBlank()) continue
            val keyed = KEYED_COUNTRY_REGEX.find(field)
            if (keyed != null && CountryDialCodeHelper.isKnownIsoCode(keyed.groupValues[3])) {
                return keyed.groupValues[3]
            }
            val trailing = TRAILING_COUNTRY_REGEX.find(field)
            if (trailing != null && CountryDialCodeHelper.isKnownIsoCode(trailing.groupValues[2])) {
                return trailing.groupValues[2]
            }
        }
        return null
    }

    val supportsDynamicCountry: Boolean
        get() = detectDynamicCountryTag() != null

    fun withResolvedCountryTemplate(isoCode: String): ProxyProfile {
        val lower = isoCode.trim().lowercase(Locale.US)
        val upper = isoCode.trim().uppercase(Locale.US)

        fun subExplicit(s: String): String = s
            .replace("{country_lower}", lower)
            .replace("{country_upper}", upper)
            .replace("{country}", lower)
            .replace("{COUNTRY}", upper)
            .replace("{cc}", lower)
            .replace("{CC}", upper)

        fun subDynamicField(raw: String): String {
            val afterExplicit = subExplicit(raw)
            if (afterExplicit != raw) return afterExplicit
            if (raw.isBlank()) return raw

            val keyed = KEYED_COUNTRY_REGEX.find(raw)
            if (keyed != null && CountryDialCodeHelper.isKnownIsoCode(keyed.groupValues[3])) {
                val existing = keyed.groupValues[3]
                val replacement = if (existing == existing.uppercase(Locale.US)) upper else lower
                return raw.replaceRange(
                    keyed.groups[3]!!.range,
                    replacement
                )
            }

            val trailing = TRAILING_COUNTRY_REGEX.find(raw)
            if (trailing != null && CountryDialCodeHelper.isKnownIsoCode(trailing.groupValues[2])) {
                val existing = trailing.groupValues[2]
                val replacement = if (existing == existing.uppercase(Locale.US)) upper else lower
                return trailing.groupValues[1] + replacement
            }

            return raw
        }

        return copy(
            host = subExplicit(host),
            username = subDynamicField(username),
            password = subDynamicField(password),
            countryCode = upper
        )
    }

    fun withFreshSessionToken(sessionToken: String): ProxyProfile {
        val cleanToken = sessionToken.filter { it.isLetterOrDigit() }.ifBlank { "rc${System.currentTimeMillis() % 100000}" }
        fun replaceSession(raw: String): String {
            if (raw.isBlank()) return raw
            var out = raw
                .replace("{session}", cleanToken)
                .replace("{SESSION}", cleanToken)
                .replace("{rand}", cleanToken)
                .replace("{sid}", cleanToken)
            val regex = Regex("(?i)(sessid|sessionid|session|sid)([-_.:=+]+)([A-Za-z0-9]+)")
            if (regex.containsMatchIn(out)) {
                out = regex.replace(out) { m ->
                    "${m.groupValues[1]}${m.groupValues[2]}$cleanToken"
                }
            }
            return out
        }
        val nextUser = replaceSession(username)
        val nextPass = replaceSession(password)
        return if (nextUser != username || nextPass != password) {
            copy(username = nextUser, password = nextPass)
        } else {
            this
        }
    }

    fun displayAddress(): String = if (isValid) "$host:$port" else "Not Configured"

    fun displayTitle(): String {
        val cleanName = name.trim()
        return if (cleanName.isNotEmpty()) cleanName else displayAddress()
    }
}

data class ProxyRuntimeState(
    val isEnabled: Boolean = false,
    val isConnected: Boolean = false,
    val isVpnActive: Boolean = false,
    val vpnPermissionNeeded: Boolean = false,
    val isTesting: Boolean = false,
    val isAutoResolving: Boolean = false,
    val autoCountryProxyEnabled: Boolean = true,
    val autoConnectProxyEnabled: Boolean = true,
    val proxyForCheckOnly: Boolean = false,
    val agreeProxyEnabled: Boolean = false,
    val localPort: Int = 0,
    val activeConnections: Int = 0,
    val bytesSent: Long = 0L,
    val bytesReceived: Long = 0L,
    val exitIp: String = "",
    val exitCountry: String = "",
    val exitCountryName: String = "",
    val exitFlag: String = "",
    val targetCountryLabel: String = "",
    val latencyMs: Long = 0L,
    val statusText: String = "Disconnected",
    val lastError: String = "",
    val activeProfile: ProxyProfile = ProxyProfile(),
    val savedProfiles: List<ProxyProfile> = emptyList()
)

data class ProxyTestResult(
    val success: Boolean,
    val exitIp: String = "",
    val country: String = "",
    val countryName: String = "",
    val isp: String = "",
    val latencyMs: Long = 0L,
    val error: String = "",
    val detectedProtocol: ProxyProtocol? = null
)

data class ProxyAutoConnectResult(
    val connected: Boolean,
    val countryCode: String = "",
    val countryName: String = "",
    val flag: String = "",
    val source: String = "",
    val profile: ProxyProfile = ProxyProfile(),
    val message: String = ""
)

object AppProxyEngine {

    private const val PREF_NAME = "RcProxyPrefs"
    private const val KEY_ACTIVE_PROFILE = "active_proxy_profile"
    private const val KEY_SAVED_PROFILES = "saved_proxy_profiles"
    private const val KEY_PROXY_ENABLED = "proxy_enabled"
    private const val KEY_AUTO_COUNTRY_PROXY = "auto_country_proxy_enabled"
    private const val KEY_AUTO_CONNECT_PROXY = "auto_connect_proxy_enabled"
    private const val KEY_PROXY_CHECK_ONLY = "proxy_check_only_enabled"
    private const val KEY_AGREE_PROXY = "agree_proxy_enabled"

    private const val HANDSHAKE_TIMEOUT_MS = 12_000
    private const val PROBE_TIMEOUT_MS = 3_500
    private const val RELAY_IDLE_TIMEOUT_MS = 120_000
    private const val SOCKET_BUFFER_BYTES = 131072
    private const val RELAY_BUFFER_BYTES = 65536
    private const val DNS_CACHE_TTL_MS = 30_000L
    private const val COUNTRY_CACHE_TTL_MS = 8 * 60_000L
    private val IPV4_REGEX = Regex("^\\d{1,3}(\\.\\d{1,3}){3}$")
    private val HTTP_200_REGEX = Regex("^HTTP/\\d\\.\\d\\s+200\\b", RegexOption.IGNORE_CASE)

    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val relayExecutor = Executors.newCachedThreadPool()

    private val _runtimeState = MutableStateFlow(ProxyRuntimeState())
    val runtimeState: StateFlow<ProxyRuntimeState> = _runtimeState.asStateFlow()

    private val activeSockets = ConcurrentHashMap.newKeySet<Socket>()
    private val resolvedAddressesCache = ConcurrentHashMap<String, Pair<List<InetAddress>, Long>>()
    private val verifiedCountryCache = ConcurrentHashMap<String, Pair<ProxyProfile, Long>>()
    private val inFlightCountryFetches = ConcurrentHashMap<String, Deferred<ProxyProfile?>>()

    private val activeConnCounter = AtomicInteger(0)
    private val totalSentCounter = AtomicLong(0L)
    private val totalRecvCounter = AtomicLong(0L)
    private val activeRelayProfileRef = AtomicReference(ProxyProfile())

    @Volatile
    private var serverSocket: ServerSocket? = null

    @Volatile
    private var acceptJob: Job? = null

    @Volatile
    private var autoResolveJob: Job? = null

    @Volatile
    private var currentActiveProfile: ProxyProfile = ProxyProfile()

    @Volatile
    private var savedConfiguredActiveProfile: ProxyProfile = ProxyProfile()

    @Volatile
    private var prefsLoaded = false

    fun ensureInitialized(context: Context) {
        if (!prefsLoaded) {
            synchronized(this) {
                if (!prefsLoaded) {
                    loadFromPrefs(context.applicationContext)
                    prefsLoaded = true
                }
            }
        }
        val state = _runtimeState.value
        if (state.isEnabled && state.activeProfile.isValid && !state.isConnected) {
            start(context.applicationContext, state.activeProfile, persist = false)
        }
    }

    private fun loadFromPrefs(context: Context) {
        val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val activeJson = sp.getString(KEY_ACTIVE_PROFILE, "") ?: ""
        val savedJson = sp.getString(KEY_SAVED_PROFILES, "") ?: ""
        val wasEnabled = sp.getBoolean(KEY_PROXY_ENABLED, false)
        val autoCountry = sp.getBoolean(KEY_AUTO_COUNTRY_PROXY, true)
        val autoConnect = sp.getBoolean(KEY_AUTO_CONNECT_PROXY, true)
        val checkOnly = sp.getBoolean(KEY_PROXY_CHECK_ONLY, false)
        val agreeProxy = sp.getBoolean(KEY_AGREE_PROXY, false)

        val active = decodeProfile(activeJson) ?: ProxyProfile()
        val saved = decodeProfileList(savedJson)
        currentActiveProfile = active
        savedConfiguredActiveProfile = active

        _runtimeState.update {
            it.copy(
                isEnabled = wasEnabled && active.isValid,
                autoCountryProxyEnabled = autoCountry,
                autoConnectProxyEnabled = autoConnect,
                proxyForCheckOnly = checkOnly,
                agreeProxyEnabled = agreeProxy,
                activeProfile = active,
                savedProfiles = saved,
                statusText = if (wasEnabled && active.isValid) "Starting..." else "Disconnected"
            )
        }
    }

    fun setAutoCountryProxyEnabled(context: Context, enabled: Boolean) {
        context.applicationContext
            .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_AUTO_COUNTRY_PROXY, enabled)
            .apply()
        _runtimeState.update { it.copy(autoCountryProxyEnabled = enabled) }
    }

    fun setAutoConnectProxyEnabled(context: Context, enabled: Boolean) {
        context.applicationContext
            .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_AUTO_CONNECT_PROXY, enabled)
            .apply()
        _runtimeState.update { it.copy(autoConnectProxyEnabled = enabled) }
    }

    fun setProxyForCheckOnly(context: Context, enabled: Boolean) {
        context.applicationContext
            .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_PROXY_CHECK_ONLY, enabled)
            .apply()
        _runtimeState.update { it.copy(proxyForCheckOnly = enabled) }
    }

    fun setAgreeProxyEnabled(context: Context, enabled: Boolean) {
        context.applicationContext
            .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_AGREE_PROXY, enabled)
            .apply()
        _runtimeState.update { it.copy(agreeProxyEnabled = enabled) }
    }

    fun saveProfileOnly(context: Context, profile: ProxyProfile, addToSavedList: Boolean = true) {
        val appCtx = context.applicationContext
        currentActiveProfile = profile
        savedConfiguredActiveProfile = profile
        val updatedList = if (addToSavedList && profile.isValid) {
            val current = _runtimeState.value.savedProfiles.toMutableList()
            val idx = current.indexOfFirst {
                it.id == profile.id || (it.host.equals(profile.host, true) && it.port == profile.port && it.protocol == profile.protocol)
            }
            if (idx >= 0) {
                current[idx] = profile
            } else {
                current.add(0, profile)
            }
            current.take(60)
        } else {
            _runtimeState.value.savedProfiles
        }

        val sp = appCtx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        sp.edit()
            .putString(KEY_ACTIVE_PROFILE, encodeProfile(profile).toString())
            .putString(KEY_SAVED_PROFILES, encodeProfileList(updatedList))
            .apply()

        _runtimeState.update {
            it.copy(
                activeProfile = profile,
                savedProfiles = updatedList
            )
        }
    }

    fun saveProfilesBatch(context: Context, profiles: List<ProxyProfile>): Int {
        val valid = profiles.map {
            it.copy(
                host = it.host.trim(),
                username = it.username.trim(),
                password = it.password.trim(),
                countryCode = normalizeCountryIso(it.countryCode)
            )
        }.filter { it.isValid }
        if (valid.isEmpty()) return 0

        val appCtx = context.applicationContext
        val current = _runtimeState.value.savedProfiles.toMutableList()
        for (p in valid.asReversed()) {
            val idx = current.indexOfFirst {
                it.id == p.id || (it.host.equals(p.host, true) && it.port == p.port && it.protocol == p.protocol)
            }
            if (idx >= 0) {
                current[idx] = p
            } else {
                current.add(0, p)
            }
        }
        val updatedList = current.take(60)
        val firstValid = valid.first()
        val sp = appCtx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val editor = sp.edit().putString(KEY_SAVED_PROFILES, encodeProfileList(updatedList))
        if (!currentActiveProfile.isValid) {
            currentActiveProfile = firstValid
            savedConfiguredActiveProfile = firstValid
            editor.putString(KEY_ACTIVE_PROFILE, encodeProfile(firstValid).toString())
        }
        editor.apply()

        _runtimeState.update { st ->
            st.copy(
                activeProfile = if (st.activeProfile.isValid) st.activeProfile else firstValid,
                savedProfiles = updatedList
            )
        }
        return valid.size
    }

    fun deleteSavedProfile(context: Context, profileId: String) {
        val appCtx = context.applicationContext
        val updated = _runtimeState.value.savedProfiles.filterNot { it.id == profileId }
        val sp = appCtx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        sp.edit().putString(KEY_SAVED_PROFILES, encodeProfileList(updated)).apply()
        _runtimeState.update { it.copy(savedProfiles = updated) }
    }

    @Synchronized
    fun start(
        context: Context,
        profile: ProxyProfile,
        persist: Boolean = true,
        targetCountryLabel: String = "",
        expectedCountryIso: String = "",
        skipProtocolHeal: Boolean = false,
        connectionSource: String = ""
    ): Boolean {
        val appCtx = context.applicationContext
        val normalizedProfile = profile.copy(
            host = profile.host.trim(),
            username = profile.username.trim(),
            password = profile.password.trim(),
            countryCode = normalizeCountryIso(profile.countryCode)
        )
        if (!normalizedProfile.isValid) {
            _runtimeState.update {
                it.copy(
                    isEnabled = false,
                    isConnected = false,
                    lastError = "সঠিক Proxy Host ও Port দিন",
                    statusText = "Invalid Proxy"
                )
            }
            return false
        }

        stopInternal(clearPrefsFlag = false)
        currentActiveProfile = normalizedProfile
        activeRelayProfileRef.set(normalizedProfile)
        if (persist) {
            saveProfileOnly(appCtx, normalizedProfile, addToSavedList = true)
        }

        return try {
            val srv = ServerSocket(0, 128, InetAddress.getByName("127.0.0.1"))
            val boundPort = srv.localPort
            serverSocket = srv
            totalSentCounter.set(0L)
            totalRecvCounter.set(0L)
            activeConnCounter.set(0)

            acceptJob = engineScope.launch {
                while (isActive && !srv.isClosed) {
                    try {
                        val client = srv.accept()
                        relayExecutor.execute {
                            handleClientSocket(client, activeRelayProfileRef.get())
                        }
                    } catch (_: Exception) {
                        if (srv.isClosed) break
                    }
                }
            }

            if (persist) {
                appCtx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putBoolean(KEY_PROXY_ENABLED, true)
                    .apply()
            }

            applyWebViewProxyOverride(appCtx, boundPort)

            val initIso = normalizeCountryIso(expectedCountryIso.ifBlank { normalizedProfile.countryCode })
            val initFlag = if (initIso.length == 2) CountryDialCodeHelper.flagForIso(initIso) else ""
            val initCountryName = if (initIso.length == 2) CountryDialCodeHelper.countryNameForIso(initIso) else ""
            val vpnPermReady = com.example.service.FbLiteVpnService.isPermissionGranted(appCtx)

            _runtimeState.update {
                it.copy(
                    isEnabled = true,
                    isConnected = true,
                    vpnPermissionNeeded = !vpnPermReady,
                    isAutoResolving = true,
                    localPort = boundPort,
                    activeConnections = 0,
                    bytesSent = 0L,
                    bytesReceived = 0L,
                    exitIp = "",
                    exitCountry = initIso,
                    exitCountryName = initCountryName,
                    exitFlag = initFlag,
                    targetCountryLabel = targetCountryLabel,
                    latencyMs = 0L,
                    lastError = "",
                    statusText = "Connected (${normalizedProfile.protocol.label} • ${normalizedProfile.host}:${normalizedProfile.port})",
                    activeProfile = normalizedProfile
                )
            }

            if (vpnPermReady) {
                com.example.service.FbLiteVpnService.start(appCtx)
            }

            com.example.service.FloatingOverlayManager.notifyProxyStateChanged(appCtx)
            verifyAndRefreshLiveProxyAsync(appCtx, normalizedProfile, boundPort, persist, skipProtocolHeal)
            true
        } catch (e: Exception) {
            _runtimeState.update {
                it.copy(
                    isEnabled = false,
                    isConnected = false,
                    isVpnActive = false,
                    isAutoResolving = false,
                    localPort = 0,
                    lastError = e.message ?: "Proxy start failed",
                    statusText = "Failed"
                )
            }
            false
        }
    }

    @Synchronized
    fun stop(context: Context) {
        val appCtx = context.applicationContext
        com.example.service.FbLiteVpnService.stop(appCtx)
        stopInternal(clearPrefsFlag = true, context = appCtx)
        clearWebViewProxyOverride(appCtx)
        val restoredProfile = savedConfiguredActiveProfile.takeIf { it.isValid }
        if (restoredProfile != null) {
            currentActiveProfile = restoredProfile
        }
        _runtimeState.update {
            it.copy(
                isEnabled = false,
                isConnected = false,
                isVpnActive = false,
                isAutoResolving = false,
                localPort = 0,
                activeConnections = 0,
                exitIp = "",
                exitCountry = "",
                exitCountryName = "",
                exitFlag = "",
                targetCountryLabel = "",
                latencyMs = 0L,
                statusText = "Disconnected",
                activeProfile = restoredProfile ?: it.activeProfile
            )
        }
        com.example.service.FloatingOverlayManager.notifyProxyStateChanged(appCtx)
    }

    private fun stopInternal(clearPrefsFlag: Boolean, context: Context? = null) {
        try { autoResolveJob?.cancel() } catch (_: Exception) {}
        autoResolveJob = null

        try {
            acceptJob?.cancel()
        } catch (_: Exception) {}
        acceptJob = null

        try {
            serverSocket?.close()
        } catch (_: Exception) {}
        serverSocket = null

        activeSockets.forEach { sock ->
            try { sock.close() } catch (_: Exception) {}
        }
        activeSockets.clear()
        activeConnCounter.set(0)

        if (clearPrefsFlag && context != null) {
            context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_PROXY_ENABLED, false)
                .apply()
        }
    }

    fun setVpnTunnelState(active: Boolean, permissionMissing: Boolean? = null) {
        _runtimeState.update { st ->
            st.copy(
                isVpnActive = active,
                vpnPermissionNeeded = permissionMissing ?: st.vpnPermissionNeeded
            )
        }
    }

    fun startVpnIfProxyConnected(context: Context): Boolean {
        val appCtx = context.applicationContext
        val st = _runtimeState.value
        return if (st.isEnabled && st.isConnected && st.activeProfile.isValid) {
            com.example.service.FbLiteVpnService.start(appCtx)
        } else {
            val granted = com.example.service.FbLiteVpnService.isPermissionGranted(appCtx)
            setVpnTunnelState(active = false, permissionMissing = !granted)
            granted
        }
    }

    fun openTunUpstreamSocket(
        targetHost: String,
        targetPort: Int,
        timeoutMs: Int = HANDSHAKE_TIMEOUT_MS,
        trackTelemetry: Boolean = true,
        socketProtector: ((Socket) -> Unit)? = null
    ): Socket {
        val profile = activeRelayProfileRef.get()
        if (!profile.isValid) {
            throw IllegalStateException("No active proxy profile")
        }
        val sock = connectUpstreamForConnect(profile, targetHost, targetPort, timeoutMs, socketProtector)
        if (trackTelemetry) {
            activeSockets.add(sock)
            val count = activeConnCounter.incrementAndGet()
            publishStats(count)
        }
        return sock
    }

    fun recordTunBytes(sent: Long, received: Long) {
        if (sent > 0L) totalSentCounter.addAndGet(sent)
        if (received > 0L) totalRecvCounter.addAndGet(received)
        publishStats(activeConnCounter.get().coerceAtLeast(0))
    }

    fun onTunConnectionClosed() {
        val remaining = activeConnCounter.decrementAndGet().coerceAtLeast(0)
        publishStats(remaining)
    }

    fun reapplyWebViewOverrideIfActive(context: Context) {
        val state = _runtimeState.value
        if (state.isEnabled && state.isConnected && state.localPort > 0) {
            applyWebViewProxyOverride(context.applicationContext, state.localPort)
        }
    }

    private fun applyWebViewProxyOverride(
        context: Context,
        localPort: Int,
        onApplied: (() -> Unit)? = null
    ) {
        try {
            if (!WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) {
                onApplied?.invoke()
                return
            }
            val config = ProxyConfig.Builder()
                .addProxyRule("http://127.0.0.1:$localPort")
                .addBypassRule("127.0.0.1")
                .addBypassRule("localhost")
                .addBypassRule("*.local")
                .build()
            val executor = ContextCompat.getMainExecutor(context)
            executor.execute {
                try {
                    ProxyController.getInstance().setProxyOverride(config, executor) {
                        onApplied?.invoke()
                    }
                } catch (_: Throwable) {
                    onApplied?.invoke()
                }
            }
        } catch (_: Throwable) {
            onApplied?.invoke()
        }
    }

    private suspend fun awaitWebViewProxyOverrideApplied(context: Context, localPort: Int) {
        if (localPort <= 0) return
        val done = CompletableDeferred<Unit>()
        applyWebViewProxyOverride(context, localPort) {
            if (!done.isCompleted) done.complete(Unit)
        }
        withTimeoutOrNull(850L) { done.await() }
    }

    private fun clearWebViewProxyOverride(context: Context) {
        try {
            if (!WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) return
            val executor = ContextCompat.getMainExecutor(context)
            executor.execute {
                try {
                    ProxyController.getInstance().clearProxyOverride(executor) { }
                } catch (_: Throwable) {}
            }
        } catch (_: Throwable) {}
    }

    fun getJavaNetProxy(isRcOrFirebaseTraffic: Boolean = false): Proxy? {
        val state = _runtimeState.value
        val useProxy = state.isEnabled || (state.proxyForCheckOnly && !isRcOrFirebaseTraffic)
        if (!useProxy || !state.isConnected || state.localPort <= 0) return null
        if (isRcOrFirebaseTraffic && state.activeProfile.bypassRcApi) return null
        return Proxy(Proxy.Type.HTTP, InetSocketAddress("127.0.0.1", state.localPort))
    }

    private fun verifyAndRefreshLiveProxyAsync(
        context: Context,
        profile: ProxyProfile,
        expectedLocalPort: Int,
        persist: Boolean,
        skipProtocolHeal: Boolean
    ) {
        autoResolveJob?.cancel()
        autoResolveJob = engineScope.launch {
            var activeProf = profile
            var res = runIpGeoLookup(activeProf, timeoutMs = 5500)

            // If selected protocol failed (e.g. HTTP proxy configured as SOCKS5), auto-detect & hot-swap protocol
            if (!res.success && !skipProtocolHeal && serverSocket?.localPort == expectedLocalPort && _runtimeState.value.isConnected) {
                val healed = resolveWorkingProtocol(activeProf, timeoutMs = PROBE_TIMEOUT_MS)
                if (healed != null && healed.protocol != activeProf.protocol) {
                    activeProf = healed
                    currentActiveProfile = healed
                    activeRelayProfileRef.set(healed)
                    if (persist) {
                        saveProfileOnly(context, healed, addToSavedList = true)
                    }
                    _runtimeState.update { st ->
                        if (!st.isConnected || st.localPort != expectedLocalPort) return@update st
                        st.copy(
                            activeProfile = healed,
                            lastError = "",
                            statusText = "Auto (${healed.protocol.label} • ${healed.host}:${healed.port})"
                        )
                    }
                    res = runIpGeoLookup(healed, timeoutMs = 5500)
                }
            }

            if (serverSocket?.localPort != expectedLocalPort || !_runtimeState.value.isConnected) {
                return@launch
            }
            if (res.success && res.exitIp.isNotEmpty()) {
                val iso = normalizeCountryIso(res.country)
                val flag = CountryDialCodeHelper.flagForIso(iso)
                val fullCountry = res.countryName.ifBlank {
                    CountryDialCodeHelper.countryNameForIso(iso)
                }
                _runtimeState.update { state ->
                    if (!state.isConnected || state.localPort != expectedLocalPort) return@update state
                    val updatedProfile = if (iso.length == 2 && state.activeProfile.countryCode.isBlank()) {
                        state.activeProfile.copy(countryCode = iso)
                    } else state.activeProfile
                    val updatedSaved = if (iso.length == 2) {
                        state.savedProfiles.map { saved ->
                            if (saved.id == updatedProfile.id && saved.countryCode.isBlank() && !saved.supportsDynamicCountry) {
                                saved.copy(countryCode = iso)
                            } else saved
                        }
                    } else state.savedProfiles
                    state.copy(
                        isAutoResolving = false,
                        exitIp = res.exitIp,
                        exitCountry = iso.ifBlank { state.exitCountry },
                        exitCountryName = fullCountry.ifBlank { state.exitCountryName },
                        exitFlag = if (flag != "🌐") flag else state.exitFlag,
                        latencyMs = res.latencyMs,
                        lastError = "",
                        activeProfile = updatedProfile,
                        savedProfiles = updatedSaved
                    )
                }
                if (iso.length == 2) {
                    val savedSp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                    val curSaved = _runtimeState.value.savedProfiles
                    savedSp.edit().putString(KEY_SAVED_PROFILES, encodeProfileList(curSaved)).apply()
                }
            } else {
                // Fallback check: can proxy at least reach Facebook HTTPS even if GeoIP API was blocked?
                val fbAlive = probeProxyForFacebook(activeProf, timeoutMs = PROBE_TIMEOUT_MS)
                _runtimeState.update { state ->
                    if (state.localPort == expectedLocalPort) {
                        state.copy(
                            isAutoResolving = false,
                            lastError = if (fbAlive) "" else (res.error.ifBlank { "Proxy unreachable or no network" }),
                            statusText = if (fbAlive) state.statusText else "No Network (${activeProf.host}:${activeProf.port})"
                        )
                    } else state
                }
            }
        }
    }

    fun prewarmCountryCandidatesAsync(context: Context, phoneNumber: String) {
        if (!_runtimeState.value.autoCountryProxyEnabled) return
        val info = CountryDialCodeHelper.detectFromPhoneNumber(phoneNumber) ?: return
        val iso = normalizeCountryIso(info.isoCode)
        if (findMatchingSavedProfile(iso) != null) return
        val cached = verifiedCountryCache[iso]
        if (cached != null && System.currentTimeMillis() - cached.second < COUNTRY_CACHE_TTL_MS) return

        engineScope.launch {
            getOrFetchLiveCountryProxy(iso)
        }
    }

    suspend fun connectBestProxyForNumber(
        context: Context,
        phoneNumber: String
    ): ProxyAutoConnectResult = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        ensureInitialized(appCtx)

        val dialInfo = CountryDialCodeHelper.detectFromPhoneNumber(phoneNumber)
            ?: return@withContext ProxyAutoConnectResult(
                connected = false,
                message = "Country dial code undetected"
            )

        connectBestProxyForCountry(
            appCtx = appCtx,
            iso = normalizeCountryIso(dialInfo.isoCode),
            countryName = dialInfo.name,
            flag = dialInfo.flag
        )
    }

    suspend fun connectBestProxyForAgree(
        context: Context,
        phoneNumber: String = "",
        fallbackCountryIso: String = ""
    ): ProxyAutoConnectResult = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        ensureInitialized(appCtx)
        val curState = _runtimeState.value
        if (curState.isConnected && curState.localPort > 0) {
            awaitWebViewProxyOverrideApplied(appCtx, curState.localPort)
            return@withContext ProxyAutoConnectResult(
                connected = true,
                countryCode = curState.exitCountry,
                countryName = curState.exitCountryName.ifBlank { "Active Proxy" },
                flag = curState.exitFlag.ifBlank { "🛡️" },
                source = "Already Active",
                profile = curState.activeProfile
            )
        }

        val dialInfo = if (phoneNumber.isNotBlank()) {
            CountryDialCodeHelper.detectFromPhoneNumber(phoneNumber)
        } else null

        val iso = normalizeCountryIso(
            dialInfo?.isoCode ?: fallbackCountryIso.ifBlank { "US" }
        )
        val countryName = dialInfo?.name
            ?: CountryDialCodeHelper.countryNameForIso(iso).ifBlank { iso }
        val flag = dialInfo?.flag
            ?: CountryDialCodeHelper.flagForIso(iso)

        connectBestProxyForCountry(
            appCtx = appCtx,
            iso = iso,
            countryName = countryName,
            flag = flag
        )
    }

    private suspend fun connectBestProxyForCountry(
        appCtx: Context,
        iso: String,
        countryName: String,
        flag: String
    ): ProxyAutoConnectResult {
        val targetLabel = "$flag $countryName ($iso)"

        _runtimeState.update {
            it.copy(
                isAutoResolving = true,
                targetCountryLabel = targetLabel
            )
        }
        com.example.service.FloatingOverlayManager.notifyProxyStateChanged(appCtx)

        val baseActive = savedConfiguredActiveProfile.takeIf { it.isValid }
            ?: _runtimeState.value.activeProfile.takeIf { it.isValid }

        // Tier 1A: Static Saved User Proxies explicitly matching target country (verified + auto-protocol fixed)
        val staticSavedMatches = _runtimeState.value.savedProfiles.filter {
            it.isValid && !it.supportsDynamicCountry && profileMatchesCountry(it, iso, countryName)
        }
        if (staticSavedMatches.isNotEmpty()) {
            val workingSaved = raceSavedCandidatesWithProtocolFix(staticSavedMatches)
            if (workingSaved != null) {
                val withCc = workingSaved.copy(countryCode = workingSaved.countryCode.ifBlank { iso })
                if (withCc.protocol != staticSavedMatches.firstOrNull { it.id == withCc.id }?.protocol) {
                    saveProfileOnly(appCtx, withCc, addToSavedList = true)
                }
                val started = start(
                    context = appCtx,
                    profile = withCc,
                    persist = false,
                    targetCountryLabel = targetLabel,
                    expectedCountryIso = iso,
                    skipProtocolHeal = true,
                    connectionSource = "Saved $iso"
                )
                if (started) {
                    awaitWebViewProxyOverrideApplied(appCtx, _runtimeState.value.localPort)
                    return ProxyAutoConnectResult(
                        connected = true,
                        countryCode = iso,
                        countryName = countryName,
                        flag = flag,
                        source = "Saved $iso",
                        profile = withCc
                    )
                }
            }
        }

        // Tier 1B: Dynamic Country Username/Template Proxy (trailing '-us'/'_bd', '-country-us', or '{country}')
        val dynamicCandidates = buildList {
            if (baseActive != null && baseActive.supportsDynamicCountry) add(baseActive)
            _runtimeState.value.savedProfiles.forEach { saved ->
                if (saved.isValid && saved.supportsDynamicCountry && saved.id != baseActive?.id) {
                    add(saved)
                }
            }
        }
        for (dynProfile in dynamicCandidates) {
            val resolved = dynProfile.withResolvedCountryTemplate(iso).copy(
                name = "${dynProfile.displayTitle()} [$flag $iso]"
            )
            val workingDyn = resolveWorkingProtocol(resolved, timeoutMs = PROBE_TIMEOUT_MS)
            if (workingDyn != null) {
                val started = start(
                    context = appCtx,
                    profile = workingDyn,
                    persist = false,
                    targetCountryLabel = targetLabel,
                    expectedCountryIso = iso,
                    skipProtocolHeal = true,
                    connectionSource = "Auto-Country -> $iso"
                )
                if (started) {
                    awaitWebViewProxyOverrideApplied(appCtx, _runtimeState.value.localPort)
                    return ProxyAutoConnectResult(
                        connected = true,
                        countryCode = iso,
                        countryName = countryName,
                        flag = flag,
                        source = "User -> ${iso.lowercase(Locale.US)}",
                        profile = workingDyn
                    )
                }
            }
        }

        // Tier 2: Prewarmed cache or live ProxyScrape/GeoNode race for exact country
        val liveCountryProxy = getOrFetchLiveCountryProxy(iso)
        if (liveCountryProxy != null) {
            val namedProxy = liveCountryProxy.copy(
                name = "$flag $iso Auto",
                countryCode = iso
            )
            val started = start(
                context = appCtx,
                profile = namedProxy,
                persist = false,
                targetCountryLabel = targetLabel,
                expectedCountryIso = iso,
                skipProtocolHeal = true,
                connectionSource = "Live Pool $iso"
            )
            if (started) {
                awaitWebViewProxyOverrideApplied(appCtx, _runtimeState.value.localPort)
                return ProxyAutoConnectResult(
                    connected = true,
                    countryCode = iso,
                    countryName = countryName,
                    flag = flag,
                    source = "Live $iso",
                    profile = namedProxy
                )
            }
        }

        // Tier 3 Fallback: If user configured a plain static proxy without country code, verify & connect it
        if (baseActive != null && !baseActive.supportsDynamicCountry && baseActive.countryCode.isBlank()) {
            val workingFallback = resolveWorkingProtocol(baseActive, timeoutMs = PROBE_TIMEOUT_MS)
            if (workingFallback != null) {
                val started = start(
                    context = appCtx,
                    profile = workingFallback,
                    persist = false,
                    targetCountryLabel = "$targetLabel (Fallback)",
                    expectedCountryIso = workingFallback.countryCode,
                    skipProtocolHeal = true,
                    connectionSource = "Saved Fallback"
                )
                if (started) {
                    awaitWebViewProxyOverrideApplied(appCtx, _runtimeState.value.localPort)
                    return ProxyAutoConnectResult(
                        connected = true,
                        countryCode = workingFallback.countryCode.ifBlank { iso },
                        countryName = if (workingFallback.countryCode.isNotBlank()) {
                            CountryDialCodeHelper.countryNameForIso(workingFallback.countryCode)
                        } else "Saved Fallback",
                        flag = if (workingFallback.countryCode.isNotBlank()) {
                            CountryDialCodeHelper.flagForIso(workingFallback.countryCode)
                        } else "🛡️",
                        source = "Saved Fallback",
                        profile = workingFallback
                    )
                }
            }
        }

        _runtimeState.update {
            it.copy(isAutoResolving = false, targetCountryLabel = "")
        }
        com.example.service.FloatingOverlayManager.notifyProxyStateChanged(appCtx)
        return ProxyAutoConnectResult(
            connected = false,
            countryCode = iso,
            countryName = countryName,
            flag = flag,
            message = "No live $flag $countryName proxy right now (Direct)"
        )
    }

    private fun findMatchingSavedProfile(iso: String): ProxyProfile? {
        val state = _runtimeState.value
        val base = savedConfiguredActiveProfile.takeIf { it.isValid } ?: state.activeProfile
        if (base.isValid && base.supportsDynamicCountry) {
            return base
        }
        val name = CountryDialCodeHelper.countryNameForIso(iso)
        return state.savedProfiles.firstOrNull {
            it.isValid && (it.supportsDynamicCountry || profileMatchesCountry(it, iso, name))
        }
    }

    private fun normalizeCountryIso(raw: String): String {
        val clean = raw.trim().uppercase(Locale.US).take(2)
        return if (clean == "UK") "GB" else clean
    }

    private fun profileMatchesCountry(p: ProxyProfile, iso: String, countryName: String): Boolean {
        val normTarget = normalizeCountryIso(iso)
        val normProfile = normalizeCountryIso(p.countryCode)
        if (normProfile.isNotEmpty() && normProfile == normTarget) return true

        val upperName = p.name.uppercase(Locale.US)
        if (upperName.isBlank()) return false
        val isoRegex = Regex("(^|[^A-Z])$normTarget([^A-Z]|$)")
        if (isoRegex.containsMatchIn(upperName)) return true
        if (normTarget == "GB" && Regex("(^|[^A-Z])UK([^A-Z]|$)").containsMatchIn(upperName)) return true
        if (countryName.length >= 4 && p.name.contains(countryName, ignoreCase = true)) return true
        return false
    }

    private suspend fun getOrFetchLiveCountryProxy(iso: String): ProxyProfile? {
        val now = System.currentTimeMillis()
        val cached = verifiedCountryCache[iso]
        if (cached != null && now - cached.second < COUNTRY_CACHE_TTL_MS) {
            return cached.first
        }

        val deferred = inFlightCountryFetches.computeIfAbsent(iso) {
            engineScope.async {
                try {
                    val candidates = fetchLiveProxyCandidatesForCountry(iso)
                    if (candidates.isEmpty()) return@async null
                    val winner = raceCandidatesForFacebook(candidates)
                    if (winner != null) {
                        verifiedCountryCache[iso] = winner to System.currentTimeMillis()
                    }
                    winner
                } catch (_: Exception) {
                    null
                } finally {
                    inFlightCountryFetches.remove(iso)
                }
            }
        }
        return withTimeoutOrNull(3500L) { deferred.await() }
    }

    private suspend fun fetchLiveProxyCandidatesForCountry(iso: String): List<ProxyProfile> = coroutineScope {
        val cleanIso = iso.uppercase(Locale.US)
        val socks5Deferred = async(Dispatchers.IO) {
            fetchProxyScrapeList(cleanIso, ProxyProtocol.SOCKS5)
        }
        val httpDeferred = async(Dispatchers.IO) {
            fetchProxyScrapeList(cleanIso, ProxyProtocol.HTTP)
        }
        val geoNodeDeferred = async(Dispatchers.IO) {
            fetchGeoNodeList(cleanIso)
        }

        val combined = LinkedHashMap<String, ProxyProfile>()
        val lists = listOf(
            socks5Deferred.await(),
            geoNodeDeferred.await(),
            httpDeferred.await()
        )
        for (list in lists) {
            for (p in list) {
                val key = "${p.protocol.name}:${p.host}:${p.port}"
                if (!combined.containsKey(key) && p.isValid) {
                    combined[key] = p.copy(countryCode = cleanIso)
                }
                if (combined.size >= 14) break
            }
            if (combined.size >= 14) break
        }
        combined.values.toList()
    }

    private fun fetchProxyScrapeList(iso: String, protocol: ProxyProtocol): List<ProxyProfile> {
        val protoParam = if (protocol == ProxyProtocol.SOCKS5) "socks5" else "http"
        val urlStr = "https://api.proxyscrape.com/v2/?request=displayproxies&protocol=$protoParam&timeout=4500&country=$iso&ssl=yes&anonymity=all"
        return try {
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 2000
                readTimeout = 2000
                setRequestProperty("User-Agent", "Mozilla/5.0")
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            body.lineSequence()
                .mapNotNull { line -> parseProxyString(line.trim(), protocol) }
                .take(8)
                .toList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun fetchGeoNodeList(iso: String): List<ProxyProfile> {
        val urlStr = "https://proxylist.geonode.com/api/proxy-list?country=$iso&limit=10&page=1&sort_by=upTime&sort_type=desc"
        return try {
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 2000
                readTimeout = 2000
                setRequestProperty("User-Agent", "Mozilla/5.0")
                setRequestProperty("Accept", "application/json")
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            val arr = JSONObject(body).optJSONArray("data") ?: return emptyList()
            val out = mutableListOf<ProxyProfile>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val ip = obj.optString("ip", "").trim()
                val port = obj.optString("port", "").trim().toIntOrNull() ?: continue
                val protos = obj.optJSONArray("protocols")
                val protoStr = protos?.optString(0)?.lowercase(Locale.US).orEmpty()
                val proto = when {
                    protoStr.contains("socks5") -> ProxyProtocol.SOCKS5
                    protoStr.contains("socks4") -> ProxyProtocol.SOCKS4
                    protoStr == "https" -> ProxyProtocol.HTTPS
                    else -> ProxyProtocol.HTTP
                }
                if (ip.isNotEmpty() && port in 1..65535) {
                    out.add(ProxyProfile(protocol = proto, host = ip, port = port, countryCode = iso))
                }
            }
            out
        } catch (_: Exception) {
            emptyList()
        }
    }

    private suspend fun raceSavedCandidatesWithProtocolFix(candidates: List<ProxyProfile>): ProxyProfile? = coroutineScope {
        if (candidates.isEmpty()) return@coroutineScope null
        val winner = CompletableDeferred<ProxyProfile?>()
        val jobs = candidates.take(8).map { candidate ->
            launch(Dispatchers.IO) {
                val resolved = resolveWorkingProtocol(candidate, timeoutMs = PROBE_TIMEOUT_MS)
                if (resolved != null) {
                    winner.complete(resolved)
                }
            }
        }
        val checker = launch(Dispatchers.IO) {
            jobs.forEach { it.join() }
            if (!winner.isCompleted) winner.complete(null)
        }
        val result = withTimeoutOrNull(4500L) { winner.await() }
        jobs.forEach { it.cancel() }
        checker.cancel()
        result
    }

    private suspend fun resolveWorkingProtocol(
        profile: ProxyProfile,
        timeoutMs: Int = PROBE_TIMEOUT_MS
    ): ProxyProfile? = coroutineScope {
        if (!profile.isValid) return@coroutineScope null
        if (probeProxyForFacebook(profile, timeoutMs)) {
            return@coroutineScope profile
        }
        val alternates = listOf(
            ProxyProtocol.HTTP,
            ProxyProtocol.SOCKS5,
            ProxyProtocol.HTTPS,
            ProxyProtocol.SOCKS4
        ).filter { it != profile.protocol }

        val winner = CompletableDeferred<ProxyProfile?>()
        val jobs = alternates.map { alt ->
            launch(Dispatchers.IO) {
                val candidate = profile.copy(protocol = alt)
                if (probeProxyForFacebook(candidate, timeoutMs)) {
                    winner.complete(candidate)
                }
            }
        }
        val checker = launch(Dispatchers.IO) {
            jobs.forEach { it.join() }
            if (!winner.isCompleted) winner.complete(null)
        }
        val found = withTimeoutOrNull(timeoutMs + 400L) { winner.await() }
        jobs.forEach { it.cancel() }
        checker.cancel()
        found
    }

    private suspend fun raceCandidatesForFacebook(candidates: List<ProxyProfile>): ProxyProfile? = coroutineScope {
        if (candidates.isEmpty()) return@coroutineScope null
        val winner = CompletableDeferred<ProxyProfile?>()
        val jobs = candidates.take(10).map { candidate ->
            launch(Dispatchers.IO) {
                if (probeProxyForFacebook(candidate, timeoutMs = PROBE_TIMEOUT_MS)) {
                    winner.complete(candidate)
                }
            }
        }
        val checker = launch(Dispatchers.IO) {
            jobs.forEach { it.join() }
            if (!winner.isCompleted) winner.complete(null)
        }
        val result = withTimeoutOrNull(PROBE_TIMEOUT_MS + 300L) { winner.await() }
        jobs.forEach { it.cancel() }
        checker.cancel()
        result
    }

    private fun probeProxyForFacebook(profile: ProxyProfile, timeoutMs: Int = PROBE_TIMEOUT_MS): Boolean {
        var tunnel: Socket? = null
        var sslSock: SSLSocket? = null
        return try {
            tunnel = connectUpstreamForConnect(profile, "m.facebook.com", 443, timeoutMs)
            sslSock = (SSLSocketFactory.getDefault() as SSLSocketFactory)
                .createSocket(tunnel, "m.facebook.com", 443, true) as SSLSocket
            sslSock.soTimeout = timeoutMs
            sslSock.startHandshake()
            true
        } catch (_: Exception) {
            false
        } finally {
            try { sslSock?.close() } catch (_: Exception) {}
            try { tunnel?.close() } catch (_: Exception) {}
        }
    }

    suspend fun testProxy(profile: ProxyProfile): ProxyTestResult = withContext(Dispatchers.IO) {
        val clean = profile.copy(
            host = profile.host.trim(),
            username = profile.username.trim(),
            password = profile.password.trim(),
            countryCode = normalizeCountryIso(profile.countryCode)
        )
        if (!clean.isValid) {
            return@withContext ProxyTestResult(success = false, error = "Invalid Host or Port")
        }
        _runtimeState.update { it.copy(isTesting = true, lastError = "") }
        var effectiveProfile = clean
        var result = runIpGeoLookup(effectiveProfile, timeoutMs = 6000)

        if (!result.success) {
            val fixed = resolveWorkingProtocol(clean, timeoutMs = PROBE_TIMEOUT_MS)
            if (fixed != null) {
                effectiveProfile = fixed
                val fixedGeo = runIpGeoLookup(fixed, timeoutMs = 6000)
                result = if (fixedGeo.success) {
                    fixedGeo.copy(detectedProtocol = fixed.protocol)
                } else {
                    ProxyTestResult(
                        success = true,
                        exitIp = "${fixed.host}:${fixed.port}",
                        country = fixed.countryCode,
                        countryName = CountryDialCodeHelper.countryNameForIso(fixed.countryCode),
                        isp = "FB Reachable (${fixed.protocol.label})",
                        latencyMs = 0L,
                        detectedProtocol = fixed.protocol
                    )
                }
            }
        }

        if (result.success) {
            val iso = normalizeCountryIso(result.country)
            val flag = CountryDialCodeHelper.flagForIso(iso)
            val fullCountry = result.countryName.ifBlank { CountryDialCodeHelper.countryNameForIso(iso) }
            _runtimeState.update {
                it.copy(
                    isTesting = false,
                    exitIp = result.exitIp,
                    exitCountry = iso,
                    exitCountryName = fullCountry,
                    exitFlag = if (flag != "🌐") flag else it.exitFlag,
                    latencyMs = result.latencyMs,
                    lastError = ""
                )
            }
        } else {
            _runtimeState.update { it.copy(isTesting = false, lastError = result.error) }
        }
        result
    }

    private fun runIpGeoLookup(profile: ProxyProfile, timeoutMs: Int = HANDSHAKE_TIMEOUT_MS): ProxyTestResult {
        val startedMs = System.currentTimeMillis()
        var lastErr = "Connection failed"

        // Lookup 1: ip-api.com (HTTP port 80)
        var upstream: Socket? = null
        try {
            if (profile.protocol == ProxyProtocol.HTTP || profile.protocol == ProxyProtocol.HTTPS) {
                upstream = openBaseProxySocket(profile, timeoutMs)
                upstream.soTimeout = timeoutMs
                val req = buildString {
                    append("GET http://ip-api.com/json/?fields=status,country,countryCode,isp,query HTTP/1.1\r\n")
                    append("Host: ip-api.com\r\n")
                    append("User-Agent: curl/8.0\r\n")
                    append("Accept: application/json\r\n")
                    basicAuthHeader(profile)?.let { auth ->
                        append("Proxy-Authorization: ").append(auth).append("\r\n")
                    }
                    append("Connection: close\r\n\r\n")
                }
                val out = upstream.getOutputStream()
                out.write(req.toByteArray(StandardCharsets.US_ASCII))
                out.flush()
            } else {
                upstream = connectUpstream(profile, "ip-api.com", 80, timeoutMs)
                upstream.soTimeout = timeoutMs
                val req = buildString {
                    append("GET /json/?fields=status,country,countryCode,isp,query HTTP/1.1\r\n")
                    append("Host: ip-api.com\r\n")
                    append("User-Agent: curl/8.0\r\n")
                    append("Accept: application/json\r\n")
                    append("Connection: close\r\n\r\n")
                }
                val out = upstream.getOutputStream()
                out.write(req.toByteArray(StandardCharsets.US_ASCII))
                out.flush()
            }

            val raw = upstream.getInputStream().readBytes().toString(StandardCharsets.UTF_8)
            val latency = (System.currentTimeMillis() - startedMs).coerceAtLeast(1L)
            val jsonPart = raw.substringAfter("\r\n\r\n", "").trim()
            val bodyStart = jsonPart.indexOf('{')
            if (bodyStart >= 0) {
                val obj = JSONObject(jsonPart.substring(bodyStart))
                val ip = obj.optString("query", "").trim()
                val cc = obj.optString("countryCode", "").trim().uppercase(Locale.US)
                val countryFull = obj.optString("country", "").trim()
                val isp = obj.optString("isp", "").trim()
                if (ip.isNotEmpty()) {
                    return ProxyTestResult(
                        success = true,
                        exitIp = ip,
                        country = cc.ifBlank { countryFull },
                        countryName = countryFull.ifBlank { CountryDialCodeHelper.countryNameForIso(cc) },
                        isp = isp,
                        latencyMs = latency
                    )
                }
            }
        } catch (e: Exception) {
            lastErr = e.message?.ifBlank { e.javaClass.simpleName } ?: lastErr
        } finally {
            try { upstream?.close() } catch (_: Exception) {}
        }

        // Lookup 2: ipwho.is over HTTPS CONNECT tunnel (port 443 — works even if port 80 is filtered)
        var sslWho: SSLSocket? = null
        var tunnelWho: Socket? = null
        try {
            tunnelWho = connectUpstreamForConnect(profile, "ipwho.is", 443, timeoutMs)
            sslWho = (SSLSocketFactory.getDefault() as SSLSocketFactory)
                .createSocket(tunnelWho, "ipwho.is", 443, true) as SSLSocket
            sslWho.soTimeout = timeoutMs
            sslWho.startHandshake()
            sslWho.getOutputStream().apply {
                write("GET / HTTP/1.1\r\nHost: ipwho.is\r\nUser-Agent: curl/8.0\r\nAccept: application/json\r\nConnection: close\r\n\r\n".toByteArray(StandardCharsets.US_ASCII))
                flush()
            }
            val rawWho = sslWho.getInputStream().readBytes().toString(StandardCharsets.UTF_8)
            val latencyWho = (System.currentTimeMillis() - startedMs).coerceAtLeast(1L)
            val bodyStart = rawWho.indexOf('{')
            if (bodyStart >= 0) {
                val obj = JSONObject(rawWho.substring(bodyStart))
                val ip = obj.optString("ip", "").trim()
                val cc = obj.optString("country_code", "").trim().uppercase(Locale.US)
                val countryFull = obj.optString("country", "").trim()
                val connObj = obj.optJSONObject("connection")
                val isp = connObj?.optString("isp", "").orEmpty().trim()
                if (ip.isNotEmpty()) {
                    return ProxyTestResult(
                        success = true,
                        exitIp = ip,
                        country = cc,
                        countryName = countryFull.ifBlank { CountryDialCodeHelper.countryNameForIso(cc) },
                        isp = isp,
                        latencyMs = latencyWho
                    )
                }
            }
        } catch (e: Exception) {
            lastErr = e.message?.ifBlank { e.javaClass.simpleName } ?: lastErr
        } finally {
            try { sslWho?.close() } catch (_: Exception) {}
            try { tunnelWho?.close() } catch (_: Exception) {}
        }

        // Lookup 3: api.ipify.org IP fallback over HTTPS
        var sslIpify: SSLSocket? = null
        var tunnelIpify: Socket? = null
        return try {
            tunnelIpify = connectUpstreamForConnect(profile, "api.ipify.org", 443, timeoutMs)
            sslIpify = (SSLSocketFactory.getDefault() as SSLSocketFactory)
                .createSocket(tunnelIpify, "api.ipify.org", 443, true) as SSLSocket
            sslIpify.soTimeout = timeoutMs
            sslIpify.startHandshake()
            sslIpify.getOutputStream().apply {
                write("GET /?format=text HTTP/1.1\r\nHost: api.ipify.org\r\nConnection: close\r\n\r\n".toByteArray(StandardCharsets.US_ASCII))
                flush()
            }
            val ipifyRaw = sslIpify.getInputStream().readBytes().toString(StandardCharsets.UTF_8)
            val ipOnly = ipifyRaw.substringAfter("\r\n\r\n", "").trim().lineSequence().lastOrNull()?.trim().orEmpty()
            val latency2 = (System.currentTimeMillis() - startedMs).coerceAtLeast(1L)
            if (ipOnly.isNotEmpty() && ipOnly.length <= 45) {
                ProxyTestResult(
                    success = true,
                    exitIp = ipOnly,
                    country = profile.countryCode.uppercase(Locale.US),
                    countryName = CountryDialCodeHelper.countryNameForIso(profile.countryCode),
                    latencyMs = latency2
                )
            } else {
                ProxyTestResult(success = false, error = lastErr)
            }
        } catch (e: Exception) {
            val err = e.message?.ifBlank { e.javaClass.simpleName } ?: lastErr
            ProxyTestResult(success = false, error = err)
        } finally {
            try { sslIpify?.close() } catch (_: Exception) {}
            try { tunnelIpify?.close() } catch (_: Exception) {}
        }
    }

    private fun handleClientSocket(client: Socket, profile: ProxyProfile) {
        activeSockets.add(client)
        val count = activeConnCounter.incrementAndGet()
        publishStats(count)

        var upstream: Socket? = null
        try {
            configureFastSocket(client, HANDSHAKE_TIMEOUT_MS)

            val clientIn = client.getInputStream()
            val clientOut = client.getOutputStream()
            val headData = readHttpHead(clientIn) ?: return

            val headerStr = headData.headerText
            val lines = headerStr.split(Regex("\r?\n")).filter { it.isNotEmpty() }
            if (lines.isEmpty()) return

            val requestLineParts = lines[0].split(" ")
            if (requestLineParts.size < 2) return
            val method = requestLineParts[0].uppercase(Locale.US)
            val target = requestLineParts[1]

            if (method == "CONNECT") {
                val (targetHost, targetPort) = parseHostPort(target, 443)
                if (targetHost.isEmpty()) {
                    writeSimpleError(clientOut, "400 Bad Request")
                    return
                }

                upstream = connectUpstreamForConnect(profile, targetHost, targetPort)
                upstream.tcpNoDelay = true
                activeSockets.add(upstream)

                clientOut.write("HTTP/1.1 200 Connection Established\r\nProxy-Agent: ${K.proxyAgentHeader}\r\n\r\n".toByteArray(StandardCharsets.US_ASCII))
                clientOut.flush()

                if (headData.leftover.isNotEmpty()) {
                    upstream.getOutputStream().write(headData.leftover)
                    upstream.getOutputStream().flush()
                    totalSentCounter.addAndGet(headData.leftover.size.toLong())
                }

                client.soTimeout = RELAY_IDLE_TIMEOUT_MS
                upstream.soTimeout = RELAY_IDLE_TIMEOUT_MS
                relayBidirectional(client, upstream, clientIn, clientOut)
            } else {
                // Plain HTTP request (GET, POST, HEAD, etc.)
                val hostHeader = lines.firstOrNull {
                    it.startsWith("Host:", ignoreCase = true)
                }?.substringAfter(":")?.trim().orEmpty()

                val parsedUri = try { URI(target) } catch (_: Exception) { null }
                val rawHostPort = when {
                    parsedUri?.host != null -> {
                        val p = if (parsedUri.port > 0) parsedUri.port else if (parsedUri.scheme == "https") 443 else 80
                        parsedUri.host to p
                    }
                    hostHeader.isNotEmpty() -> parseHostPort(hostHeader, 80)
                    else -> "" to 80
                }
                val targetHost = rawHostPort.first
                val targetPort = rawHostPort.second
                if (targetHost.isEmpty()) {
                    writeSimpleError(clientOut, "400 Bad Request")
                    return
                }

                if (profile.protocol == ProxyProtocol.HTTP || profile.protocol == ProxyProtocol.HTTPS) {
                    upstream = openBaseProxySocket(profile)
                    upstream.tcpNoDelay = true
                    activeSockets.add(upstream)

                    val rebuilt = rebuildPlainHttpForUpstreamProxy(lines, profile)
                    val upOut = upstream.getOutputStream()
                    upOut.write(rebuilt.toByteArray(StandardCharsets.ISO_8859_1))
                    if (headData.leftover.isNotEmpty()) {
                        upOut.write(headData.leftover)
                        totalSentCounter.addAndGet(headData.leftover.size.toLong())
                    }
                    upOut.flush()
                } else {
                    upstream = connectUpstream(profile, targetHost, targetPort)
                    upstream.tcpNoDelay = true
                    activeSockets.add(upstream)

                    val rebuilt = rebuildOriginFormHttp(lines, parsedUri)
                    val upOut = upstream.getOutputStream()
                    upOut.write(rebuilt.toByteArray(StandardCharsets.ISO_8859_1))
                    if (headData.leftover.isNotEmpty()) {
                        upOut.write(headData.leftover)
                        totalSentCounter.addAndGet(headData.leftover.size.toLong())
                    }
                    upOut.flush()
                }

                client.soTimeout = RELAY_IDLE_TIMEOUT_MS
                upstream.soTimeout = RELAY_IDLE_TIMEOUT_MS
                relayBidirectional(client, upstream, clientIn, clientOut)
            }
        } catch (e: Exception) {
            try {
                if (!client.isClosed && !client.isOutputShutdown) {
                    writeSimpleError(client.getOutputStream(), "502 Bad Gateway")
                }
            } catch (_: Exception) {}
            _runtimeState.update {
                if (it.isConnected) it.copy(lastError = e.message.orEmpty()) else it
            }
        } finally {
            activeSockets.remove(client)
            upstream?.let { activeSockets.remove(it) }
            try { client.close() } catch (_: Exception) {}
            try { upstream?.close() } catch (_: Exception) {}
            val remaining = activeConnCounter.decrementAndGet().coerceAtLeast(0)
            publishStats(remaining)
        }
    }

    private fun configureFastSocket(sock: Socket, timeoutMs: Int = HANDSHAKE_TIMEOUT_MS) {
        try {
            sock.tcpNoDelay = true
            sock.keepAlive = true
            sock.sendBufferSize = SOCKET_BUFFER_BYTES
            sock.receiveBufferSize = SOCKET_BUFFER_BYTES
            sock.soTimeout = timeoutMs
        } catch (_: Exception) {}
    }

    private fun resolvedSocketAddresses(host: String): List<InetAddress> {
        val now = System.currentTimeMillis()
        val cached = resolvedAddressesCache[host]
        if (cached != null && now - cached.second < DNS_CACHE_TTL_MS) {
            return cached.first
        }
        val all = InetAddress.getAllByName(host).toList()
        // Prioritize IPv4 addresses first so broken carrier IPv6 routes never stall handshakes
        val ordered = all.sortedBy { if (it is Inet4Address) 0 else 1 }
        resolvedAddressesCache[host] = ordered to now
        return ordered
    }

    private fun connectSocketWithFallback(
        host: String,
        port: Int,
        timeoutMs: Int,
        socketProtector: ((Socket) -> Unit)? = null
    ): Socket {
        val addresses = resolvedSocketAddresses(host)
        var lastError: Exception? = null
        val perTryTimeout = if (addresses.size > 1) (timeoutMs / 2).coerceAtLeast(2500) else timeoutMs
        for (addr in addresses) {
            val sock = Socket()
            configureFastSocket(sock, timeoutMs)
            try {
                socketProtector?.invoke(sock) ?: com.example.service.FbLiteVpnService.protectSocketIfRunning(sock)
                sock.connect(InetSocketAddress(addr, port), perTryTimeout)
                return sock
            } catch (e: Exception) {
                lastError = e
                try { sock.close() } catch (_: Exception) {}
            }
        }
        throw (lastError ?: IllegalStateException("Unable to connect to $host:$port"))
    }

    private fun connectUpstreamForConnect(
        profile: ProxyProfile,
        targetHost: String,
        targetPort: Int,
        timeoutMs: Int = HANDSHAKE_TIMEOUT_MS,
        socketProtector: ((Socket) -> Unit)? = null
    ): Socket {
        return when (profile.protocol) {
            ProxyProtocol.SOCKS5 -> connectSocks5(profile, targetHost, targetPort, timeoutMs, socketProtector)
            ProxyProtocol.SOCKS4 -> connectSocks4(profile, targetHost, targetPort, timeoutMs, socketProtector)
            ProxyProtocol.HTTP, ProxyProtocol.HTTPS -> {
                val sock = openBaseProxySocket(profile, timeoutMs, socketProtector)
                try {
                    val out = sock.getOutputStream()
                    val inp = sock.getInputStream()
                    val req = buildString {
                        append("CONNECT ").append(targetHost).append(':').append(targetPort).append(" HTTP/1.1\r\n")
                        append("Host: ").append(targetHost).append(':').append(targetPort).append("\r\n")
                        append("Proxy-Connection: Keep-Alive\r\n")
                        basicAuthHeader(profile)?.let { auth ->
                            append("Proxy-Authorization: ").append(auth).append("\r\n")
                        }
                        append("\r\n")
                    }
                    out.write(req.toByteArray(StandardCharsets.US_ASCII))
                    out.flush()

                    val head = readHttpHead(inp)
                        ?: throw IllegalStateException("Upstream proxy closed connection")
                    val statusLine = head.headerText.lineSequence().firstOrNull().orEmpty().trim()
                    if (!HTTP_200_REGEX.containsMatchIn(statusLine)) {
                        if (statusLine.contains("407")) {
                            throw IllegalStateException("407 Proxy Auth Failed (User/Pass ভুল)")
                        }
                        throw IllegalStateException("Proxy rejected CONNECT: $statusLine")
                    }
                    sock
                } catch (e: Exception) {
                    try { sock.close() } catch (_: Exception) {}
                    throw e
                }
            }
        }
    }

    private fun connectUpstream(
        profile: ProxyProfile,
        targetHost: String,
        targetPort: Int,
        timeoutMs: Int = HANDSHAKE_TIMEOUT_MS
    ): Socket {
        return when (profile.protocol) {
            ProxyProtocol.SOCKS5 -> connectSocks5(profile, targetHost, targetPort, timeoutMs)
            ProxyProtocol.SOCKS4 -> connectSocks4(profile, targetHost, targetPort, timeoutMs)
            ProxyProtocol.HTTP, ProxyProtocol.HTTPS -> connectUpstreamForConnect(profile, targetHost, targetPort, timeoutMs)
        }
    }

    private fun openBaseProxySocket(
        profile: ProxyProfile,
        timeoutMs: Int = HANDSHAKE_TIMEOUT_MS,
        socketProtector: ((Socket) -> Unit)? = null
    ): Socket {
        val raw = connectSocketWithFallback(profile.host, profile.port, timeoutMs, socketProtector)
        if (profile.protocol == ProxyProtocol.HTTPS) {
            val sslFactory = SSLSocketFactory.getDefault() as SSLSocketFactory
            val sslSock = sslFactory.createSocket(raw, profile.host, profile.port, true) as SSLSocket
            sslSock.soTimeout = timeoutMs
            sslSock.startHandshake()
            return sslSock
        }
        return raw
    }

    private fun connectSocks5(
        profile: ProxyProfile,
        targetHost: String,
        targetPort: Int,
        timeoutMs: Int = HANDSHAKE_TIMEOUT_MS,
        socketProtector: ((Socket) -> Unit)? = null
    ): Socket {
        val sock = connectSocketWithFallback(profile.host, profile.port, timeoutMs, socketProtector)
        try {
            val inp = sock.getInputStream()
            val out = sock.getOutputStream()

            val hasAuth = profile.username.isNotEmpty() || profile.password.isNotEmpty()
            if (hasAuth) {
                out.write(byteArrayOf(0x05, 0x02, 0x00, 0x02))
            } else {
                out.write(byteArrayOf(0x05, 0x01, 0x00))
            }
            out.flush()

            val greetingReply = readExactly(inp, 2)
            if (greetingReply[0] != 0x05.toByte()) {
                throw IllegalStateException("Invalid SOCKS5 version response")
            }
            val method = greetingReply[1].toInt() and 0xFF
            when (method) {
                0x00 -> Unit // No auth needed
                0x02 -> {
                    val userBytes = profile.username.toByteArray(StandardCharsets.UTF_8)
                    val passBytes = profile.password.toByteArray(StandardCharsets.UTF_8)
                    val authPacket = ByteArrayOutputStream().apply {
                        write(0x01)
                        write(userBytes.size.coerceAtMost(255))
                        write(userBytes, 0, userBytes.size.coerceAtMost(255))
                        write(passBytes.size.coerceAtMost(255))
                        write(passBytes, 0, passBytes.size.coerceAtMost(255))
                    }.toByteArray()
                    out.write(authPacket)
                    out.flush()
                    val authReply = readExactly(inp, 2)
                    if (authReply[1] != 0x00.toByte()) {
                        throw IllegalStateException("SOCKS5 authentication failed")
                    }
                }
                else -> throw IllegalStateException("SOCKS5 unsupported auth method ($method)")
            }

            val connectReq = ByteArrayOutputStream().apply {
                write(0x05)
                write(0x01) // CONNECT
                write(0x00) // RSV
                if (IPV4_REGEX.matches(targetHost)) {
                    write(0x01)
                    targetHost.split(".").forEach { part ->
                        write((part.toIntOrNull() ?: 0) and 0xFF)
                    }
                } else {
                    val hostBytes = targetHost.toByteArray(StandardCharsets.UTF_8)
                    write(0x03)
                    write(hostBytes.size.coerceAtMost(255))
                    write(hostBytes, 0, hostBytes.size.coerceAtMost(255))
                }
                write((targetPort ushr 8) and 0xFF)
                write(targetPort and 0xFF)
            }.toByteArray()
            out.write(connectReq)
            out.flush()

            val hdr = readExactly(inp, 4)
            if (hdr[0] != 0x05.toByte()) {
                throw IllegalStateException("Invalid SOCKS5 reply")
            }
            val rep = hdr[1].toInt() and 0xFF
            if (rep != 0x00) {
                throw IllegalStateException("SOCKS5 connect error ($rep)")
            }
            when (hdr[3].toInt() and 0xFF) {
                0x01 -> readExactly(inp, 4 + 2)
                0x04 -> readExactly(inp, 16 + 2)
                0x03 -> {
                    val len = inp.read()
                    if (len < 0) throw EOFException("Unexpected EOF")
                    readExactly(inp, len + 2)
                }
                else -> throw IllegalStateException("Unknown SOCKS5 address type")
            }
            return sock
        } catch (e: Exception) {
            try { sock.close() } catch (_: Exception) {}
            throw e
        }
    }

    private fun connectSocks4(
        profile: ProxyProfile,
        targetHost: String,
        targetPort: Int,
        timeoutMs: Int = HANDSHAKE_TIMEOUT_MS,
        socketProtector: ((Socket) -> Unit)? = null
    ): Socket {
        val sock = connectSocketWithFallback(profile.host, profile.port, timeoutMs, socketProtector)
        try {
            val inp = sock.getInputStream()
            val out = sock.getOutputStream()

            val userBytes = profile.username.toByteArray(StandardCharsets.UTF_8)
            val packet = ByteArrayOutputStream().apply {
                write(0x04)
                write(0x01)
                write((targetPort ushr 8) and 0xFF)
                write(targetPort and 0xFF)
                if (IPV4_REGEX.matches(targetHost)) {
                    targetHost.split(".").forEach { write((it.toIntOrNull() ?: 0) and 0xFF) }
                    write(userBytes)
                    write(0x00)
                } else {
                    // SOCKS4a domain tunnel
                    write(byteArrayOf(0x00, 0x00, 0x00, 0x01))
                    write(userBytes)
                    write(0x00)
                    write(targetHost.toByteArray(StandardCharsets.UTF_8))
                    write(0x00)
                }
            }.toByteArray()
            out.write(packet)
            out.flush()

            val reply = readExactly(inp, 8)
            if ((reply[1].toInt() and 0xFF) != 0x5A) {
                throw IllegalStateException("SOCKS4 connect rejected (${reply[1].toInt() and 0xFF})")
            }
            return sock
        } catch (e: Exception) {
            try { sock.close() } catch (_: Exception) {}
            throw e
        }
    }

    private fun relayBidirectional(
        client: Socket,
        upstream: Socket,
        clientIn: InputStream,
        clientOut: OutputStream
    ) {
        val upIn = upstream.getInputStream()
        val upOut = upstream.getOutputStream()

        val downstreamFuture = relayExecutor.submit {
            pumpBytes(upIn, clientOut, isUpload = false)
            try { client.shutdownOutput() } catch (_: Exception) {}
        }

        pumpBytes(clientIn, upOut, isUpload = true)
        try { upstream.shutdownOutput() } catch (_: Exception) {}

        try {
            downstreamFuture.get()
        } catch (_: Exception) {}
    }

    private fun pumpBytes(
        inp: InputStream,
        out: OutputStream,
        isUpload: Boolean
    ) {
        val buffer = ByteArray(RELAY_BUFFER_BYTES)
        var lastStatUpdateMs = System.currentTimeMillis()
        try {
            while (true) {
                val read = inp.read(buffer)
                if (read <= 0) break
                out.write(buffer, 0, read)
                out.flush()
                if (isUpload) {
                    totalSentCounter.addAndGet(read.toLong())
                } else {
                    totalRecvCounter.addAndGet(read.toLong())
                }
                val now = System.currentTimeMillis()
                if (now - lastStatUpdateMs >= 1000L) {
                    lastStatUpdateMs = now
                    publishStats(activeConnCounter.get().coerceAtLeast(0))
                }
            }
        } catch (_: Exception) {
        } finally {
            publishStats(activeConnCounter.get().coerceAtLeast(0))
        }
    }

    private fun publishStats(activeConn: Int) {
        _runtimeState.update {
            it.copy(
                activeConnections = activeConn,
                bytesSent = totalSentCounter.get(),
                bytesReceived = totalRecvCounter.get()
            )
        }
    }

    private data class HttpHeadData(
        val headerText: String,
        val leftover: ByteArray
    )

    private fun readHttpHead(inp: InputStream): HttpHeadData? {
        val buffer = ByteArrayOutputStream(1024)
        val chunk = ByteArray(1024)
        while (buffer.size() < 32768) {
            val read = inp.read(chunk)
            if (read <= 0) break
            buffer.write(chunk, 0, read)
            val arr = buffer.toByteArray()
            val crlfIdx = indexOfSequence(arr, byteArrayOf(13, 10, 13, 10))
            if (crlfIdx >= 0) {
                val headBytes = arr.copyOfRange(0, crlfIdx)
                val leftover = arr.copyOfRange(crlfIdx + 4, arr.size)
                return HttpHeadData(String(headBytes, StandardCharsets.ISO_8859_1), leftover)
            }
            val lfIdx = indexOfSequence(arr, byteArrayOf(10, 10))
            if (lfIdx >= 0) {
                val headBytes = arr.copyOfRange(0, lfIdx)
                val leftover = arr.copyOfRange(lfIdx + 2, arr.size)
                return HttpHeadData(String(headBytes, StandardCharsets.ISO_8859_1), leftover)
            }
        }
        return null
    }

    private fun indexOfSequence(haystack: ByteArray, needle: ByteArray): Int {
        outer@ for (i in 0..haystack.size - needle.size) {
            for (j in needle.indices) {
                if (haystack[i + j] != needle[j]) continue@outer
            }
            return i
        }
        return -1
    }

    private fun readExactly(inp: InputStream, count: Int): ByteArray {
        val out = ByteArray(count)
        var offset = 0
        while (offset < count) {
            val r = inp.read(out, offset, count - offset)
            if (r < 0) throw EOFException("Unexpected EOF reading $count bytes")
            offset += r
        }
        return out
    }

    private fun rebuildPlainHttpForUpstreamProxy(
        lines: List<String>,
        profile: ProxyProfile
    ): String {
        val sb = StringBuilder()
        sb.append(lines[0]).append("\r\n")
        for (i in 1 until lines.size) {
            val line = lines[i]
            if (line.startsWith("Proxy-Connection:", ignoreCase = true) ||
                line.startsWith("Proxy-Authorization:", ignoreCase = true)
            ) {
                continue
            }
            sb.append(line).append("\r\n")
        }
        basicAuthHeader(profile)?.let { auth ->
            sb.append("Proxy-Authorization: ").append(auth).append("\r\n")
        }
        sb.append("\r\n")
        return sb.toString()
    }

    private fun rebuildOriginFormHttp(lines: List<String>, parsedUri: URI?): String {
        val parts = lines[0].split(" ")
        val firstLine = if (parts.size >= 3 && parsedUri != null && parsedUri.scheme != null) {
            val path = parsedUri.rawPath.orEmpty().ifEmpty { "/" }
            val query = parsedUri.rawQuery?.let { "?$it" }.orEmpty()
            "${parts[0]} $path$query ${parts[2]}"
        } else {
            lines[0]
        }
        val sb = StringBuilder()
        sb.append(firstLine).append("\r\n")
        for (i in 1 until lines.size) {
            val line = lines[i]
            if (line.startsWith("Proxy-Connection:", ignoreCase = true) ||
                line.startsWith("Proxy-Authorization:", ignoreCase = true)
            ) {
                continue
            }
            sb.append(line).append("\r\n")
        }
        sb.append("\r\n")
        return sb.toString()
    }

    private fun basicAuthHeader(profile: ProxyProfile): String? {
        if (profile.username.isEmpty() && profile.password.isEmpty()) return null
        val creds = "${profile.username}:${profile.password}"
        val encoded = Base64.encodeToString(creds.toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP)
        return "Basic $encoded"
    }

    private fun parseHostPort(raw: String, defaultPort: Int): Pair<String, Int> {
        val clean = raw.trim()
        if (clean.startsWith("[")) {
            val closeIdx = clean.indexOf(']')
            if (closeIdx > 0) {
                val host = clean.substring(1, closeIdx)
                val port = clean.substring(closeIdx + 1)
                    .removePrefix(":")
                    .toIntOrNull()
                    ?.takeIf { it in 1..65535 } ?: defaultPort
                return host to port
            }
        }
        val lastColon = clean.lastIndexOf(':')
        return if (lastColon > 0) {
            val host = clean.substring(0, lastColon).trim()
            val port = clean.substring(lastColon + 1).trim().toIntOrNull()
                ?.takeIf { it in 1..65535 } ?: defaultPort
            host to port
        } else {
            clean to defaultPort
        }
    }

    private fun writeSimpleError(out: OutputStream, status: String) {
        try {
            out.write("HTTP/1.1 $status\r\nConnection: close\r\n\r\n".toByteArray(StandardCharsets.US_ASCII))
            out.flush()
        } catch (_: Exception) {}
    }

    fun parseProxyBatch(
        rawInput: String,
        fallbackProtocol: ProxyProtocol = ProxyProtocol.SOCKS5,
        defaultCountryCode: String = ""
    ): List<ProxyProfile> {
        val normDefaultCc = normalizeCountryIso(defaultCountryCode)
        return rawInput.lineSequence()
            .mapNotNull { line ->
                val parsed = parseProxyString(line, fallbackProtocol) ?: return@mapNotNull null
                if (parsed.countryCode.isBlank() && normDefaultCc.length == 2 && !parsed.supportsDynamicCountry) {
                    parsed.copy(countryCode = normDefaultCc)
                } else {
                    parsed
                }
            }
            .toList()
    }

    fun parseProxyString(rawInput: String, fallbackProtocol: ProxyProtocol = ProxyProtocol.SOCKS5): ProxyProfile? {
        val firstLine = rawInput.trim().lineSequence().firstOrNull { it.isNotBlank() }?.trim() ?: return null
        var rest = firstLine.substringBefore(" #").trim()
        var protocol = fallbackProtocol
        var detectedCountry = ""

        // Extract optional leading country tag like "US|..." or "[US] ..." or "US: ..." or "US ..."
        val bracketPrefix = Regex("^\\[([A-Za-z]{2})]\\s*[,;|:\\-\\s]*(.+)$").find(rest)
        if (bracketPrefix != null) {
            val code = normalizeCountryIso(bracketPrefix.groupValues[1])
            if (CountryDialCodeHelper.isKnownIsoCode(code)) {
                detectedCountry = code
                rest = bracketPrefix.groupValues[2].trim()
            }
        } else {
            val leadingCc = Regex("^([A-Za-z]{2})[|,;\\s]+(.+)$").find(rest)
            if (leadingCc != null) {
                val code = normalizeCountryIso(leadingCc.groupValues[1])
                if (CountryDialCodeHelper.isKnownIsoCode(code)) {
                    detectedCountry = code
                    rest = leadingCc.groupValues[2].trim()
                }
            } else {
                val trailingCc = Regex("^(.+?)[|,;\\s]+([A-Za-z]{2})$").find(rest)
                if (trailingCc != null) {
                    val code = normalizeCountryIso(trailingCc.groupValues[2])
                    if (CountryDialCodeHelper.isKnownIsoCode(code)) {
                        detectedCountry = code
                        rest = trailingCc.groupValues[1].trim()
                    }
                }
            }
        }

        val schemeIdx = rest.indexOf("://")
        if (schemeIdx > 0) {
            val scheme = rest.substring(0, schemeIdx).trim().lowercase(Locale.US)
            protocol = when {
                scheme.startsWith("socks5") -> ProxyProtocol.SOCKS5
                scheme.startsWith("socks4") -> ProxyProtocol.SOCKS4
                scheme == "https" -> ProxyProtocol.HTTPS
                scheme == "http" -> ProxyProtocol.HTTP
                else -> fallbackProtocol
            }
            rest = rest.substring(schemeIdx + 3).substringBefore('/').trim()
        }

        // Normalize space/pipe/comma/semicolon delimited fields into colon-friendly form if there's no '@'
        if (!rest.contains("@") && !rest.contains(":") && rest.contains(Regex("[\\s|;,]+"))) {
            rest = rest.trim().split(Regex("[\\s|;,]+")).joinToString(":")
        } else if (!rest.contains("@") && rest.contains(Regex("[\\s|;,]+"))) {
            // e.g. "1.2.3.4:8080 user pass" -> "1.2.3.4:8080:user:pass"
            val chunks = rest.trim().split(Regex("[\\s|;,]+")).filter { it.isNotEmpty() }
            if (chunks.size >= 2) {
                rest = chunks.joinToString(":")
            }
        }

        // Format: user:pass@host:port OR host:port@user:pass
        if (rest.contains("@")) {
            val left = rest.substringBeforeLast("@").trim()
            val right = rest.substringAfterLast("@").trim()

            fun isHostPortSide(s: String): Boolean {
                val p = s.substringAfterLast(':', "").toIntOrNull()
                return p != null && p in 1..65535 && !s.substringBeforeLast(':').contains(':')
            }

            val (authPart, hostPart) = if (!isHostPortSide(right) && isHostPortSide(left)) {
                right to left
            } else {
                left to right
            }

            val user = authPart.substringBefore(":").trim()
            val pass = if (authPart.contains(":")) authPart.substringAfter(":").trim() else ""
            val (host, port) = parseHostPort(hostPart, protocol.defaultPort)
            if (host.isNotBlank() && port in 1..65535) {
                return ProxyProfile(
                    protocol = protocol,
                    host = host,
                    port = port,
                    username = user,
                    password = pass,
                    countryCode = detectedCountry
                )
            }
        }

        // Colon-separated formats:
        // host:port | host:port:user:pass (even if pass has ':') | user:pass:host:port
        val colonParts = rest.split(":")
        return when {
            colonParts.size >= 4 -> {
                val p1 = colonParts[1].trim().toIntOrNull()
                val lastPort = colonParts.last().trim().toIntOrNull()
                when {
                    p1 != null && p1 in 1..65535 -> {
                        val host = colonParts[0].trim()
                        val user = colonParts[2].trim()
                        val pass = colonParts.drop(3).joinToString(":").trim()
                        if (host.isEmpty()) null
                        else ProxyProfile(
                            protocol = protocol,
                            host = host,
                            port = p1,
                            username = user,
                            password = pass,
                            countryCode = detectedCountry
                        )
                    }
                    colonParts.size == 4 && lastPort != null && lastPort in 1..65535 -> {
                        val user = colonParts[0].trim()
                        val pass = colonParts[1].trim()
                        val host = colonParts[2].trim()
                        if (host.isEmpty()) null
                        else ProxyProfile(
                            protocol = protocol,
                            host = host,
                            port = lastPort,
                            username = user,
                            password = pass,
                            countryCode = detectedCountry
                        )
                    }
                    else -> null
                }
            }
            colonParts.size == 2 -> {
                val host = colonParts[0].trim()
                val port = colonParts[1].trim().toIntOrNull() ?: return null
                if (host.isEmpty() || port !in 1..65535) null
                else ProxyProfile(
                    protocol = protocol,
                    host = host,
                    port = port,
                    countryCode = detectedCountry
                )
            }
            else -> null
        }
    }

    private fun encodeProfile(p: ProxyProfile): JSONObject {
        return JSONObject()
            .put("id", p.id)
            .put("name", p.name)
            .put("protocol", p.protocol.name)
            .put("host", p.host)
            .put("port", p.port)
            .put("username", p.username)
            .put("password", p.password)
            .put("bypassRcApi", p.bypassRcApi)
            .put("countryCode", p.countryCode)
    }

    private fun decodeProfile(raw: String): ProxyProfile? {
        if (raw.isBlank()) return null
        return try {
            val obj = JSONObject(raw)
            ProxyProfile(
                id = obj.optString("id", UUID.randomUUID().toString()),
                name = obj.optString("name", ""),
                protocol = ProxyProtocol.fromString(obj.optString("protocol", "SOCKS5")),
                host = obj.optString("host", "").trim(),
                port = obj.optInt("port", 1080),
                username = obj.optString("username", ""),
                password = obj.optString("password", ""),
                bypassRcApi = obj.optBoolean("bypassRcApi", true),
                countryCode = obj.optString("countryCode", "").trim().uppercase(Locale.US)
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun encodeProfileList(list: List<ProxyProfile>): String {
        val arr = JSONArray()
        list.forEach { arr.put(encodeProfile(it)) }
        return arr.toString()
    }

    private fun decodeProfileList(raw: String): List<ProxyProfile> {
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            val out = mutableListOf<ProxyProfile>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                decodeProfile(obj.toString())?.let { if (it.isValid) out.add(it) }
            }
            out
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun formatBytes(bytes: Long): String {
        return when {
            bytes < 1024L -> "${bytes} B"
            bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
            else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
        }
    }
}
