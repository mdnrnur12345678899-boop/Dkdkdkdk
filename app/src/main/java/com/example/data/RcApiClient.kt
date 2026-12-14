package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

enum class NumberApiProvider(
    val id: String,
    val displayName: String,
    val shortLabel: String
) {
    STEX("stex", "Stex API", "Stex"),
    MK_NETWORK("mk_network", "MK Network", "MK"),
    SL_VIRTUAL("sl_virtual", "SL Virtual", "SL"),
    ARZEN_SMS("arzen_sms", "ArzenSms", "AZ");

    companion object {
        fun fromId(raw: String?): NumberApiProvider {
            val clean = raw?.trim().orEmpty()
            if (clean.equals("rc_hub", ignoreCase = true)) return STEX
            return entries.firstOrNull { it.id.equals(clean, ignoreCase = true) } ?: STEX
        }
    }
}

data class TerminalRangeItem(
    val rangeRaw: String,
    val rid: String,
    val rate: Double = 0.0,
    val hits: Int = 0,
    val highTraffic: Boolean = false,
    val lastAt: Long = 0L,
    val tag: String = "",
    val countryCode: String = "",
    val batchTag: String = "",
    val serviceName: String = "",
    val currencyLabel: String = "",
    val provider: NumberApiProvider? = null,
    val messagePreview: String = "",
    val appName: String = "",
    val otpType: String = "",
    val language: String = ""
)

data class ResolvedRangeRoute(
    val provider: NumberApiProvider,
    val targetRid: String,
    val displayRange: String,
    val wasPrefixed: Boolean
)

data class ProviderApiConfig(
    val provider: NumberApiProvider,
    val baseUrl: String,
    val apiKey: String
)

data class RangeFetchResult(
    val items: List<TerminalRangeItem> = emptyList(),
    val error: String = "",
    val summaryText: String = ""
)

data class BalanceResult(
    val balance: Double = 0.0,
    val currency: String = "TK",
    val totalOtps: Int = 0,
    val success: Boolean = false,
    val infoText: String = ""
)

sealed class NumberAllocResult {
    data class Success(
        val number: String,
        val requestId: Long = 0L,
        val rentalId: String = ""
    ) : NumberAllocResult()
    data class OutOfStock(val message: String) : NumberAllocResult()
    data class Error(val message: String) : NumberAllocResult()
}

sealed class OtpPollStep {
    data class Received(
        val otp: String,
        val message: String,
        val timeMs: Long,
        val otpId: String = ""
    ) : OtpPollStep()
    data object Waiting : OtpPollStep()
    data class Expired(val message: String) : OtpPollStep()
    data class FatalError(val message: String) : OtpPollStep()
    data object RetryDelay : OtpPollStep()
}

data class NoticeItem(
    val id: Long,
    val timeSec: Long,
    val type: String,
    val text: String
)

data class NoticesFetchResult(
    val notices: List<NoticeItem> = emptyList(),
    val latestId: Long = 0L,
    val httpCode: Int = 0,
    val error: String = ""
)

object SmsClassificationHelper {
    fun detectFbApp(message: String): String {
        val trimmed = message.trim()
        if (trimmed.isEmpty()) return "Lite"

        // 1. Signature APK hashes (SMS Retriever / User Consent)
        if (trimmed.contains("H29Q+Fsn4Sr")) return "Lite"
        if (trimmed.contains("Laz+nxCarLW")) return "FB Official"
        if (trimmed.contains("jMNXnpjFPrL")) return "Messenger"

        // 2. URL signature
        if (trimmed.contains("m.facebook.com", ignoreCase = true)) return "Via Browser"

        // 3. Password reset phrasing -> Browser
        if (trimmed.contains("password reset code", ignoreCase = true) ||
            trimmed.contains("reset code", ignoreCase = true)) {
            return "Browser"
        }

        // 4. "Your code is" phrasing -> Chrome
        if (trimmed.contains("Your code is", ignoreCase = true)) {
            return "Chrome"
        }

        return "Facebook"
    }

    fun detectOtpType(message: String, explicitOtp: String = ""): String {
        val otpCode = explicitOtp.ifEmpty {
            val match = Regex("""\b(\d{5,8})\b""").find(message)
                ?: Regex("""\b(\d{4,8})\b""").find(message)
            match?.value.orEmpty()
        }
        val len = otpCode.length
        return when {
            len == 6 || len == 8 -> "Forget"
            len == 5 -> "5 Digit"
            message.contains("password reset", ignoreCase = true) ||
            message.contains("reset code", ignoreCase = true) -> "Forget"
            len in 1..4 -> "$len Digit"
            len == 7 -> "7 Digit"
            else -> "Forget"
        }
    }

    fun detectSmsLanguage(message: String): String {
        val lower = message.lowercase()
        return when {
            Regex("""[\u0600-\u06FF]""").containsMatchIn(message) -> "Arabic"
            Regex("""[\u0980-\u09FF]""").containsMatchIn(message) -> "Bengali"
            Regex("""[\u0900-\u097F]""").containsMatchIn(message) -> "Hindi"
            Regex("""[\u0400-\u04FF]""").containsMatchIn(message) -> "Russian"
            lower.contains("votre code") || lower.contains("mot de passe") || lower.contains("réinitialisation") || lower.contains("est votre code") -> "French"
            lower.contains("tu código") || lower.contains("contraseña") || lower.contains("recuperación") || lower.contains("código") -> "Spanish"
            lower.contains("kode anda") || lower.contains("kata sandi") || lower.contains("adalah kode") -> "Indonesian"
            lower.contains("seu código") || lower.contains("redefinição") || lower.contains("senha") -> "Portuguese"
            lower.contains("code") || lower.contains("password") || lower.contains("your") || lower.contains("facebook") -> "English"
            else -> "English"
        }
    }
}

object RcApiClient {
    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36"

    private fun openApiConnection(urlStr: String): HttpURLConnection {
        val urlObj = URL(urlStr)
        val proxy = AppProxyEngine.getJavaNetProxy(isRcOrFirebaseTraffic = true)
        return (if (proxy != null) urlObj.openConnection(proxy) else urlObj.openConnection()) as HttpURLConnection
    }

    private fun readResponse(conn: HttpURLConnection): String {
        val stream = if (conn.responseCode >= 400) conn.errorStream else conn.inputStream
        return stream?.let { BufferedReader(InputStreamReader(it)).use { r -> r.readText() } } ?: ""
    }

    internal fun normalizeTimeMs(raw: Long): Long {
        return if (raw in 1L..9_999_999_999L) raw * 1000L else raw
    }

    internal fun parseTimestampMs(obj: JSONObject, vararg keys: String): Long {
        for (k in keys) {
            val num = obj.optLong(k, 0L)
            if (num > 0L) return normalizeTimeMs(num)
            val str = obj.optString(k, "").trim()
            if (str.isNotEmpty() && str != "null") {
                parseUtcDateStringMs(str)?.let { return it }
            }
        }
        return 0L
    }

    private fun parseUtcDateStringMs(raw: String): Long? {
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd HH:mm:ss"
        )
        for (pattern in patterns) {
            try {
                val fmt = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                val parsed = fmt.parse(raw)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {}
        }
        return null
    }

    internal fun isFacebookService(sid: String): Boolean {
        val lower = sid.trim().lowercase()
        return lower.contains("fb") ||
            lower.contains("facebook") ||
            lower.contains("fblite") ||
            lower == "meta"
    }

    private fun formatRangeDisplay(raw: String): Pair<String, String> {
        val trimmed = raw.trim()
        val rid = trimmed.replace(Regex("[X*]+$", RegexOption.IGNORE_CASE), "").trim()
        val display = if (rid.isNotEmpty() && rid.all { it.isDigit() } && !trimmed.endsWith("X", ignoreCase = true)) {
            "${rid}XXX"
        } else {
            trimmed
        }
        return rid to display
    }

    fun resolveRangeRoute(
        rawInput: String,
        fallbackProvider: NumberApiProvider
    ): ResolvedRangeRoute {
        val trimmed = rawInput.trim()
        val stripTrailingX = { s: String -> s.trim().replace(Regex("X+$", RegexOption.IGNORE_CASE), "").trim() }
        return when {
            trimmed.startsWith("RCHUB-", ignoreCase = true) -> {
                val cleanBody = stripTrailingX(trimmed.substring(6))
                val display = if (cleanBody.isNotEmpty() && cleanBody.all { it.isDigit() }) {
                    "RCHUB-${cleanBody}XXX"
                } else {
                    "RCHUB-$cleanBody"
                }
                ResolvedRangeRoute(
                    provider = NumberApiProvider.ARZEN_SMS,
                    targetRid = cleanBody,
                    displayRange = display,
                    wasPrefixed = true
                )
            }
            trimmed.startsWith("RC-", ignoreCase = true) -> {
                val cleanBody = stripTrailingX(trimmed.substring(3))
                val display = if (cleanBody.isNotEmpty() && cleanBody.all { it.isDigit() }) {
                    "RC-${cleanBody}XXX"
                } else {
                    "RC-$cleanBody"
                }
                ResolvedRangeRoute(
                    provider = NumberApiProvider.MK_NETWORK,
                    targetRid = cleanBody,
                    displayRange = display,
                    wasPrefixed = true
                )
            }
            else -> {
                val cleanBody = stripTrailingX(trimmed)
                val display = if (cleanBody.isNotEmpty() && cleanBody.all { it.isDigit() }) {
                    "${cleanBody}XXX"
                } else {
                    cleanBody
                }
                ResolvedRangeRoute(
                    provider = fallbackProvider,
                    targetRid = cleanBody,
                    displayRange = display,
                    wasPrefixed = false
                )
            }
        }
    }

    fun applyProviderPrefix(
        items: List<TerminalRangeItem>,
        provider: NumberApiProvider
    ): List<TerminalRangeItem> {
        return items.map { item ->
            val rawCleanRid = item.rid
                .replace(Regex("^(RCHUB-|RC-)", RegexOption.IGNORE_CASE), "")
                .trim()
            val rawCleanDisplay = item.rangeRaw
                .replace(Regex("^(RCHUB-|RC-)", RegexOption.IGNORE_CASE), "")
                .trim()
            val iso = item.countryCode.ifEmpty {
                CountryDialCodeHelper.detectFromPhoneNumber(rawCleanRid)?.isoCode ?: ""
            }
            val (prefixedRid, prefixedRaw) = when (provider) {
                NumberApiProvider.MK_NETWORK -> "RC-$rawCleanRid" to "RC-$rawCleanDisplay"
                NumberApiProvider.ARZEN_SMS -> "RCHUB-$rawCleanRid" to "RCHUB-$rawCleanDisplay"
                NumberApiProvider.STEX, NumberApiProvider.SL_VIRTUAL -> rawCleanRid to rawCleanDisplay
            }
            item.copy(
                rid = prefixedRid,
                rangeRaw = prefixedRaw,
                countryCode = iso,
                provider = provider
            )
        }
    }

    fun apiFailText(httpCode: Int, body: String): String {
        val msg = try {
            val root = JSONObject(body)
            root.optString("message", "").trim().ifEmpty {
                root.optJSONObject("error")?.optString("message", "")?.trim() ?: ""
            }
        } catch (_: Exception) {
            ""
        }
        return when (httpCode) {
            401 -> if (msg.isNotEmpty()) "Unauthorized: $msg" else "Invalid API Key"
            403 -> if (msg.isNotEmpty()) msg else "API disabled / suspended"
            404 -> if (msg.isNotEmpty()) msg else "Not found"
            405 -> "Wrong HTTP method"
            422 -> if (msg.isNotEmpty()) msg else "Invalid request parameter"
            429 -> if (msg.isNotEmpty()) msg else "Rate limit hit, retry"
            500, 502 -> if (msg.isNotEmpty()) msg else "Server error"
            503 -> "Service temporarily unavailable"
            else -> if (msg.isNotEmpty()) "Error $httpCode: $msg" else "Error $httpCode"
        }
    }

    private fun authHeaderName(provider: NumberApiProvider): String {
        return when (provider) {
            NumberApiProvider.STEX -> "mauthapi"
            NumberApiProvider.MK_NETWORK -> "mknetwork-key"
            NumberApiProvider.SL_VIRTUAL -> "X-API-KEY"
            NumberApiProvider.ARZEN_SMS -> "X-API-Key"
        }
    }

    private fun executeGet(
        url: String,
        apiKey: String,
        provider: NumberApiProvider,
        readTimeoutMs: Int = 12000,
        onConnCreated: ((HttpURLConnection) -> Unit)? = null
    ): Pair<Int, String> {
        var conn: HttpURLConnection? = null
        return try {
            conn = openApiConnection(url)
            onConnCreated?.invoke(conn)
            conn.requestMethod = "GET"
            conn.setRequestProperty(authHeaderName(provider), apiKey.trim())
            conn.setRequestProperty("Accept", "application/json")
            conn.setRequestProperty("User-Agent", USER_AGENT)
            conn.connectTimeout = 8000
            conn.readTimeout = readTimeoutMs
            val code = conn.responseCode
            val body = readResponse(conn)
            code to body
        } finally {
            try { conn?.disconnect() } catch (_: Exception) {}
        }
    }

    private fun executePostJson(
        url: String,
        apiKey: String,
        provider: NumberApiProvider,
        payload: JSONObject,
        onConnCreated: ((HttpURLConnection) -> Unit)? = null
    ): Pair<Int, String> {
        var conn: HttpURLConnection? = null
        return try {
            conn = openApiConnection(url)
            onConnCreated?.invoke(conn)
            conn.requestMethod = "POST"
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty(authHeaderName(provider), apiKey.trim())
            conn.setRequestProperty("Accept", "application/json")
            conn.setRequestProperty("User-Agent", USER_AGENT)
            conn.connectTimeout = 10000
            conn.readTimeout = 15000
            conn.doOutput = true
            conn.outputStream.use { os ->
                os.write(payload.toString().toByteArray(Charsets.UTF_8))
                os.flush()
            }
            val code = conn.responseCode
            val body = readResponse(conn)
            code to body
        } finally {
            try { conn?.disconnect() } catch (_: Exception) {}
        }
    }

    suspend fun fetchBalance(
        baseUrl: String,
        apiKey: String,
        provider: NumberApiProvider = NumberApiProvider.STEX
    ): BalanceResult = withContext(Dispatchers.IO) {
        val cleanBase = baseUrl.trimEnd('/')
        val cleanKey = apiKey.trim()
        if (cleanBase.isEmpty() || cleanKey.isEmpty()) return@withContext BalanceResult(success = false)
        try {
            when (provider) {
                NumberApiProvider.STEX -> {
                    val (code, body) = executeGet("$cleanBase/success-otp", cleanKey, provider)
                    if (code == 200 && body.trimStart().startsWith("{")) {
                        val root = JSONObject(body)
                        val metaCode = root.optJSONObject("meta")?.optInt("code", 200) ?: 200
                        if (metaCode == 200) {
                            val otps = root.optJSONObject("data")?.optJSONArray("otps")
                            val count = otps?.length() ?: 0
                            return@withContext BalanceResult(
                                totalOtps = count,
                                success = true,
                                infoText = "🟢 Stex Active • $count recent OTPs"
                            )
                        }
                    }
                    BalanceResult(success = false)
                }
                NumberApiProvider.MK_NETWORK -> {
                    val (code, body) = executeGet("$cleanBase/whoami", cleanKey, provider)
                    if (code == 200 && body.trimStart().startsWith("{")) {
                        val root = JSONObject(body)
                        val meta = root.optJSONObject("meta")
                        val metaCode = meta?.optInt("code", 200) ?: 200
                        if (metaCode == 200) {
                            val data = root.optJSONObject("data")
                            val rateLimit = data?.optInt("rate_limit", 0) ?: 0
                            val bal = data?.optDouble("balance", Double.NaN) ?: Double.NaN
                            val currency = data?.optString("currency", "")?.trim() ?: ""
                            val infoParts = mutableListOf("🟢 MK Active")
                            if (!bal.isNaN()) {
                                infoParts.add(if (currency.isNotEmpty()) "$bal $currency" else "$bal")
                            }
                            if (rateLimit > 0) {
                                infoParts.add("$rateLimit req/m")
                            }
                            return@withContext BalanceResult(
                                balance = if (bal.isNaN()) 0.0 else bal,
                                currency = currency,
                                success = true,
                                infoText = infoParts.joinToString(" • ")
                            )
                        }
                    }
                    BalanceResult(success = false)
                }
                NumberApiProvider.SL_VIRTUAL -> {
                    val (code, body) = executeGet("$cleanBase/balance", cleanKey, provider)
                    parseSlBalanceResponse(code, body)
                }
                NumberApiProvider.ARZEN_SMS -> {
                    val (code, body) = executeGet("$cleanBase/me", cleanKey, provider)
                    parseArzenMeResponse(code, body)
                }
            }
        } catch (_: Exception) {
            BalanceResult(success = false)
        }
    }

    internal fun parseSlBalanceResponse(httpCode: Int, body: String): BalanceResult {
        if (httpCode !in 200..299 || !body.trimStart().startsWith("{")) {
            return BalanceResult(success = false)
        }
        return try {
            val root = JSONObject(body)
            if (!root.optString("status", "").equals("success", ignoreCase = true)) {
                return BalanceResult(success = false)
            }
            val data = root.optJSONObject("data") ?: return BalanceResult(success = false)
            val balStr = data.optString("balanceUsd", "").trim()
                .ifEmpty { data.optDouble("balanceUsd", 0.0).toString() }
            val bal = balStr.toDoubleOrNull() ?: 0.0
            val currency = data.optString("currency", "USD").trim().ifEmpty { "USD" }
            val username = data.optString("username", "").trim()
            val userSuffix = if (username.isNotEmpty()) " (@$username)" else ""
            BalanceResult(
                balance = bal,
                currency = currency,
                success = true,
                infoText = "🟢 SL Active • $$balStr $currency$userSuffix"
            )
        } catch (_: Exception) {
            BalanceResult(success = false)
        }
    }

    internal fun parseArzenMeResponse(httpCode: Int, body: String): BalanceResult {
        if (httpCode !in 200..299 || !body.trimStart().startsWith("{")) {
            return BalanceResult(success = false)
        }
        return try {
            val root = JSONObject(body)
            if (!root.optBoolean("ok", false)) {
                return BalanceResult(success = false)
            }
            val data = root.optJSONObject("data") ?: return BalanceResult(success = false)
            val bal = data.optDouble("balance", Double.NaN)
            val balStr = if (!bal.isNaN()) {
                String.format(Locale.US, "%.4f", bal).trimEnd('0').trimEnd('.')
            } else {
                data.optString("balance", "0").trim()
            }
            val parsedBal = if (!bal.isNaN()) bal else (balStr.toDoubleOrNull() ?: 0.0)
            val username = data.optString("username", "").trim()
            val userSuffix = if (username.isNotEmpty()) " (@$username)" else ""
            BalanceResult(
                balance = parsedBal,
                currency = "USD",
                success = true,
                infoText = "🟢 Arzen Active • $$balStr USD$userSuffix"
            )
        } catch (_: Exception) {
            BalanceResult(success = false)
        }
    }

    private data class RangeAccumulator(
        val rid: String,
        val rangeRaw: String,
        var hits: Int = 0,
        var lastAt: Long = 0L,
        var rate: Double = 0.0,
        val sids: LinkedHashSet<String> = LinkedHashSet(),
        var hasFb: Boolean = false,
        var forceHot: Boolean = false,
        var messagePreview: String = "",
        var appName: String = "",
        var otpType: String = "",
        var language: String = ""
    )

    internal fun parseConsoleResponse(
        httpCode: Int,
        body: String,
        fbOnly: Boolean = false
    ): RangeFetchResult {
        if (httpCode !in 200..299 || !body.trimStart().startsWith("{")) {
            return RangeFetchResult(error = apiFailText(httpCode, body))
        }
        return try {
            val root = JSONObject(body)
            val meta = root.optJSONObject("meta")
            val metaCode = meta?.optInt("code", 200) ?: 200
            val metaStatus = meta?.optString("status", "") ?: ""
            if (metaCode != 200 && metaStatus != "ok") {
                return RangeFetchResult(error = root.optString("message", "").ifEmpty { apiFailText(metaCode, body) })
            }

            val hitsArr = root.optJSONObject("data")?.optJSONArray("hits")
            val map = LinkedHashMap<String, RangeAccumulator>()
            var totalHitCount = 0

            if (hitsArr != null) {
                for (i in 0 until hitsArr.length()) {
                    val obj = hitsArr.optJSONObject(i) ?: continue
                    val rawRange = obj.optString("range", "").trim()
                    if (rawRange.isEmpty()) continue
                    val sid = obj.optString("sid", "").trim().ifEmpty { "Live" }
                    val msg = obj.optString("message", "").trim()
                    val isFb = isFacebookService(sid) || isFacebookService(msg)
                    if (fbOnly && !isFb) continue

                    val (rid, display) = formatRangeDisplay(rawRange)
                    if (rid.isEmpty()) continue
                    val timeMs = normalizeTimeMs(obj.optLong("time", 0L))
                    totalHitCount++

                    val acc = map.getOrPut(rid) { RangeAccumulator(rid = rid, rangeRaw = display) }
                    acc.hits += 1
                    if (timeMs > acc.lastAt) acc.lastAt = timeMs
                    acc.sids.add(sid)
                    if (isFb) acc.hasFb = true
                    if (msg.isNotEmpty()) {
                        if (acc.messagePreview.isEmpty()) acc.messagePreview = msg
                        val app = SmsClassificationHelper.detectFbApp(msg)
                        if (app != "Facebook" || acc.appName.isEmpty()) acc.appName = app
                        val otpT = SmsClassificationHelper.detectOtpType(msg)
                        if (acc.otpType.isEmpty() || otpT == "Forget") acc.otpType = otpT
                        val lang = SmsClassificationHelper.detectSmsLanguage(msg)
                        if (acc.language.isEmpty() || lang != "English") acc.language = lang
                    }
                }
            }

            val items = map.values
                .sortedWith(
                    compareByDescending<RangeAccumulator> { it.hasFb }
                        .thenByDescending { it.hits }
                        .thenByDescending { it.lastAt }
                )
                .map { acc ->
                    val app = if (acc.appName.isNotEmpty()) acc.appName else SmsClassificationHelper.detectFbApp(acc.messagePreview)
                    val otpT = if (acc.otpType.isNotEmpty()) acc.otpType else SmsClassificationHelper.detectOtpType(acc.messagePreview)
                    val lang = if (acc.language.isNotEmpty()) acc.language else SmsClassificationHelper.detectSmsLanguage(acc.messagePreview)
                    TerminalRangeItem(
                        rangeRaw = acc.rangeRaw,
                        rid = acc.rid,
                        hits = acc.hits,
                        highTraffic = acc.hasFb || acc.hits >= 2,
                        lastAt = acc.lastAt,
                        tag = acc.sids.take(2).joinToString(" • "),
                        countryCode = CountryDialCodeHelper.detectFromPhoneNumber(acc.rid)?.isoCode ?: "",
                        serviceName = if (acc.hasFb) "Facebook" else acc.sids.firstOrNull().orEmpty(),
                        messagePreview = acc.messagePreview,
                        appName = app,
                        otpType = otpT,
                        language = lang
                    )
                }

            val summary = if (totalHitCount > 0) {
                "🟢 Console: $totalHitCount hits (15m) • ${items.size} ranges"
            } else {
                "🟢 Console Online (0 recent hits)"
            }
            RangeFetchResult(items = items, summaryText = summary)
        } catch (_: Exception) {
            RangeFetchResult(error = "Invalid console response")
        }
    }

    internal fun parseLiveAccessResponse(
        httpCode: Int,
        body: String,
        fbOnly: Boolean = false
    ): RangeFetchResult {
        if (httpCode !in 200..299 || !body.trimStart().startsWith("{")) {
            return RangeFetchResult(error = apiFailText(httpCode, body))
        }
        return try {
            val root = JSONObject(body)
            val meta = root.optJSONObject("meta")
            val metaCode = meta?.optInt("code", 200) ?: 200
            val metaStatus = meta?.optString("status", "") ?: ""
            if (metaCode != 200 && metaStatus != "ok") {
                return RangeFetchResult(error = root.optString("message", "").ifEmpty { apiFailText(metaCode, body) })
            }

            val services = root.optJSONObject("data")?.optJSONArray("services")
            val map = LinkedHashMap<String, RangeAccumulator>()
            var serviceCount = 0

            if (services != null) {
                for (i in 0 until services.length()) {
                    val item = services.optJSONObject(i) ?: continue
                    val sid = item.optString("sid", "").trim()
                        .ifEmpty { item.optString("service_name", "").trim() }
                        .ifEmpty { "Live" }
                    val isFb = isFacebookService(sid)
                    if (fbOnly && !isFb) continue

                    val lastAt = normalizeTimeMs(item.optLong("last_at", 0L))
                    val ranges = item.optJSONArray("ranges") ?: continue
                    if (ranges.length() > 0) serviceCount++

                    for (r in 0 until ranges.length()) {
                        val raw = ranges.optString(r, "").trim()
                        if (raw.isEmpty()) continue
                        val (rid, display) = formatRangeDisplay(raw)
                        if (rid.isEmpty()) continue

                        val acc = map.getOrPut(rid) { RangeAccumulator(rid = rid, rangeRaw = display) }
                        if (lastAt > acc.lastAt) acc.lastAt = lastAt
                        acc.sids.add(sid)
                        if (isFb) acc.hasFb = true
                    }
                }
            }

            val items = map.values
                .sortedWith(
                    compareByDescending<RangeAccumulator> { it.hasFb }
                        .thenByDescending { it.lastAt }
                )
                .map { acc ->
                    TerminalRangeItem(
                        rangeRaw = acc.rangeRaw,
                        rid = acc.rid,
                        highTraffic = acc.hasFb,
                        lastAt = acc.lastAt,
                        tag = acc.sids.take(2).joinToString(" • "),
                        countryCode = CountryDialCodeHelper.detectFromPhoneNumber(acc.rid)?.isoCode ?: "",
                        serviceName = if (acc.hasFb) "Facebook" else acc.sids.firstOrNull().orEmpty()
                    )
                }

            val summary = "🟢 Live Access: $serviceCount services • ${items.size} ranges"
            RangeFetchResult(items = items, summaryText = summary)
        } catch (_: Exception) {
            RangeFetchResult(error = "Invalid liveaccess response")
        }
    }

    private fun extractJsonArrayFromData(dataAny: Any?, preferredKeys: List<String>): JSONArray? {
        if (dataAny is JSONArray) return dataAny
        val obj = dataAny as? JSONObject ?: return null
        for (key in preferredKeys) {
            obj.optJSONArray(key)?.let { return it }
        }
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            obj.optJSONArray(k)?.let { return it }
        }
        return null
    }

    internal fun parseMkAccessListResponse(
        httpCode: Int,
        body: String,
        fbOnly: Boolean = false
    ): RangeFetchResult {
        if (httpCode !in 200..299 || !body.trimStart().startsWith("{")) {
            return RangeFetchResult(error = apiFailText(httpCode, body))
        }
        return try {
            val root = JSONObject(body)
            val meta = root.optJSONObject("meta")
            val metaCode = meta?.optInt("code", 200) ?: 200
            val metaStatus = meta?.optString("status", "") ?: ""
            if (metaCode != 200 && !metaStatus.equals("success", true) && !metaStatus.equals("ok", true)) {
                return RangeFetchResult(error = root.optString("message", "").ifEmpty { apiFailText(metaCode, body) })
            }

            val arr = extractJsonArrayFromData(
                root.opt("data"),
                listOf("access_list", "ranges", "items", "list", "results", "countries", "services")
            )
            val map = LinkedHashMap<String, RangeAccumulator>()

            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val country = obj.optString("country", "").ifEmpty { obj.optString("country_name", "") }.trim()
                    val operator = obj.optString("operator", "").ifEmpty { obj.optString("network", "") }.trim()
                    val sid = obj.optString("sid", "").ifEmpty { obj.optString("service", "") }.ifEmpty { obj.optString("service_name", "") }.trim()
                    val isFb = isFacebookService(sid)
                    if (fbOnly && !isFb) continue

                    val nestedRanges = obj.optJSONArray("ranges")
                    if (nestedRanges != null && nestedRanges.length() > 0) {
                        val lastAt = parseTimestampMs(obj, "last_at", "time", "updated_at", "received_at_iso", "received_at")
                        val itemRate = obj.optDouble("rate", obj.optDouble("price", 0.0))
                        for (r in 0 until nestedRanges.length()) {
                            val rawOrObj = nestedRanges.opt(r)
                            val rawRange = when (rawOrObj) {
                                is String -> rawOrObj.trim()
                                is JSONObject -> rawOrObj.optString("range", rawOrObj.optString("prefix", "")).trim()
                                else -> ""
                            }
                            if (rawRange.isEmpty()) continue
                            val (rid, display) = formatRangeDisplay(rawRange)
                            if (rid.isEmpty()) continue
                            val acc = map.getOrPut(rid) { RangeAccumulator(rid = rid, rangeRaw = display) }
                            if (lastAt > acc.lastAt) acc.lastAt = lastAt
                            if (itemRate > 0.0 && acc.rate == 0.0) acc.rate = itemRate
                            if (sid.isNotEmpty()) acc.sids.add(sid)
                            if (operator.isNotEmpty()) acc.sids.add(operator)
                            if (isFb) acc.hasFb = true
                        }
                        continue
                    }

                    val rawRange = obj.optString("range", "")
                        .ifEmpty { obj.optString("prefix", "") }
                        .ifEmpty { obj.optString("number_range", "") }
                        .ifEmpty { obj.optString("rid", "") }
                        .trim()
                    if (rawRange.isEmpty()) continue
                    val (rid, display) = formatRangeDisplay(rawRange)
                    if (rid.isEmpty()) continue

                    val hits = obj.optInt("hits", obj.optInt("count", obj.optInt("otp_count", obj.optInt("total", 0))))
                    val rate = obj.optDouble("rate", obj.optDouble("price", 0.0))
                    val healthStr = obj.optString("health", "").lowercase()
                    val healthNum = obj.optDouble("health", 0.0)
                    val isHot = obj.optBoolean("high_traffic", false) ||
                        healthStr.contains("good") || healthStr.contains("high") || healthStr.contains("hot") ||
                        (!healthNum.isNaN() && healthNum >= 70.0)
                    val lastAt = parseTimestampMs(obj, "last_at", "time", "updated_at", "received_at_iso", "received_at")

                    val acc = map.getOrPut(rid) { RangeAccumulator(rid = rid, rangeRaw = display) }
                    acc.hits = maxOf(acc.hits, hits)
                    if (lastAt > acc.lastAt) acc.lastAt = lastAt
                    if (rate > 0.0) acc.rate = rate
                    if (isHot) acc.forceHot = true
                    if (isFb) acc.hasFb = true
                    if (sid.isNotEmpty()) acc.sids.add(sid)
                    if (operator.isNotEmpty()) acc.sids.add(operator)
                    if (acc.sids.isEmpty() && country.isNotEmpty()) acc.sids.add(country)
                }
            }

            val items = map.values
                .sortedWith(
                    compareByDescending<RangeAccumulator> { it.hasFb }
                        .thenByDescending { it.forceHot }
                        .thenByDescending { it.hits }
                        .thenByDescending { it.lastAt }
                )
                .map { acc ->
                    TerminalRangeItem(
                        rangeRaw = acc.rangeRaw,
                        rid = acc.rid,
                        rate = acc.rate,
                        hits = acc.hits,
                        highTraffic = acc.hasFb || acc.forceHot || acc.hits >= 2,
                        lastAt = acc.lastAt,
                        tag = acc.sids.take(2).joinToString(" • ").ifEmpty { "MK Access" },
                        countryCode = CountryDialCodeHelper.detectFromPhoneNumber(acc.rid)?.isoCode ?: "",
                        serviceName = if (acc.hasFb) "Facebook" else acc.sids.firstOrNull().orEmpty()
                    )
                }

            RangeFetchResult(
                items = items,
                summaryText = "🟢 MK Access List: ${items.size} ranges"
            )
        } catch (_: Exception) {
            RangeFetchResult(error = "Invalid MK access_list response")
        }
    }

    internal fun parseMkRadarResponse(
        httpCode: Int,
        body: String,
        fbOnly: Boolean = false
    ): RangeFetchResult {
        if (httpCode !in 200..299 || !body.trimStart().startsWith("{")) {
            return RangeFetchResult(error = apiFailText(httpCode, body))
        }
        return try {
            val root = JSONObject(body)
            val meta = root.optJSONObject("meta")
            val metaCode = meta?.optInt("code", 200) ?: 200
            val metaStatus = meta?.optString("status", "") ?: ""
            if (metaCode != 200 && !metaStatus.equals("success", true) && !metaStatus.equals("ok", true)) {
                return RangeFetchResult(error = root.optString("message", "").ifEmpty { apiFailText(metaCode, body) })
            }

            val arr = extractJsonArrayFromData(
                root.opt("data"),
                listOf("radar", "hits", "messages", "traffic", "items", "list", "results")
            )
            val map = LinkedHashMap<String, RangeAccumulator>()
            var totalHits = 0

            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val sid = obj.optString("sid", "")
                        .ifEmpty { obj.optString("service", "") }
                        .ifEmpty { obj.optString("service_name", "") }
                        .ifEmpty { obj.optString("app", "") }
                        .trim()
                    val smsText = obj.optString("full_sms", obj.optString("message", "")).trim()
                    val looksLikeFbSms = smsText.contains("facebook", true) || smsText.contains("fb-", true)
                    val isFb = isFacebookService(sid) || looksLikeFbSms
                    if (fbOnly && !isFb) continue

                    var rawRange = obj.optString("range", "")
                        .ifEmpty { obj.optString("prefix", "") }
                        .ifEmpty { obj.optString("rid", "") }
                        .trim()
                    if (rawRange.isEmpty()) {
                        val maskedNum = obj.optString("number", obj.optString("masked_number", "")).trim().removePrefix("+")
                        val leadingDigits = maskedNum.takeWhile { it.isDigit() }
                        if (leadingDigits.length >= 3) {
                            rawRange = "${leadingDigits}XXX"
                        }
                    }
                    if (rawRange.isEmpty()) continue

                    val (rid, display) = formatRangeDisplay(rawRange)
                    if (rid.isEmpty()) continue

                    val country = obj.optString("country", "").trim()
                    val operator = obj.optString("operator", "").trim()
                    val tagLabel = sid.ifEmpty {
                        if (looksLikeFbSms) "Facebook" else listOf(country, operator).filter { it.isNotEmpty() }.joinToString(" • ").ifEmpty { "Radar" }
                    }
                    val lastAt = parseTimestampMs(obj, "time", "last_at", "received_at_iso", "received_at", "created_at")
                    val entryHits = obj.optInt("hits", obj.optInt("count", 1)).coerceAtLeast(1)
                    totalHits += entryHits

                    val acc = map.getOrPut(rid) { RangeAccumulator(rid = rid, rangeRaw = display) }
                    acc.hits += entryHits
                    if (lastAt > acc.lastAt) acc.lastAt = lastAt
                    acc.sids.add(tagLabel)
                    if (isFb) acc.hasFb = true
                    if (smsText.isNotEmpty()) {
                        if (acc.messagePreview.isEmpty()) acc.messagePreview = smsText
                        val app = SmsClassificationHelper.detectFbApp(smsText)
                        if (app != "Facebook" || acc.appName.isEmpty()) acc.appName = app
                        val otpT = SmsClassificationHelper.detectOtpType(smsText)
                        if (acc.otpType.isEmpty() || otpT == "Forget") acc.otpType = otpT
                        val lang = SmsClassificationHelper.detectSmsLanguage(smsText)
                        if (acc.language.isEmpty() || lang != "English") acc.language = lang
                    }
                }
            }

            val items = map.values
                .sortedWith(
                    compareByDescending<RangeAccumulator> { it.hasFb }
                        .thenByDescending { it.hits }
                        .thenByDescending { it.lastAt }
                )
                .map { acc ->
                    val app = if (acc.appName.isNotEmpty()) acc.appName else SmsClassificationHelper.detectFbApp(acc.messagePreview)
                    val otpT = if (acc.otpType.isNotEmpty()) acc.otpType else SmsClassificationHelper.detectOtpType(acc.messagePreview)
                    val lang = if (acc.language.isNotEmpty()) acc.language else SmsClassificationHelper.detectSmsLanguage(acc.messagePreview)
                    TerminalRangeItem(
                        rangeRaw = acc.rangeRaw,
                        rid = acc.rid,
                        hits = acc.hits,
                        highTraffic = acc.hasFb || acc.hits >= 2,
                        lastAt = acc.lastAt,
                        tag = acc.sids.take(2).joinToString(" • "),
                        countryCode = CountryDialCodeHelper.detectFromPhoneNumber(acc.rid)?.isoCode ?: "",
                        serviceName = if (acc.hasFb) "Facebook" else acc.sids.firstOrNull().orEmpty(),
                        messagePreview = acc.messagePreview,
                        appName = app,
                        otpType = otpT,
                        language = lang
                    )
                }

            val summary = if (totalHits > 0) {
                "🟢 MK Radar: $totalHits hits • ${items.size} ranges"
            } else {
                "🟢 MK Radar Online (0 recent hits)"
            }
            RangeFetchResult(items = items, summaryText = summary)
        } catch (_: Exception) {
            RangeFetchResult(error = "Invalid MK radar response")
        }
    }

    internal fun parseSlLiveConsoleResponse(
        httpCode: Int,
        body: String,
        fbOnly: Boolean = false
    ): RangeFetchResult {
        if (httpCode !in 200..299 || !body.trimStart().startsWith("{")) {
            return RangeFetchResult(error = apiFailText(httpCode, body))
        }
        return try {
            val root = JSONObject(body)
            if (!root.optString("status", "").equals("success", ignoreCase = true)) {
                return RangeFetchResult(error = root.optString("message", "").ifEmpty { apiFailText(httpCode, body) })
            }
            val arr = root.optJSONArray("data")
            val accMap = LinkedHashMap<String, TerminalRangeItem>()
            var totalHits = 0
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val service = obj.optString("service", "").trim().ifEmpty { "Live" }
                    val isFb = isFacebookService(service)
                    if (fbOnly && !isFb) continue

                    var rawPrefix = obj.optString("rangePrefix", "").trim()
                    if (rawPrefix.isEmpty()) {
                        val masked = obj.optString("maskedNumber", "").trim().removePrefix("+")
                        rawPrefix = masked.takeWhile { it.isDigit() }
                    }
                    if (rawPrefix.isEmpty()) continue
                    val (rid, display) = formatRangeDisplay(rawPrefix)
                    if (rid.isEmpty()) continue

                    val batchTag = obj.optString("tag", "").trim()
                    val lastAt = parseTimestampMs(obj, "receivedAt", "received_at")
                    val countryIso = CountryDialCodeHelper.detectFromPhoneNumber(rid)?.isoCode ?: ""
                    val key = "$rid|$batchTag"
                    totalHits++

                    val msgPreview = obj.optString("message", obj.optString("sms", "")).trim()
                    val app = SmsClassificationHelper.detectFbApp(msgPreview)
                    val otpT = SmsClassificationHelper.detectOtpType(msgPreview)
                    val lang = SmsClassificationHelper.detectSmsLanguage(msgPreview)
                    val prev = accMap[key]
                    if (prev == null) {
                        val badgeTag = listOf(service, batchTag).filter { it.isNotEmpty() }.joinToString(" • ")
                        accMap[key] = TerminalRangeItem(
                            rangeRaw = display,
                            rid = rid,
                            hits = 1,
                            highTraffic = isFb,
                            lastAt = lastAt,
                            tag = badgeTag.ifEmpty { "SL Live" },
                            countryCode = countryIso,
                            batchTag = batchTag,
                            serviceName = service,
                            currencyLabel = "USD",
                            messagePreview = msgPreview,
                            appName = app,
                            otpType = otpT,
                            language = lang
                        )
                    } else {
                        val bestApp = if (prev.appName.isNotEmpty() && prev.appName != "Facebook") prev.appName else app
                        val bestOtpT = if (prev.otpType.isNotEmpty() && prev.otpType != "Forget") prev.otpType else otpT
                        val bestLang = if (prev.language.isNotEmpty() && prev.language != "English") prev.language else lang
                        accMap[key] = prev.copy(
                            hits = prev.hits + 1,
                            highTraffic = prev.highTraffic || isFb || (prev.hits + 1) >= 2,
                            lastAt = maxOf(prev.lastAt, lastAt),
                            messagePreview = prev.messagePreview.ifEmpty { msgPreview },
                            appName = bestApp,
                            otpType = bestOtpT,
                            language = bestLang
                        )
                    }
                }
            }
            val items = accMap.values.sortedWith(
                compareByDescending<TerminalRangeItem> { it.hits }
                    .thenByDescending { it.highTraffic }
                    .thenByDescending { it.lastAt }
            )
            RangeFetchResult(
                items = items,
                summaryText = if (totalHits > 0) "🟢 SL Console: $totalHits hits • ${items.size} ranges" else "🟢 SL Console Online (0 hits)"
            )
        } catch (_: Exception) {
            RangeFetchResult(error = "Invalid SL live-console response")
        }
    }

    internal fun parseSlAvailableCountriesResponse(
        httpCode: Int,
        body: String,
        fbOnly: Boolean = false
    ): RangeFetchResult {
        if (httpCode !in 200..299 || !body.trimStart().startsWith("{")) {
            return RangeFetchResult(error = apiFailText(httpCode, body))
        }
        return try {
            val root = JSONObject(body)
            if (!root.optString("status", "").equals("success", ignoreCase = true)) {
                return RangeFetchResult(error = root.optString("message", "").ifEmpty { apiFailText(httpCode, body) })
            }
            val arr = root.optJSONArray("data")
            val items = mutableListOf<TerminalRangeItem>()
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val service = obj.optString("service", "").trim()
                    val isFb = isFacebookService(service)
                    val isAny = service.contains("any", ignoreCase = true) || service.isEmpty()
                    if (fbOnly && !isFb && !isAny) continue

                    val iso = obj.optString("countryCode", "").trim().uppercase()
                    val prefix = obj.optString("prefix", "").trim()
                    val batchTag = obj.optString("tag", "").trim().ifEmpty {
                        obj.optJSONArray("tags")?.optString(0, "")?.trim() ?: ""
                    }
                    val rid = prefix.ifEmpty { batchTag }
                    if (rid.isEmpty()) continue
                    val display = if (prefix.isNotEmpty()) "${prefix}XXX" else batchTag
                    val rate = obj.optString("rateUsd", "").toDoubleOrNull()
                        ?: obj.optDouble("rateUsd", 0.0).let { if (it.isNaN()) 0.0 else it }
                    val badge = listOf(batchTag, service).filter { it.isNotEmpty() }.joinToString(" • ")

                    items.add(
                        TerminalRangeItem(
                            rangeRaw = display,
                            rid = rid,
                            rate = rate,
                            highTraffic = isFb,
                            tag = badge.ifEmpty { iso.ifEmpty { "SL Stock" } },
                            countryCode = iso,
                            batchTag = batchTag,
                            serviceName = service.ifEmpty { "ANY (All Services)" },
                            currencyLabel = "USD"
                        )
                    )
                }
            }
            val sorted = items.sortedWith(
                compareByDescending<TerminalRangeItem> { it.highTraffic }
                    .thenBy { it.rate }
            )
            RangeFetchResult(
                items = sorted,
                summaryText = "🟢 SL Countries: ${sorted.size} batches"
            )
        } catch (_: Exception) {
            RangeFetchResult(error = "Invalid SL available-countries response")
        }
    }

    internal fun parseSlAvailableServicesResponse(
        httpCode: Int,
        body: String,
        fbOnly: Boolean = false
    ): RangeFetchResult {
        if (httpCode !in 200..299 || !body.trimStart().startsWith("{")) {
            return RangeFetchResult(error = apiFailText(httpCode, body))
        }
        return try {
            val root = JSONObject(body)
            if (!root.optString("status", "").equals("success", ignoreCase = true)) {
                return RangeFetchResult(error = root.optString("message", "").ifEmpty { apiFailText(httpCode, body) })
            }
            val arr = root.optJSONArray("data")
            val items = mutableListOf<TerminalRangeItem>()
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val svcObj = arr.optJSONObject(i) ?: continue
                    val service = svcObj.optString("service", "").trim()
                    val code = svcObj.optString("code", "").trim()
                    val isFb = isFacebookService(service) || isFacebookService(code)
                    if (fbOnly && !isFb) continue

                    val defaultRate = svcObj.optString("rateUsd", "").toDoubleOrNull()
                        ?: svcObj.optDouble("rateUsd", 0.0).let { if (it.isNaN()) 0.0 else it }
                    val countries = svcObj.optJSONArray("countries") ?: continue
                    for (c in 0 until countries.length()) {
                        val cObj = countries.optJSONObject(c) ?: continue
                        val iso = cObj.optString("countryCode", "").trim().uppercase()
                        val prefix = cObj.optString("prefix", "").trim()
                        val batchTag = cObj.optString("tag", "").trim().ifEmpty {
                            cObj.optJSONArray("tags")?.optString(0, "")?.trim() ?: ""
                        }
                        val rid = prefix.ifEmpty { batchTag }
                        if (rid.isEmpty()) continue
                        val display = if (prefix.isNotEmpty()) "${prefix}XXX" else batchTag
                        val rate = (cObj.optString("rateUsd", "").toDoubleOrNull()
                            ?: cObj.optDouble("rateUsd", defaultRate)).let { if (it.isNaN()) defaultRate else it }
                        val badge = listOf(if (isFb) "Facebook" else service, batchTag)
                            .filter { it.isNotEmpty() }
                            .joinToString(" • ")

                        items.add(
                            TerminalRangeItem(
                                rangeRaw = display,
                                rid = rid,
                                rate = rate,
                                highTraffic = isFb,
                                tag = badge,
                                countryCode = iso,
                                batchTag = batchTag,
                                serviceName = service.ifEmpty { "ANY (All Services)" },
                                currencyLabel = "USD"
                            )
                        )
                    }
                }
            }
            val sorted = items.sortedWith(
                compareByDescending<TerminalRangeItem> { it.highTraffic }
                    .thenBy { it.rate }
            )
            RangeFetchResult(
                items = sorted,
                summaryText = "🟢 SL Catalog: ${sorted.size} routes"
            )
        } catch (_: Exception) {
            RangeFetchResult(error = "Invalid SL available-services response")
        }
    }

    internal fun parseArzenConsoleResponse(
        httpCode: Int,
        body: String,
        fbOnly: Boolean = false
    ): RangeFetchResult {
        if (httpCode !in 200..299 || !body.trimStart().startsWith("{")) {
            return RangeFetchResult(error = apiFailText(httpCode, body))
        }
        return try {
            val root = JSONObject(body)
            if (!root.optBoolean("ok", false)) {
                return RangeFetchResult(error = apiFailText(httpCode, body))
            }
            val data = root.optJSONObject("data") ?: return RangeFetchResult(error = "Invalid Arzen console")
            val hitsArr = data.optJSONArray("hits")
            val accMap = LinkedHashMap<String, RangeAccumulator>()
            var totalHits = 0
            if (hitsArr != null) {
                for (i in 0 until hitsArr.length()) {
                    val obj = hitsArr.optJSONObject(i) ?: continue
                    val rawRange = obj.optString("range", "").trim()
                    if (rawRange.isEmpty()) continue
                    val (rid, display) = formatRangeDisplay(rawRange)
                    if (rid.isEmpty()) continue

                    val service = obj.optString("service", "").trim()
                        .ifEmpty { obj.optString("sid", "").trim() }
                    val msg = obj.optString("message", "")
                    val isFb = isFacebookService(service) || isFacebookService(msg)
                    if (fbOnly && !isFb) continue

                    totalHits++
                    val lastAt = parseTimestampMs(obj, "ts", "time")
                    val country = obj.optString("country", "").trim()
                    val acc = accMap.getOrPut(rid) { RangeAccumulator(rid = rid, rangeRaw = display) }
                    acc.hits++
                    if (lastAt > acc.lastAt) acc.lastAt = lastAt
                    if (isFb) acc.hasFb = true
                    if (service.isNotEmpty()) acc.sids.add(service)
                    if (country.isNotEmpty() && acc.sids.size < 2) acc.sids.add(country)
                    if (msg.isNotEmpty()) {
                        if (acc.messagePreview.isEmpty()) acc.messagePreview = msg.trim()
                        val app = SmsClassificationHelper.detectFbApp(msg)
                        if (app != "Facebook" || acc.appName.isEmpty()) acc.appName = app
                        val otpT = SmsClassificationHelper.detectOtpType(msg)
                        if (acc.otpType.isEmpty() || otpT == "Forget") acc.otpType = otpT
                        val lang = SmsClassificationHelper.detectSmsLanguage(msg)
                        if (acc.language.isEmpty() || lang != "English") acc.language = lang
                    }
                    if (obj.optBoolean("bulk", false) && acc.hits >= 2) acc.forceHot = true
                }
            }
            val items = accMap.values.map { acc ->
                val isHot = acc.hasFb || acc.hits >= 2 || acc.forceHot
                val app = if (acc.appName.isNotEmpty()) acc.appName else SmsClassificationHelper.detectFbApp(acc.messagePreview)
                val otpT = if (acc.otpType.isNotEmpty()) acc.otpType else SmsClassificationHelper.detectOtpType(acc.messagePreview)
                val lang = if (acc.language.isNotEmpty()) acc.language else SmsClassificationHelper.detectSmsLanguage(acc.messagePreview)
                TerminalRangeItem(
                    rangeRaw = acc.rangeRaw,
                    rid = acc.rid,
                    hits = acc.hits,
                    highTraffic = isHot,
                    lastAt = acc.lastAt,
                    tag = acc.sids.take(2).joinToString(" • ").ifEmpty { "Live" },
                    countryCode = CountryDialCodeHelper.detectFromPhoneNumber(acc.rid)?.isoCode ?: "",
                    serviceName = if (acc.hasFb) "Facebook" else acc.sids.firstOrNull().orEmpty(),
                    messagePreview = acc.messagePreview,
                    appName = app,
                    otpType = otpT,
                    language = lang
                )
            }.sortedWith(
                compareByDescending<TerminalRangeItem> { it.hits }
                    .thenByDescending { it.highTraffic }
                    .thenByDescending { it.lastAt }
            )
            RangeFetchResult(
                items = items,
                summaryText = if (totalHits > 0) "🟢 Arzen Console: $totalHits hits • ${items.size} ranges" else "🟢 Arzen Console Online (0 hits)"
            )
        } catch (_: Exception) {
            RangeFetchResult(error = "Invalid Arzen console response")
        }
    }

    internal fun parseArzenRangesResponse(
        httpCode: Int,
        body: String,
        fbOnly: Boolean = false
    ): RangeFetchResult {
        if (httpCode !in 200..299 || !body.trimStart().startsWith("{")) {
            return RangeFetchResult(error = apiFailText(httpCode, body))
        }
        return try {
            val root = JSONObject(body)
            if (!root.optBoolean("ok", false)) {
                return RangeFetchResult(error = apiFailText(httpCode, body))
            }
            val data = root.optJSONObject("data") ?: return RangeFetchResult(error = "Invalid Arzen ranges")
            val itemsArr = data.optJSONArray("items")
            val accMap = LinkedHashMap<String, TerminalRangeItem>()
            if (itemsArr != null) {
                for (i in 0 until itemsArr.length()) {
                    val obj = itemsArr.optJSONObject(i) ?: continue
                    val rawRange = obj.optString("prefix", "").trim()
                        .ifEmpty { obj.optString("range", "").trim() }
                    if (rawRange.isEmpty()) continue
                    val (rid, display) = formatRangeDisplay(rawRange)
                    if (rid.isEmpty()) continue

                    val service = obj.optString("service", "").trim()
                    val isFb = isFacebookService(service)
                    if (fbOnly && !isFb) continue

                    val hits = obj.optInt("count", 1).coerceAtLeast(1)
                    val lastAt = parseTimestampMs(obj, "last_at", "ts")
                    val country = obj.optString("country", "").trim()
                    val badge = listOf(service, country).filter { it.isNotEmpty() }.take(2).joinToString(" • ")

                    val countryIso = CountryDialCodeHelper.detectFromPhoneNumber(rid)?.isoCode ?: ""
                    val prev = accMap[rid]
                    if (prev == null) {
                        accMap[rid] = TerminalRangeItem(
                            rangeRaw = display,
                            rid = rid,
                            hits = hits,
                            highTraffic = isFb || hits >= 3,
                            lastAt = lastAt,
                            tag = badge.ifEmpty { "Arzen Live" },
                            countryCode = countryIso,
                            serviceName = service.ifEmpty { "Live" }
                        )
                    } else {
                        accMap[rid] = prev.copy(
                            hits = prev.hits + hits,
                            highTraffic = prev.highTraffic || isFb || (prev.hits + hits) >= 3,
                            lastAt = maxOf(prev.lastAt, lastAt)
                        )
                    }
                }
            }
            val sorted = accMap.values.sortedWith(
                compareByDescending<TerminalRangeItem> { it.highTraffic }
                    .thenByDescending { it.hits }
                    .thenByDescending { it.lastAt }
            )
            RangeFetchResult(
                items = sorted,
                summaryText = "🟢 Arzen Live: ${sorted.size} ranges"
            )
        } catch (_: Exception) {
            RangeFetchResult(error = "Invalid Arzen ranges response")
        }
    }

    suspend fun fetchRanges(
        baseUrl: String,
        apiKey: String,
        tabIndex: Int,
        provider: NumberApiProvider = NumberApiProvider.STEX
    ): RangeFetchResult = withContext(Dispatchers.IO) {
        val cleanBase = baseUrl.trimEnd('/')
        val cleanKey = apiKey.trim()
        if (cleanBase.isEmpty() || cleanKey.isEmpty()) {
            return@withContext RangeFetchResult(error = "API Key / URL missing")
        }
        try {
            val rawRes = when (provider) {
                NumberApiProvider.STEX -> fetchStexRanges(cleanBase, cleanKey, tabIndex)
                NumberApiProvider.MK_NETWORK -> fetchMkRanges(cleanBase, cleanKey, tabIndex)
                NumberApiProvider.SL_VIRTUAL -> fetchSlRanges(cleanBase, cleanKey, tabIndex)
                NumberApiProvider.ARZEN_SMS -> fetchArzenRanges(cleanBase, cleanKey, tabIndex)
            }
            rawRes.copy(items = applyProviderPrefix(rawRes.items, provider))
        } catch (_: Exception) {
            RangeFetchResult(error = "Network error")
        }
    }

    suspend fun fetchFacebookRangesForProvider(
        baseUrl: String,
        apiKey: String,
        provider: NumberApiProvider
    ): RangeFetchResult = fetchRanges(baseUrl, apiKey, tabIndex = 2, provider = provider)

    suspend fun fetchConsoleForProvider(
        baseUrl: String,
        apiKey: String,
        provider: NumberApiProvider,
        fbOnly: Boolean = true
    ): RangeFetchResult = withContext(Dispatchers.IO) {
        val cleanBase = baseUrl.trimEnd('/')
        val cleanKey = apiKey.trim()
        if (cleanBase.isEmpty() || cleanKey.isEmpty()) {
            return@withContext RangeFetchResult(error = "${provider.shortLabel} Key missing")
        }
        try {
            val rawRes = when (provider) {
                NumberApiProvider.STEX -> {
                    val (code, body) = executeGet("$cleanBase/console", cleanKey, NumberApiProvider.STEX)
                    parseConsoleResponse(code, body, fbOnly = fbOnly)
                }
                NumberApiProvider.MK_NETWORK -> {
                    val (code, body) = executeGet("$cleanBase/radar?limit=200", cleanKey, NumberApiProvider.MK_NETWORK)
                    parseMkRadarResponse(code, body, fbOnly = fbOnly)
                }
                NumberApiProvider.SL_VIRTUAL -> {
                    val (code, body) = executeGet("$cleanBase/live-console?limit=100", cleanKey, NumberApiProvider.SL_VIRTUAL)
                    parseSlLiveConsoleResponse(code, body, fbOnly = fbOnly)
                }
                NumberApiProvider.ARZEN_SMS -> {
                    val endpoint = if (fbOnly) {
                        "$cleanBase/console?service=Facebook&limit=150"
                    } else {
                        "$cleanBase/console?limit=150"
                    }
                    val (code, body) = executeGet(endpoint, cleanKey, NumberApiProvider.ARZEN_SMS)
                    parseArzenConsoleResponse(code, body, fbOnly = fbOnly)
                }
            }
            rawRes.copy(items = applyProviderPrefix(rawRes.items, provider))
        } catch (_: Exception) {
            RangeFetchResult(error = "${provider.shortLabel}: Network error")
        }
    }

    suspend fun fetchAllPanelsFacebookRanges(
        configs: List<ProviderApiConfig>,
        filterProvider: NumberApiProvider? = null
    ): RangeFetchResult = withContext(Dispatchers.IO) {
        val targetConfigs = configs.filter { cfg ->
            cfg.apiKey.isNotBlank() && cfg.baseUrl.isNotBlank() &&
                (filterProvider == null || cfg.provider == filterProvider)
        }
        if (targetConfigs.isEmpty()) {
            val missingLabel = filterProvider?.displayName ?: "any provider"
            return@withContext RangeFetchResult(
                error = "Set API key for $missingLabel in Menu",
                summaryText = "⚠️ No API Key configured"
            )
        }
        coroutineScope {
            val results = targetConfigs.map { cfg ->
                async {
                    cfg.provider to fetchFacebookRangesForProvider(cfg.baseUrl, cfg.apiKey, cfg.provider)
                }
            }.map { it.await() }

            val combined = mutableListOf<TerminalRangeItem>()
            val activeParts = mutableListOf<String>()
            val errors = mutableListOf<String>()
            for ((prov, res) in results) {
                if (res.items.isNotEmpty()) {
                    combined.addAll(res.items)
                    activeParts.add("${prov.shortLabel}:${res.items.size}")
                } else if (res.error.isNotEmpty()) {
                    errors.add("${prov.shortLabel}: ${res.error}")
                } else {
                    activeParts.add("${prov.shortLabel}:0")
                }
            }
            val sorted = combined.sortedWith(
                compareByDescending<TerminalRangeItem> { it.hits }
                    .thenByDescending { it.lastAt }
                    .thenByDescending { it.highTraffic }
            )
            val summary = if (activeParts.isNotEmpty()) {
                "🟢 FB Ranges (${activeParts.joinToString(" • ")})"
            } else {
                "⚠️ ${errors.firstOrNull() ?: "No FB ranges"}"
            }
            RangeFetchResult(
                items = sorted,
                error = if (sorted.isEmpty() && errors.isNotEmpty()) errors.joinToString(" | ") else "",
                summaryText = summary
            )
        }
    }

    suspend fun fetchAllPanelsConsole(
        configs: List<ProviderApiConfig>,
        filterProvider: NumberApiProvider? = null,
        fbOnly: Boolean = true
    ): RangeFetchResult = withContext(Dispatchers.IO) {
        val targetConfigs = configs.filter { cfg ->
            cfg.apiKey.isNotBlank() && cfg.baseUrl.isNotBlank() &&
                (filterProvider == null || cfg.provider == filterProvider)
        }
        if (targetConfigs.isEmpty()) {
            val missingLabel = filterProvider?.displayName ?: "any provider"
            return@withContext RangeFetchResult(
                error = "Set API key for $missingLabel in Menu",
                summaryText = "⚠️ No API Key configured"
            )
        }
        coroutineScope {
            val results = targetConfigs.map { cfg ->
                async {
                    cfg.provider to fetchConsoleForProvider(cfg.baseUrl, cfg.apiKey, cfg.provider, fbOnly = fbOnly)
                }
            }.map { it.await() }

            val combined = mutableListOf<TerminalRangeItem>()
            val activeParts = mutableListOf<String>()
            val errors = mutableListOf<String>()
            for ((prov, res) in results) {
                if (res.items.isNotEmpty()) {
                    combined.addAll(res.items)
                    activeParts.add("${prov.shortLabel}:${res.items.size}")
                } else if (res.error.isNotEmpty()) {
                    errors.add("${prov.shortLabel}: ${res.error}")
                } else {
                    activeParts.add("${prov.shortLabel}:0")
                }
            }
            val sorted = combined.sortedWith(
                compareByDescending<TerminalRangeItem> { it.hits }
                    .thenByDescending { it.lastAt }
                    .thenByDescending { it.highTraffic }
            )
            val modeLabel = if (fbOnly) "FB Console/Radar" else "All Console/Radar"
            val summary = if (activeParts.isNotEmpty()) {
                "🟢 $modeLabel (${activeParts.joinToString(" • ")})"
            } else {
                "⚠️ ${errors.firstOrNull() ?: "Console offline"}"
            }
            RangeFetchResult(
                items = sorted,
                error = if (sorted.isEmpty() && errors.isNotEmpty()) errors.joinToString(" | ") else "",
                summaryText = summary
            )
        }
    }

    private suspend fun fetchStexRanges(cleanBase: String, cleanKey: String, tabIndex: Int): RangeFetchResult {
        return when (tabIndex) {
            0 -> {
                val (code, body) = executeGet("$cleanBase/console", cleanKey, NumberApiProvider.STEX)
                parseConsoleResponse(code, body, fbOnly = false)
            }
            1 -> {
                val (code, body) = executeGet("$cleanBase/liveaccess", cleanKey, NumberApiProvider.STEX)
                parseLiveAccessResponse(code, body, fbOnly = false)
            }
            else -> {
                coroutineScope {
                    val consoleDeferred = async {
                        try {
                            val (c, b) = executeGet("$cleanBase/console", cleanKey, NumberApiProvider.STEX)
                            parseConsoleResponse(c, b, fbOnly = true)
                        } catch (_: Exception) {
                            RangeFetchResult(error = "Network error")
                        }
                    }
                    val liveDeferred = async {
                        try {
                            val (c, b) = executeGet("$cleanBase/liveaccess", cleanKey, NumberApiProvider.STEX)
                            parseLiveAccessResponse(c, b, fbOnly = true)
                        } catch (_: Exception) {
                            RangeFetchResult(error = "Network error")
                        }
                    }
                    mergeFbResults(consoleDeferred.await(), liveDeferred.await(), "🟢 FB Active")
                }
            }
        }
    }

    private suspend fun fetchMkRanges(cleanBase: String, cleanKey: String, tabIndex: Int): RangeFetchResult {
        return when (tabIndex) {
            0 -> {
                val (code, body) = executeGet("$cleanBase/radar?limit=200", cleanKey, NumberApiProvider.MK_NETWORK)
                parseMkRadarResponse(code, body, fbOnly = false)
            }
            1 -> {
                val (code, body) = executeGet("$cleanBase/access_list?limit=200", cleanKey, NumberApiProvider.MK_NETWORK)
                parseMkAccessListResponse(code, body, fbOnly = false)
            }
            else -> {
                coroutineScope {
                    val radarDeferred = async {
                        try {
                            val (c, b) = executeGet("$cleanBase/radar?limit=200", cleanKey, NumberApiProvider.MK_NETWORK)
                            parseMkRadarResponse(c, b, fbOnly = true)
                        } catch (_: Exception) {
                            RangeFetchResult(error = "Network error")
                        }
                    }
                    val accessDeferred = async {
                        try {
                            val (c, b) = executeGet("$cleanBase/access_list?limit=200", cleanKey, NumberApiProvider.MK_NETWORK)
                            parseMkAccessListResponse(c, b, fbOnly = true)
                        } catch (_: Exception) {
                            RangeFetchResult(error = "Network error")
                        }
                    }
                    val rRes = radarDeferred.await()
                    val aRes = accessDeferred.await()
                    mergeFbResults(rRes, aRes, "🟢 MK FB Radar")
                }
            }
        }
    }

    private suspend fun fetchSlRanges(cleanBase: String, cleanKey: String, tabIndex: Int): RangeFetchResult {
        return when (tabIndex) {
            0 -> {
                val (code, body) = executeGet("$cleanBase/live-console?limit=100", cleanKey, NumberApiProvider.SL_VIRTUAL)
                parseSlLiveConsoleResponse(code, body, fbOnly = false)
            }
            1 -> {
                val (code, body) = executeGet("$cleanBase/available-countries?service=any", cleanKey, NumberApiProvider.SL_VIRTUAL)
                parseSlAvailableCountriesResponse(code, body, fbOnly = false)
            }
            else -> {
                coroutineScope {
                    val consoleDeferred = async {
                        try {
                            val (c, b) = executeGet("$cleanBase/live-console?limit=100", cleanKey, NumberApiProvider.SL_VIRTUAL)
                            parseSlLiveConsoleResponse(c, b, fbOnly = true)
                        } catch (_: Exception) {
                            RangeFetchResult(error = "Network error")
                        }
                    }
                    val servicesDeferred = async {
                        try {
                            val (c, b) = executeGet("$cleanBase/available-services?service=any", cleanKey, NumberApiProvider.SL_VIRTUAL)
                            parseSlAvailableServicesResponse(c, b, fbOnly = true)
                        } catch (_: Exception) {
                            RangeFetchResult(error = "Network error")
                        }
                    }
                    val cRes = consoleDeferred.await()
                    val sRes = servicesDeferred.await()
                    if (cRes.items.isNotEmpty() || sRes.items.isNotEmpty()) {
                        mergeFbResults(cRes, sRes, "🟢 SL FB Live")
                    } else {
                        if (cRes.error.isNotEmpty()) cRes else sRes
                    }
                }
            }
        }
    }

    private suspend fun fetchArzenRanges(cleanBase: String, cleanKey: String, tabIndex: Int): RangeFetchResult {
        return when (tabIndex) {
            0 -> {
                val (code, body) = executeGet("$cleanBase/console?limit=150", cleanKey, NumberApiProvider.ARZEN_SMS)
                parseArzenConsoleResponse(code, body, fbOnly = false)
            }
            1 -> {
                val (code, body) = executeGet("$cleanBase/ranges?per_page=100", cleanKey, NumberApiProvider.ARZEN_SMS)
                parseArzenRangesResponse(code, body, fbOnly = false)
            }
            else -> {
                coroutineScope {
                    val consoleDeferred = async {
                        try {
                            val (c, b) = executeGet("$cleanBase/console?service=Facebook&limit=150", cleanKey, NumberApiProvider.ARZEN_SMS)
                            parseArzenConsoleResponse(c, b, fbOnly = true)
                        } catch (_: Exception) {
                            RangeFetchResult(error = "Network error")
                        }
                    }
                    val rangesDeferred = async {
                        try {
                            val (c, b) = executeGet("$cleanBase/ranges?service=Facebook&per_page=100", cleanKey, NumberApiProvider.ARZEN_SMS)
                            parseArzenRangesResponse(c, b, fbOnly = true)
                        } catch (_: Exception) {
                            RangeFetchResult(error = "Network error")
                        }
                    }
                    val cRes = consoleDeferred.await()
                    val rRes = rangesDeferred.await()
                    if (cRes.items.isNotEmpty() || rRes.items.isNotEmpty()) {
                        mergeFbResults(cRes, rRes, "🟢 Arzen FB Live")
                    } else {
                        if (cRes.error.isNotEmpty()) cRes else rRes
                    }
                }
            }
        }
    }

    private fun mergeFbResults(
        primary: RangeFetchResult,
        secondary: RangeFetchResult,
        prefix: String
    ): RangeFetchResult {
        if (primary.error.isNotEmpty() && secondary.error.isNotEmpty()) {
            return RangeFetchResult(error = primary.error)
        }
        val merged = LinkedHashMap<String, TerminalRangeItem>()
        for (item in primary.items) {
            merged[item.rid] = item
        }
        for (item in secondary.items) {
            val existing = merged[item.rid]
            if (existing == null) {
                merged[item.rid] = item
            } else {
                val combinedTag = listOf(existing.tag, item.tag)
                    .flatMap { it.split(" • ") }
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .distinct()
                    .take(2)
                    .joinToString(" • ")
                val bestApp = if (existing.appName.isNotEmpty() && existing.appName != "Facebook") existing.appName else item.appName
                val bestOtp = if (existing.otpType.isNotEmpty() && existing.otpType != "Forget") existing.otpType else item.otpType
                val bestLang = if (existing.language.isNotEmpty() && existing.language != "English") existing.language else item.language
                merged[item.rid] = existing.copy(
                    lastAt = maxOf(existing.lastAt, item.lastAt),
                    rate = if (existing.rate > 0.0) existing.rate else item.rate,
                    highTraffic = existing.highTraffic || item.highTraffic,
                    tag = combinedTag,
                    appName = bestApp,
                    otpType = bestOtp,
                    language = bestLang,
                    messagePreview = existing.messagePreview.ifEmpty { item.messagePreview }
                )
            }
        }
        val sorted = merged.values.sortedWith(
            compareByDescending<TerminalRangeItem> { it.hits }
                .thenByDescending { it.lastAt }
        )
        return RangeFetchResult(
            items = sorted,
            summaryText = "$prefix: ${sorted.size} ranges"
        )
    }

    internal fun parseAllocateResponse(httpCode: Int, bodyText: String): NumberAllocResult {
        if (!bodyText.trimStart().startsWith("{")) {
            return NumberAllocResult.Error(apiFailText(httpCode, bodyText))
        }
        return try {
            val numJson = JSONObject(bodyText)
            val meta = numJson.optJSONObject("meta")
            val metaCode = meta?.optInt("code", if (httpCode in 200..299) 200 else httpCode)
                ?: if (httpCode in 200..299) 200 else httpCode
            val metaStatus = meta?.optString("status", "")?.trim() ?: ""
            val msg = numJson.optString("message", "").trim()

            if (metaCode == 2946 || metaStatus.equals("not_found", ignoreCase = true)) {
                return NumberAllocResult.OutOfStock(msg.ifEmpty { "Out of Stock" })
            }

            if (httpCode in 200..299 && metaCode == 200 &&
                (metaStatus.equals("ok", ignoreCase = true) || metaStatus.isEmpty())
            ) {
                val data = numJson.optJSONObject("data")
                val noPlus = data?.optString("no_plus_number", "")?.trim() ?: ""
                val fullNum = data?.optString("full_number", "")?.trim()?.removePrefix("+") ?: ""
                val nationalNum = data?.optString("national_number", "")?.trim() ?: ""
                val finalNumber = noPlus.ifEmpty { fullNum }.ifEmpty { nationalNum }
                if (finalNumber.isEmpty()) {
                    NumberAllocResult.Error("Empty Number")
                } else {
                    NumberAllocResult.Success(finalNumber, requestId = 0L)
                }
            } else if (httpCode == 401 || httpCode == 403 || metaCode == 401 || metaCode == 403) {
                NumberAllocResult.Error(apiFailText(if (metaCode in 400..499) metaCode else httpCode, bodyText))
            } else {
                NumberAllocResult.Error(msg.ifEmpty { apiFailText(httpCode, bodyText) })
            }
        } catch (_: Exception) {
            NumberAllocResult.Error(apiFailText(httpCode, bodyText))
        }
    }

    internal fun parseMkAllocateResponse(httpCode: Int, bodyText: String): NumberAllocResult {
        if (httpCode == 404) {
            val msg = try {
                JSONObject(bodyText).optString("message", "").trim()
            } catch (_: Exception) {
                ""
            }
            return NumberAllocResult.OutOfStock(msg.ifEmpty { "No number available" })
        }
        if (!bodyText.trimStart().startsWith("{")) {
            return NumberAllocResult.Error(apiFailText(httpCode, bodyText))
        }
        return try {
            val root = JSONObject(bodyText)
            val meta = root.optJSONObject("meta")
            val metaCode = meta?.optInt("code", if (httpCode in 200..299) 200 else httpCode)
                ?: if (httpCode in 200..299) 200 else httpCode
            val metaStatus = meta?.optString("status", "")?.trim() ?: ""
            val msg = root.optString("message", "").trim()

            if (metaCode == 404 || metaStatus.equals("not_found", ignoreCase = true)) {
                return NumberAllocResult.OutOfStock(msg.ifEmpty { "No number available" })
            }

            if (httpCode in 200..299 && metaCode == 200 &&
                (metaStatus.equals("success", true) || metaStatus.equals("ok", true) || metaStatus.isEmpty())
            ) {
                val data = root.optJSONObject("data")
                if (data == null) {
                    return NumberAllocResult.OutOfStock(msg.ifEmpty { "No number available" })
                }
                val reqId = data.optLong("request_id", 0L)
                val fullNum = data.optString("full_number", "").trim().removePrefix("+")
                val plusNum = data.optString("number", "").trim().removePrefix("+")
                val finalNumber = fullNum.ifEmpty { plusNum }
                if (finalNumber.isEmpty()) {
                    NumberAllocResult.Error("Empty Number")
                } else {
                    NumberAllocResult.Success(number = finalNumber, requestId = reqId)
                }
            } else {
                NumberAllocResult.Error(msg.ifEmpty { apiFailText(httpCode, bodyText) })
            }
        } catch (_: Exception) {
            NumberAllocResult.Error(apiFailText(httpCode, bodyText))
        }
    }

    internal fun parseSlRentResponse(httpCode: Int, bodyText: String): NumberAllocResult {
        if (httpCode == 404) {
            val msg = try {
                JSONObject(bodyText).optString("message", "").trim()
            } catch (_: Exception) {
                ""
            }
            return NumberAllocResult.OutOfStock(msg.ifEmpty { "No number available" })
        }
        if (!bodyText.trimStart().startsWith("{")) {
            return NumberAllocResult.Error(apiFailText(httpCode, bodyText))
        }
        return try {
            val root = JSONObject(bodyText)
            val status = root.optString("status", "").trim().lowercase()
            val msg = root.optString("message", "").trim()
            val lowerMsg = msg.lowercase()
            if (status == "not_found" || lowerMsg.contains("out of stock") || lowerMsg.contains("no number") || lowerMsg.contains("not available")) {
                return NumberAllocResult.OutOfStock(msg.ifEmpty { "Out of Stock" })
            }
            if (httpCode in 200..299 && status == "success") {
                val data = root.optJSONObject("data")
                    ?: return NumberAllocResult.OutOfStock(msg.ifEmpty { "No number available" })
                val rentalId = data.optString("rentalId", "").trim()
                val phone = data.optString("phoneNumber", "").trim().removePrefix("+")
                if (phone.isEmpty()) {
                    NumberAllocResult.Error("Empty Number")
                } else {
                    NumberAllocResult.Success(number = phone, rentalId = rentalId)
                }
            } else {
                NumberAllocResult.Error(msg.ifEmpty { apiFailText(httpCode, bodyText) })
            }
        } catch (_: Exception) {
            NumberAllocResult.Error(apiFailText(httpCode, bodyText))
        }
    }

    internal fun parseArzenAllocateResponse(httpCode: Int, bodyText: String): NumberAllocResult {
        if (!bodyText.trimStart().startsWith("{")) {
            return NumberAllocResult.Error(apiFailText(httpCode, bodyText))
        }
        return try {
            val root = JSONObject(bodyText)
            val ok = root.optBoolean("ok", false)
            if (!ok) {
                val errObj = root.optJSONObject("error")
                val errCode = errObj?.optString("code", "")?.trim()?.lowercase() ?: ""
                val errAlias = errObj?.optString("alias", "")?.trim()?.lowercase() ?: ""
                val errMsg = errObj?.optString("message", "")?.trim()
                    .orEmpty()
                    .ifEmpty { apiFailText(httpCode, bodyText) }
                return if (errCode == "out_of_stock" || errCode == "no_stock" || errAlias == "no_stock" || httpCode == 404) {
                    NumberAllocResult.OutOfStock(errMsg)
                } else {
                    NumberAllocResult.Error(errMsg)
                }
            }
            val data = root.optJSONObject("data")
                ?: return NumberAllocResult.OutOfStock("No numbers available")
            val numberId = data.optLong("id", 0L)
            val noPlus = data.optString("no_plus_number", "").trim()
            val fullNum = data.optString("full_number", "").trim().removePrefix("+")
            val rawNum = data.optString("number", "").trim().removePrefix("+")
            val finalNumber = noPlus.ifEmpty { fullNum }.ifEmpty { rawNum }
            if (finalNumber.isEmpty()) {
                NumberAllocResult.Error("Empty Number")
            } else {
                NumberAllocResult.Success(number = finalNumber, requestId = numberId)
            }
        } catch (_: Exception) {
            NumberAllocResult.Error(apiFailText(httpCode, bodyText))
        }
    }

    suspend fun allocateNumber(
        baseUrl: String,
        apiKey: String,
        targetRid: String,
        provider: NumberApiProvider = NumberApiProvider.STEX,
        countryCode: String = "",
        batchTag: String = "",
        service: String = "ANY (All Services)"
    ): NumberAllocResult = withContext(Dispatchers.IO) {
        val cleanBase = baseUrl.trimEnd('/')
        val cleanKey = apiKey.trim()
        val normalizedTargetRid = targetRid.trim()
            .replace(Regex("^(RCHUB-|RC-)", RegexOption.IGNORE_CASE), "")
            .trim()
        if (cleanBase.isEmpty()) return@withContext NumberAllocResult.Error("API Base URL not set")
        if (cleanKey.isEmpty()) return@withContext NumberAllocResult.Error("API Key not set")

        try {
            when (provider) {
                NumberApiProvider.STEX -> {
                    val (code, body) = executePostJson(
                        url = "$cleanBase/getnum",
                        apiKey = cleanKey,
                        provider = NumberApiProvider.STEX,
                        payload = JSONObject().put("rid", normalizedTargetRid)
                    )
                    parseAllocateResponse(code, body)
                }
                NumberApiProvider.MK_NETWORK -> {
                    val (code, body) = executePostJson(
                        url = "$cleanBase/getnum/number",
                        apiKey = cleanKey,
                        provider = NumberApiProvider.MK_NETWORK,
                        payload = JSONObject().put("range", normalizedTargetRid)
                    )
                    parseMkAllocateResponse(code, body)
                }
                NumberApiProvider.SL_VIRTUAL -> {
                    val payload = JSONObject()
                        .put("service", service.ifEmpty { "ANY (All Services)" })
                    val cleanTarget = normalizedTargetRid
                    val isNumericPrefix = cleanTarget.isNotEmpty() && cleanTarget.all { it.isDigit() }
                    val resolvedIso = countryCode.trim().uppercase()
                        .ifEmpty { CountryDialCodeHelper.detectFromPhoneNumber(cleanTarget)?.isoCode ?: "" }
                    if (isNumericPrefix) {
                        payload.put("rangePrefix", cleanTarget)
                        if (resolvedIso.isNotEmpty()) payload.put("countryCode", resolvedIso)
                        if (batchTag.isNotBlank()) payload.put("tag", batchTag.trim())
                    } else if (cleanTarget.isNotEmpty()) {
                        payload.put("tag", cleanTarget)
                        if (resolvedIso.isNotEmpty()) payload.put("countryCode", resolvedIso)
                    }
                    val (code, body) = executePostJson(
                        url = "$cleanBase/rent",
                        apiKey = cleanKey,
                        provider = NumberApiProvider.SL_VIRTUAL,
                        payload = payload
                    )
                    parseSlRentResponse(code, body)
                }
                NumberApiProvider.ARZEN_SMS -> {
                    val cleanTarget = normalizedTargetRid
                    val digitsOnly = cleanTarget.replace(Regex("X+$", RegexOption.IGNORE_CASE), "").trim()
                    val isNumericRange = digitsOnly.isNotEmpty() && digitsOnly.all { it.isDigit() }
                    val payload = JSONObject()
                        .put("service", "Facebook")
                        .put("remove_plus", true)
                    if (isNumericRange) {
                        val formattedRange = if (cleanTarget.endsWith("X", ignoreCase = true)) {
                            cleanTarget
                        } else {
                            "${digitsOnly}XXX"
                        }
                        payload.put("range", formattedRange)
                    } else if (cleanTarget.isNotEmpty()) {
                        payload.put("country", cleanTarget)
                    }
                    val (code, body) = executePostJson(
                        url = "$cleanBase/numbers",
                        apiKey = cleanKey,
                        provider = NumberApiProvider.ARZEN_SMS,
                        payload = payload
                    )
                    parseArzenAllocateResponse(code, body)
                }
            }
        } catch (_: Exception) {
            NumberAllocResult.Error("Network Error")
        }
    }

    suspend fun cancelSlRental(
        baseUrl: String,
        apiKey: String,
        rentalId: String
    ): Boolean = withContext(Dispatchers.IO) {
        val cleanBase = baseUrl.trimEnd('/')
        val cleanKey = apiKey.trim()
        val cleanId = rentalId.trim()
        if (cleanBase.isEmpty() || cleanKey.isEmpty() || cleanId.isEmpty()) return@withContext false
        try {
            val (code, _) = executePostJson(
                url = "$cleanBase/cancel/$cleanId",
                apiKey = cleanKey,
                provider = NumberApiProvider.SL_VIRTUAL,
                payload = JSONObject()
            )
            code in 200..299
        } catch (_: Exception) {
            false
        }
    }

    suspend fun cancelArzenNumber(
        baseUrl: String,
        apiKey: String,
        numberId: Long
    ): Boolean = withContext(Dispatchers.IO) {
        val cleanBase = baseUrl.trimEnd('/')
        val cleanKey = apiKey.trim()
        if (cleanBase.isEmpty() || cleanKey.isEmpty() || numberId <= 0L) return@withContext false
        try {
            val (code, _) = executePostJson(
                url = "$cleanBase/numbers/$numberId/cancel",
                apiKey = cleanKey,
                provider = NumberApiProvider.ARZEN_SMS,
                payload = JSONObject()
            )
            code in 200..299
        } catch (_: Exception) {
            false
        }
    }

    private data class MatchedOtpCandidate(
        val otpId: String,
        val otpCode: String,
        val message: String,
        val timeMs: Long
    )

    internal fun parseSuccessOtpResponse(
        httpCode: Int,
        bodyText: String,
        cleanTarget: String,
        excludedOtpIds: Set<String> = emptySet(),
        minAcceptedTimeMs: Long = 0L
    ): OtpPollStep {
        if (httpCode == 401 || httpCode == 403) {
            return OtpPollStep.FatalError(apiFailText(httpCode, bodyText))
        }
        if (httpCode == 429 || httpCode == 503) {
            return OtpPollStep.RetryDelay
        }
        if (httpCode !in 200..299 || !bodyText.trimStart().startsWith("{")) {
            return OtpPollStep.RetryDelay
        }
        return try {
            val json = JSONObject(bodyText)
            val meta = json.optJSONObject("meta")
            val metaCode = meta?.optInt("code", 200) ?: 200
            val metaStatus = meta?.optString("status", "")?.trim() ?: ""

            if (metaCode == 401 || metaCode == 403) {
                return OtpPollStep.FatalError(apiFailText(metaCode, bodyText))
            }
            if (metaCode != 200 && !metaStatus.equals("ok", ignoreCase = true)) {
                return OtpPollStep.Waiting
            }

            val targetDigits = cleanTarget.replace(Regex("[^0-9]"), "")
            if (targetDigits.isEmpty()) return OtpPollStep.Waiting

            val data = json.optJSONObject("data") ?: return OtpPollStep.Waiting
            val otpsArr = data.optJSONArray("otps") ?: return OtpPollStep.Waiting

            val candidates = mutableListOf<MatchedOtpCandidate>()
            for (i in 0 until otpsArr.length()) {
                val item = otpsArr.optJSONObject(i) ?: continue
                val entryDigits = item.optString("number", "").replace(Regex("[^0-9]"), "")
                if (entryDigits.isEmpty() || entryDigits != targetDigits) continue

                val timeMs = normalizeTimeMs(item.optLong("time", 0L))
                if (minAcceptedTimeMs > 0L && timeMs in 1_000_000_000_000L until minAcceptedTimeMs) {
                    continue
                }
                val otpId = item.optString("otp_id", "").trim().ifEmpty { "${entryDigits}${timeMs}" }
                if (excludedOtpIds.contains(otpId)) continue

                val msg = item.optString("message", "").trim()
                val explicitOtp = item.optString("otp", "").trim()
                val code = explicitOtp.ifEmpty { TotpHelper.extractCode(msg) }
                if (code.isNotEmpty()) {
                    candidates.add(
                        MatchedOtpCandidate(
                            otpId = otpId,
                            otpCode = code,
                            message = msg.ifEmpty { "OTP: $code" },
                            timeMs = if (timeMs > 0L) timeMs else System.currentTimeMillis()
                        )
                    )
                }
            }

            val newest = candidates.maxByOrNull { it.timeMs }
            if (newest != null) {
                OtpPollStep.Received(
                    otp = newest.otpCode,
                    message = newest.message,
                    timeMs = newest.timeMs,
                    otpId = newest.otpId
                )
            } else {
                OtpPollStep.Waiting
            }
        } catch (_: Exception) {
            OtpPollStep.RetryDelay
        }
    }

    internal fun parseMkCheckStatusResponse(
        httpCode: Int,
        bodyText: String,
        targetRequestId: Long,
        excludedOtpIds: Set<String> = emptySet()
    ): OtpPollStep {
        if (httpCode == 401 || httpCode == 403) {
            return OtpPollStep.FatalError(apiFailText(httpCode, bodyText))
        }
        if (httpCode == 429 || httpCode == 500 || httpCode == 503) {
            return OtpPollStep.RetryDelay
        }
        if (httpCode !in 200..299 || !bodyText.trimStart().startsWith("{")) {
            return OtpPollStep.RetryDelay
        }
        return try {
            val root = JSONObject(bodyText)
            val meta = root.optJSONObject("meta")
            val metaCode = meta?.optInt("code", 200) ?: 200
            if (metaCode == 401 || metaCode == 403) {
                return OtpPollStep.FatalError(apiFailText(metaCode, bodyText))
            }
            val data = root.optJSONObject("data") ?: return OtpPollStep.RetryDelay
            val results = data.optJSONArray("results") ?: return OtpPollStep.Waiting
            if (results.length() == 0) return OtpPollStep.Waiting

            var matchedObj: JSONObject? = null
            for (i in 0 until results.length()) {
                val obj = results.optJSONObject(i) ?: continue
                if (targetRequestId <= 0L || obj.optLong("request_id", -1L) == targetRequestId) {
                    matchedObj = obj
                    break
                }
            }
            val resultObj = matchedObj ?: results.optJSONObject(0) ?: return OtpPollStep.Waiting
            val status = resultObj.optString("status", "").trim().lowercase()

            when (status) {
                "pending" -> OtpPollStep.Waiting
                "expired" -> OtpPollStep.Expired("Number expired")
                "not_found" -> OtpPollStep.Expired("Request not found")
                "success", "multiple" -> {
                    val messagesArr = resultObj.optJSONArray("messages")
                    if (messagesArr != null && messagesArr.length() > 0) {
                        var bestSeq = -1
                        var bestStep: OtpPollStep.Received? = null
                        for (m in 0 until messagesArr.length()) {
                            val msgObj = messagesArr.optJSONObject(m) ?: continue
                            val smsId = msgObj.optString("sms_id", "").trim()
                            val seq = msgObj.optInt("seq", m + 1)
                            val fullSms = msgObj.optString("full_sms", "").trim()
                            val otpCode = msgObj.optString("otp_code", "").trim()
                                .ifEmpty { TotpHelper.extractCode(fullSms) }
                            val uniqueId = smsId.ifEmpty { "mk_${targetRequestId}_${seq}_${otpCode}" }
                            if (otpCode.isNotEmpty() && !excludedOtpIds.contains(uniqueId) && seq >= bestSeq) {
                                val timeMs = parseTimestampMs(msgObj, "received_at_iso", "received_at")
                                    .let { if (it > 0L) it else System.currentTimeMillis() }
                                bestSeq = seq
                                bestStep = OtpPollStep.Received(
                                    otp = otpCode,
                                    message = fullSms.ifEmpty { "OTP: $otpCode" },
                                    timeMs = timeMs,
                                    otpId = uniqueId
                                )
                            }
                        }
                        return bestStep ?: OtpPollStep.Waiting
                    }

                    val topFullSms = resultObj.optString("full_sms", "").trim()
                    val topOtp = resultObj.optString("otp_code", "").trim()
                        .ifEmpty { TotpHelper.extractCode(topFullSms) }
                    if (topOtp.isNotEmpty()) {
                        val fallbackId = "mk_${targetRequestId}_${topOtp}"
                        if (!excludedOtpIds.contains(fallbackId)) {
                            return OtpPollStep.Received(
                                otp = topOtp,
                                message = topFullSms.ifEmpty { "OTP: $topOtp" },
                                timeMs = System.currentTimeMillis(),
                                otpId = fallbackId
                            )
                        }
                    }
                    OtpPollStep.Waiting
                }
                else -> OtpPollStep.Waiting
            }
        } catch (_: Exception) {
            OtpPollStep.RetryDelay
        }
    }

    internal fun parseSlCheckOtpResponse(
        httpCode: Int,
        bodyText: String,
        targetRentalId: String,
        excludedOtpIds: Set<String> = emptySet()
    ): OtpPollStep {
        if (httpCode == 401 || httpCode == 403) {
            return OtpPollStep.FatalError(apiFailText(httpCode, bodyText))
        }
        if (httpCode == 404) {
            return OtpPollStep.Expired("Rental not found")
        }
        if (httpCode == 429 || httpCode == 500 || httpCode == 503) {
            return OtpPollStep.RetryDelay
        }
        if (httpCode !in 200..299 || !bodyText.trimStart().startsWith("{")) {
            return OtpPollStep.RetryDelay
        }
        return try {
            val root = JSONObject(bodyText)
            val data = root.optJSONObject("data") ?: return OtpPollStep.Waiting
            val status = data.optString("status", "").trim().uppercase()

            val messagesArr = data.optJSONArray("messages")
            if (messagesArr != null && messagesArr.length() > 0) {
                var bestTime = -1L
                var bestStep: OtpPollStep.Received? = null
                for (i in 0 until messagesArr.length()) {
                    val msgObj = messagesArr.optJSONObject(i) ?: continue
                    val msgId = msgObj.optString("id", "").trim()
                    val fullSms = msgObj.optString("fullSms", "").trim()
                    val otpCode = msgObj.optString("otpCode", "").trim()
                        .ifEmpty { TotpHelper.extractCode(fullSms) }
                    val uniqueId = msgId.ifEmpty { "sl_${targetRentalId}_${i}_${otpCode}" }
                    if (otpCode.isNotEmpty() && !excludedOtpIds.contains(uniqueId)) {
                        val timeMs = parseTimestampMs(msgObj, "receivedAt", "received_at")
                            .let { if (it > 0L) it else System.currentTimeMillis() }
                        if (timeMs >= bestTime) {
                            bestTime = timeMs
                            bestStep = OtpPollStep.Received(
                                otp = otpCode,
                                message = fullSms.ifEmpty { "OTP: $otpCode" },
                                timeMs = timeMs,
                                otpId = uniqueId
                            )
                        }
                    }
                }
                return bestStep ?: when (status) {
                    "EXPIRED", "CANCELLED", "CANCELED", "TIMEOUT", "NOT_FOUND" ->
                        OtpPollStep.Expired("Rental $status")
                    else -> OtpPollStep.Waiting
                }
            }

            if (status == "EXPIRED" || status == "CANCELLED" || status == "CANCELED" || status == "TIMEOUT" || status == "NOT_FOUND") {
                return OtpPollStep.Expired("Rental $status")
            }

            val topFullSms = data.optString("fullSms", "").trim()
            val topOtp = data.optString("otpCode", "").trim()
                .ifEmpty { TotpHelper.extractCode(topFullSms) }
            if (topOtp.isNotEmpty() && (status == "RECEIVED" || status == "SUCCESS" || status == "MULTIPLE" || status == "COMPLETED")) {
                val timeMs = parseTimestampMs(data, "receivedAt", "received_at")
                    .let { if (it > 0L) it else System.currentTimeMillis() }
                val uniqueId = "sl_${targetRentalId}_${topOtp}"
                if (!excludedOtpIds.contains(uniqueId)) {
                    return OtpPollStep.Received(
                        otp = topOtp,
                        message = topFullSms.ifEmpty { "OTP: $topOtp" },
                        timeMs = timeMs,
                        otpId = uniqueId
                    )
                }
            }
            OtpPollStep.Waiting
        } catch (_: Exception) {
            OtpPollStep.RetryDelay
        }
    }

    internal fun parseSlOtpMonitorResponse(
        httpCode: Int,
        bodyText: String,
        cleanTarget: String,
        excludedOtpIds: Set<String> = emptySet(),
        minAcceptedTimeMs: Long = 0L
    ): OtpPollStep {
        if (httpCode == 401 || httpCode == 403) {
            return OtpPollStep.FatalError(apiFailText(httpCode, bodyText))
        }
        if (httpCode == 429 || httpCode == 500 || httpCode == 503) {
            return OtpPollStep.RetryDelay
        }
        if (httpCode !in 200..299 || !bodyText.trimStart().startsWith("{")) {
            return OtpPollStep.RetryDelay
        }
        return try {
            val root = JSONObject(bodyText)
            val arr = root.optJSONArray("data") ?: return OtpPollStep.Waiting
            val targetDigits = cleanTarget.replace(Regex("[^0-9]"), "")
            var newest: OtpPollStep.Received? = null
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val numDigits = obj.optString("phoneNumber", "").replace(Regex("[^0-9]"), "")
                if (targetDigits.isNotEmpty() && numDigits != targetDigits) continue
                val timeMs = parseTimestampMs(obj, "receivedAt", "received_at")
                    .let { if (it > 0L) it else System.currentTimeMillis() }
                if (minAcceptedTimeMs > 0L && timeMs in 1_000_000_000_000L until minAcceptedTimeMs) continue
                val fullSms = obj.optString("fullSms", "").trim()
                val otpCode = obj.optString("otpCode", "").trim()
                    .ifEmpty { TotpHelper.extractCode(fullSms) }
                if (otpCode.isEmpty()) continue
                val rid = obj.optString("rentalId", "").trim().ifEmpty { numDigits }
                val uniqueId = "slm_${rid}_${timeMs}_${otpCode}"
                if (excludedOtpIds.contains(uniqueId)) continue
                if (newest == null || timeMs >= newest.timeMs) {
                    newest = OtpPollStep.Received(
                        otp = otpCode,
                        message = fullSms.ifEmpty { "OTP: $otpCode" },
                        timeMs = timeMs,
                        otpId = uniqueId
                    )
                }
            }
            newest ?: OtpPollStep.Waiting
        } catch (_: Exception) {
            OtpPollStep.RetryDelay
        }
    }

    internal fun parseArzenCheckOtpResponse(
        httpCode: Int,
        bodyText: String,
        targetNumberId: Long,
        excludedOtpIds: Set<String> = emptySet()
    ): OtpPollStep {
        if (httpCode == 401 || httpCode == 403) {
            return OtpPollStep.FatalError(apiFailText(httpCode, bodyText))
        }
        if (httpCode == 404) {
            return OtpPollStep.Expired("Number not found")
        }
        if (httpCode == 429 || httpCode == 502 || httpCode == 503) {
            return OtpPollStep.RetryDelay
        }
        if (httpCode !in 200..299 || !bodyText.trimStart().startsWith("{")) {
            return OtpPollStep.RetryDelay
        }
        return try {
            val root = JSONObject(bodyText)
            if (!root.optBoolean("ok", false)) {
                val errObj = root.optJSONObject("error")
                val code = errObj?.optString("code", "")?.trim()?.lowercase() ?: ""
                return when (code) {
                    "unauthorized", "banned", "forbidden" -> OtpPollStep.FatalError(apiFailText(httpCode, bodyText))
                    "out_of_stock", "not_found" -> OtpPollStep.Expired("Number not found")
                    else -> OtpPollStep.RetryDelay
                }
            }
            val data = root.optJSONObject("data") ?: return OtpPollStep.Waiting
            val status = data.optString("status", "").trim().lowercase()

            val messagesArr = data.optJSONArray("messages")
            if (messagesArr != null && messagesArr.length() > 0) {
                var bestId = -1L
                var bestStep: OtpPollStep.Received? = null
                for (i in 0 until messagesArr.length()) {
                    val msgObj = messagesArr.optJSONObject(i) ?: continue
                    val msgIdNum = msgObj.optLong("id", (i + 1).toLong())
                    val msgIdStr = msgObj.optString("id", "").trim()
                    val fullSms = msgObj.optString("message", "").trim()
                    val otpCode = msgObj.optString("otp", "").trim()
                        .ifEmpty { TotpHelper.extractCode(fullSms) }
                    val uniqueId = if (msgIdStr.isNotEmpty() && msgIdStr != "0") {
                        "azm_$msgIdStr"
                    } else {
                        "az_${targetNumberId}_${i}_${otpCode}"
                    }
                    if (otpCode.isNotEmpty() && !excludedOtpIds.contains(uniqueId) && msgIdNum >= bestId) {
                        val timeMs = parseTimestampMs(msgObj, "ts", "time")
                            .let { if (it > 0L) it else System.currentTimeMillis() }
                        bestId = msgIdNum
                        bestStep = OtpPollStep.Received(
                            otp = otpCode,
                            message = fullSms.ifEmpty { "OTP: $otpCode" },
                            timeMs = timeMs,
                            otpId = uniqueId
                        )
                    }
                }
                return bestStep ?: when (status) {
                    "expired", "cancelled", "canceled", "failed" ->
                        OtpPollStep.Expired("Number $status")
                    else -> OtpPollStep.Waiting
                }
            }

            if (status == "expired" || status == "cancelled" || status == "canceled" || status == "failed") {
                return OtpPollStep.Expired("Number $status")
            }

            val topFullSms = data.optString("message", "").trim()
            val topOtp = data.optString("otp", "").trim()
                .ifEmpty { TotpHelper.extractCode(topFullSms) }
            if (topOtp.isNotEmpty() && (status == "success" || status == "received" || status.isEmpty())) {
                val timeMs = parseTimestampMs(data, "completed_at", "ts")
                    .let { if (it > 0L) it else System.currentTimeMillis() }
                val uniqueId = "az_${targetNumberId}_${topOtp}"
                if (!excludedOtpIds.contains(uniqueId)) {
                    return OtpPollStep.Received(
                        otp = topOtp,
                        message = topFullSms.ifEmpty { "OTP: $topOtp" },
                        timeMs = timeMs,
                        otpId = uniqueId
                    )
                }
            }
            OtpPollStep.Waiting
        } catch (_: Exception) {
            OtpPollStep.RetryDelay
        }
    }

    internal fun parseArzenOtpsFallbackResponse(
        httpCode: Int,
        bodyText: String,
        cleanTarget: String,
        excludedOtpIds: Set<String> = emptySet(),
        minAcceptedTimeMs: Long = 0L
    ): OtpPollStep {
        if (httpCode == 401 || httpCode == 403) {
            return OtpPollStep.FatalError(apiFailText(httpCode, bodyText))
        }
        if (httpCode == 429 || httpCode == 502 || httpCode == 503) {
            return OtpPollStep.RetryDelay
        }
        if (httpCode !in 200..299 || !bodyText.trimStart().startsWith("{")) {
            return OtpPollStep.RetryDelay
        }
        return try {
            val root = JSONObject(bodyText)
            if (!root.optBoolean("ok", false)) return OtpPollStep.RetryDelay
            val arr = root.optJSONArray("data") ?: return OtpPollStep.Waiting
            val targetDigits = cleanTarget.replace(Regex("[^0-9]"), "")
            var newest: OtpPollStep.Received? = null
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val numDigits = obj.optString("number", "")
                    .ifEmpty { obj.optString("full_number", "") }
                    .replace(Regex("[^0-9]"), "")
                if (targetDigits.isNotEmpty() && numDigits != targetDigits) continue
                val timeMs = parseTimestampMs(obj, "ts", "time")
                    .let { if (it > 0L) it else System.currentTimeMillis() }
                if (minAcceptedTimeMs > 0L && timeMs in 1_000_000_000_000L until minAcceptedTimeMs) continue
                val fullSms = obj.optString("message", "").trim()
                val otpCode = obj.optString("otp", "").trim()
                    .ifEmpty { TotpHelper.extractCode(fullSms) }
                if (otpCode.isEmpty()) continue
                val otpCursorId = obj.optString("otp_id", "").trim()
                val uniqueId = if (otpCursorId.isNotEmpty()) {
                    "azc_$otpCursorId"
                } else {
                    "az_${numDigits}_${timeMs}_${otpCode}"
                }
                if (excludedOtpIds.contains(uniqueId)) continue
                if (newest == null || timeMs >= newest.timeMs) {
                    newest = OtpPollStep.Received(
                        otp = otpCode,
                        message = fullSms.ifEmpty { "OTP: $otpCode" },
                        timeMs = timeMs,
                        otpId = uniqueId
                    )
                }
            }
            newest ?: OtpPollStep.Waiting
        } catch (_: Exception) {
            OtpPollStep.RetryDelay
        }
    }

    fun pollOtpOnce(
        baseUrl: String,
        apiKey: String,
        cleanTarget: String,
        excludedOtpIds: Set<String> = emptySet(),
        minAcceptedTimeMs: Long = 0L,
        provider: NumberApiProvider = NumberApiProvider.STEX,
        requestId: Long = 0L,
        rentalId: String = "",
        onConnCreated: (HttpURLConnection) -> Unit
    ): OtpPollStep {
        val cleanBase = baseUrl.trimEnd('/')
        val cleanKey = apiKey.trim()
        if (cleanBase.isEmpty() || cleanKey.isEmpty()) {
            return OtpPollStep.FatalError("API Key / Base URL missing")
        }

        return when (provider) {
            NumberApiProvider.STEX -> {
                val endpoint = "$cleanBase/success-otp"
                var conn: HttpURLConnection? = null
                try {
                    conn = openApiConnection(endpoint)
                    onConnCreated(conn)
                    conn.requestMethod = "GET"
                    conn.setRequestProperty("mauthapi", cleanKey)
                    conn.setRequestProperty("Accept", "application/json")
                    conn.setRequestProperty("User-Agent", USER_AGENT)
                    conn.connectTimeout = 8000
                    conn.readTimeout = 12000

                    val httpCode = conn.responseCode
                    val bodyText = readResponse(conn)
                    parseSuccessOtpResponse(
                        httpCode = httpCode,
                        bodyText = bodyText,
                        cleanTarget = cleanTarget,
                        excludedOtpIds = excludedOtpIds,
                        minAcceptedTimeMs = minAcceptedTimeMs
                    )
                } catch (_: Exception) {
                    OtpPollStep.RetryDelay
                } finally {
                    try { conn?.disconnect() } catch (_: Exception) {}
                }
            }
            NumberApiProvider.MK_NETWORK -> {
                if (requestId <= 0L) {
                    return OtpPollStep.FatalError("Missing MK request_id")
                }
                try {
                    val payload = JSONObject().put("request_ids", JSONArray().put(requestId))
                    val (httpCode, bodyText) = executePostJson(
                        url = "$cleanBase/check/status",
                        apiKey = cleanKey,
                        provider = NumberApiProvider.MK_NETWORK,
                        payload = payload,
                        onConnCreated = onConnCreated
                    )
                    parseMkCheckStatusResponse(
                        httpCode = httpCode,
                        bodyText = bodyText,
                        targetRequestId = requestId,
                        excludedOtpIds = excludedOtpIds
                    )
                } catch (_: Exception) {
                    OtpPollStep.RetryDelay
                }
            }
            NumberApiProvider.SL_VIRTUAL -> {
                try {
                    val cleanRentalId = rentalId.trim()
                    if (cleanRentalId.isNotEmpty()) {
                        val (httpCode, bodyText) = executeGet(
                            url = "$cleanBase/check-otp/$cleanRentalId",
                            apiKey = cleanKey,
                            provider = NumberApiProvider.SL_VIRTUAL,
                            onConnCreated = onConnCreated
                        )
                        parseSlCheckOtpResponse(
                            httpCode = httpCode,
                            bodyText = bodyText,
                            targetRentalId = cleanRentalId,
                            excludedOtpIds = excludedOtpIds
                        )
                    } else {
                        val (httpCode, bodyText) = executeGet(
                            url = "$cleanBase/otp-monitor?limit=100",
                            apiKey = cleanKey,
                            provider = NumberApiProvider.SL_VIRTUAL,
                            onConnCreated = onConnCreated
                        )
                        parseSlOtpMonitorResponse(
                            httpCode = httpCode,
                            bodyText = bodyText,
                            cleanTarget = cleanTarget,
                            excludedOtpIds = excludedOtpIds,
                            minAcceptedTimeMs = minAcceptedTimeMs
                        )
                    }
                } catch (_: Exception) {
                    OtpPollStep.RetryDelay
                }
            }
            NumberApiProvider.ARZEN_SMS -> {
                try {
                    if (requestId > 0L) {
                        val (httpCode, bodyText) = executeGet(
                            url = "$cleanBase/numbers/$requestId?wait=20",
                            apiKey = cleanKey,
                            provider = NumberApiProvider.ARZEN_SMS,
                            readTimeoutMs = 30000,
                            onConnCreated = onConnCreated
                        )
                        parseArzenCheckOtpResponse(
                            httpCode = httpCode,
                            bodyText = bodyText,
                            targetNumberId = requestId,
                            excludedOtpIds = excludedOtpIds
                        )
                    } else {
                        val (httpCode, bodyText) = executeGet(
                            url = "$cleanBase/otps?limit=50",
                            apiKey = cleanKey,
                            provider = NumberApiProvider.ARZEN_SMS,
                            onConnCreated = onConnCreated
                        )
                        parseArzenOtpsFallbackResponse(
                            httpCode = httpCode,
                            bodyText = bodyText,
                            cleanTarget = cleanTarget,
                            excludedOtpIds = excludedOtpIds,
                            minAcceptedTimeMs = minAcceptedTimeMs
                        )
                    }
                } catch (_: Exception) {
                    OtpPollStep.RetryDelay
                }
            }
        }
    }

    suspend fun fetchDongVanOtp(
        email: String,
        pass: String,
        rToken: String,
        cId: String,
        dongVanApiKey: String
    ): String? = withContext(Dispatchers.IO) {
        var finalRefreshToken = rToken
        var finalClientId = cId
        if ((finalRefreshToken.isEmpty() || finalClientId.isEmpty()) && dongVanApiKey.isNotEmpty()) {
            var conn: HttpURLConnection? = null
            try {
                conn = URL(Z.DONGVAN_OAUTH_URL).openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.setRequestProperty("Content-Type", "application/json")
                conn.connectTimeout = 8000
                conn.doOutput = true
                val jsonBody = JSONObject()
                    .put("email", email)
                    .put("password", pass)
                    .put("apikey", dongVanApiKey)
                conn.outputStream.use { os ->
                    os.write(jsonBody.toString().toByteArray())
                    os.flush()
                }
                if (conn.responseCode == 200) {
                    val jsonRes = JSONObject(readResponse(conn))
                    if (jsonRes.optBoolean("status", false)) {
                        val tokenParts = jsonRes.optString("oauth2", "").split("|")
                        if (tokenParts.size >= 2) {
                            finalRefreshToken = tokenParts[0].trim()
                            finalClientId = tokenParts[1].trim()
                        }
                    }
                }
            } catch (_: Exception) {
            } finally {
                try { conn?.disconnect() } catch (_: Exception) {}
            }
        }

        if (finalRefreshToken.isNotEmpty()) {
            var codeConn: HttpURLConnection? = null
            try {
                codeConn = URL(Z.DONGVAN_CODE_URL).openConnection() as HttpURLConnection
                codeConn.requestMethod = "POST"
                codeConn.setRequestProperty("Content-Type", "application/json")
                codeConn.connectTimeout = 8000
                codeConn.doOutput = true
                val bodyJson = JSONObject()
                    .put("email", email)
                    .put("refresh_token", finalRefreshToken)
                    .put("client_id", finalClientId)
                    .put("type", "facebook")
                codeConn.outputStream.use { os ->
                    os.write(bodyJson.toString().toByteArray())
                    os.flush()
                }
                if (codeConn.responseCode == 200) {
                    val jsonRes2 = JSONObject(readResponse(codeConn))
                    if (jsonRes2.optBoolean("status", false) && jsonRes2.optString("code", "").isNotEmpty()) {
                        return@withContext jsonRes2.optString("code").trim()
                    }
                }
            } catch (_: Exception) {
            } finally {
                try { codeConn?.disconnect() } catch (_: Exception) {}
            }
        }
        null
    }

    suspend fun fetchNotices(
        baseUrl: String,
        apiKey: String,
        sinceId: Long = 0L,
        limit: Int = 50
    ): NoticesFetchResult = withContext(Dispatchers.IO) {
        NoticesFetchResult(notices = emptyList(), latestId = sinceId, httpCode = 200)
    }
}
