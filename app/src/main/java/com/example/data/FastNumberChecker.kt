package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.Proxy
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.regex.Pattern
import java.util.zip.GZIPInputStream

enum class NumberProbeOutcome {
    FRESH,
    USED,
    FALLBACK_WEBVIEW
}

object FastNumberChecker {

    private const val CONNECT_TIMEOUT_MS = 2500
    private const val READ_TIMEOUT_MS = 3000
    private const val MAX_REDIRECTS = 5

    private const val CHECK_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"

    private val FORM_PATTERN = Pattern.compile(
        "<form\\b([^>]*)>(.*?)</form>",
        Pattern.CASE_INSENSITIVE or Pattern.DOTALL
    )
    private val ACTION_PATTERN = Pattern.compile(
        "action\\s*=\\s*[\"']([^\"']*)[\"']",
        Pattern.CASE_INSENSITIVE
    )
    private val INPUT_TAG_PATTERN = Pattern.compile(
        "<input\\b([^>]*)>",
        Pattern.CASE_INSENSITIVE
    )
    private val ATTR_NAME_PATTERN = Pattern.compile(
        "\\bname\\s*=\\s*[\"']([^\"']+)[\"']",
        Pattern.CASE_INSENSITIVE
    )
    private val ATTR_VALUE_PATTERN = Pattern.compile(
        "\\bvalue\\s*=\\s*[\"']([^\"']*)[\"']",
        Pattern.CASE_INSENSITIVE
    )
    private val ATTR_TYPE_PATTERN = Pattern.compile(
        "\\btype\\s*=\\s*[\"']([^\"']+)[\"']",
        Pattern.CASE_INSENSITIVE
    )

    private val freshPhrases = listOf(
        "the phone number or email address that you've entered doesn't match an account",
        "doesn't match an account",
        "no search results",
        "your search did not return any results",
        "couldn't find your account",
        "we couldn't find",
        "couldn't find an account",
        "didn't match any account",
        "no account found",
        "no accounts found",
        "no account matches",
        "unable to find",
        "try again with other information"
    )

    private val usedUrlMarkers = listOf(
        "/recover/",
        "/checkpoint/",
        "/login/device-based",
        "/login/reauth",
        "recover/initiate",
        "recover/code"
    )

    private val usedHtmlMarkers = listOf(
        "choose a way to log in",
        "send code via",
        "we'll send you a code",
        "try another way",
        "enter your password",
        "reset your password",
        "is this your account",
        "choose your account",
        "select your account",
        "these accounts matched",
        "confirm via",
        "log in as",
        "account has been disabled",
        "your account is locked",
        "name=\"recover_method\"",
        "name=\"cuid\"",
        "action=\"/recover/",
        "href=\"/recover/"
    )

    private val errorMarkers = listOf(
        "something went wrong",
        "sorry, something went wrong",
        "please try again later",
        "you're temporarily blocked",
        "misusing this feature",
        "captcha",
        "security check"
    )

    fun prewarmConnection() {
        var conn: HttpURLConnection? = null
        try {
            val proxy = AppProxyEngine.getJavaNetProxy(isRcOrFirebaseTraffic = false)
            val urlObj = URL(Z.FACEBOOK_IDENTIFY_URL)
            conn = ((if (proxy != null) urlObj.openConnection(proxy) else urlObj.openConnection()) as HttpURLConnection).apply {
                requestMethod = "HEAD"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", CHECK_USER_AGENT)
            }
            conn.responseCode
        } catch (_: Exception) {
        } finally {
            try {
                conn?.disconnect()
            } catch (_: Exception) {}
        }
    }

    suspend fun probeNumber(phoneNumber: String): NumberProbeOutcome = withContext(Dispatchers.IO) {
        val cleanPhone = phoneNumber.trim()
        if (cleanPhone.isEmpty()) return@withContext NumberProbeOutcome.FALLBACK_WEBVIEW

        val cookies = LinkedHashMap<String, String>().apply {
            put("locale", "en_US")
        }

        try {
            val getResp = executeWithRedirects(
                initialUrl = Z.FACEBOOK_IDENTIFY_URL,
                method = "GET",
                formBody = null,
                referer = null,
                origin = null,
                cookies = cookies
            ) ?: return@withContext NumberProbeOutcome.FALLBACK_WEBVIEW

            if (getResp.statusCode !in 200..299 || getResp.body.isBlank()) {
                return@withContext NumberProbeOutcome.FALLBACK_WEBVIEW
            }

            val getLower = getResp.body.lowercase(Locale.US)
            if (errorMarkers.any { getLower.contains(it) }) {
                return@withContext NumberProbeOutcome.FALLBACK_WEBVIEW
            }

            val parsedForm = parseIdentifyForm(getResp.body, getResp.finalUrl)
                ?: return@withContext NumberProbeOutcome.FALLBACK_WEBVIEW

            val encodedFields = LinkedHashMap<String, String>()
            var hasEmail = false
            var hasSubmit = false
            for ((k, v) in parsedForm.fields) {
                when {
                    k.equals(parsedForm.emailFieldName, ignoreCase = true) -> {
                        encodedFields[k] = cleanPhone
                        hasEmail = true
                    }
                    k.equals("did_submit", ignoreCase = true) -> {
                        encodedFields[k] = v.ifEmpty { "Search" }
                        hasSubmit = true
                    }
                    else -> encodedFields[k] = v
                }
            }
            if (!hasEmail) {
                encodedFields[parsedForm.emailFieldName] = cleanPhone
            }
            if (!hasSubmit) {
                encodedFields["did_submit"] = "Search"
            }

            val formPayload = encodedFields.entries.joinToString("&") { (k, v) ->
                "${URLEncoder.encode(k, "UTF-8")}=${URLEncoder.encode(v, "UTF-8")}"
            }

            val getUri = try {
                URI(getResp.finalUrl)
            } catch (_: Exception) {
                null
            }
            val originHeader = if (getUri?.scheme != null && getUri.host != null) {
                "${getUri.scheme}://${getUri.host}"
            } else {
                null
            }

            val postResp = executeWithRedirects(
                initialUrl = parsedForm.actionUrl,
                method = "POST",
                formBody = formPayload,
                referer = getResp.finalUrl,
                origin = originHeader,
                cookies = cookies
            ) ?: return@withContext NumberProbeOutcome.FALLBACK_WEBVIEW

            val finalUrlLower = postResp.finalUrl.lowercase(Locale.US)
            if (usedUrlMarkers.any { finalUrlLower.contains(it) }) {
                return@withContext NumberProbeOutcome.USED
            }

            val postLower = postResp.body.lowercase(Locale.US)
            if (errorMarkers.any { postLower.contains(it) }) {
                return@withContext NumberProbeOutcome.FALLBACK_WEBVIEW
            }

            if (freshPhrases.any { postLower.contains(it) }) {
                return@withContext NumberProbeOutcome.FRESH
            }

            if (usedHtmlMarkers.any { postLower.contains(it) }) {
                return@withContext NumberProbeOutcome.USED
            }

            NumberProbeOutcome.FRESH
        } catch (_: Exception) {
            NumberProbeOutcome.FRESH
        }
    }

    private data class HttpProbeResponse(
        val statusCode: Int,
        val finalUrl: String,
        val body: String
    )

    private fun executeWithRedirects(
        initialUrl: String,
        method: String,
        formBody: String?,
        referer: String?,
        origin: String?,
        cookies: LinkedHashMap<String, String>
    ): HttpProbeResponse? {
        var currentUrl = initialUrl
        var currentMethod = method
        var currentBody = formBody

        for (hop in 0..MAX_REDIRECTS) {
            var conn: HttpURLConnection? = null
            try {
                val proxy = AppProxyEngine.getJavaNetProxy(isRcOrFirebaseTraffic = false)
                val urlObj = URL(currentUrl)
                conn = ((if (proxy != null) urlObj.openConnection(proxy) else urlObj.openConnection()) as HttpURLConnection).apply {
                    requestMethod = currentMethod
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    instanceFollowRedirects = false
                    useCaches = false
                    setRequestProperty("User-Agent", CHECK_USER_AGENT)
                    setRequestProperty(
                        "Accept",
                        "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8"
                    )
                    setRequestProperty("Accept-Language", "en-US,en;q=0.9")
                    setRequestProperty("Accept-Encoding", "gzip")
                    if (!referer.isNullOrBlank()) {
                        setRequestProperty("Referer", referer)
                    }
                    if (!origin.isNullOrBlank() && currentMethod == "POST") {
                        setRequestProperty("Origin", origin)
                    }
                    if (cookies.isNotEmpty()) {
                        setRequestProperty(
                            "Cookie",
                            cookies.entries.joinToString("; ") { "${it.key}=${it.value}" }
                        )
                    }
                    if (currentMethod == "POST" && currentBody != null) {
                        doOutput = true
                        setRequestProperty(
                            "Content-Type",
                            "application/x-www-form-urlencoded; charset=UTF-8"
                        )
                        val bytes = currentBody.toByteArray(StandardCharsets.UTF_8)
                        setFixedLengthStreamingMode(bytes.size)
                        outputStream.use { os ->
                            os.write(bytes)
                            os.flush()
                        }
                    }
                }

                val code = conn.responseCode
                extractCookies(conn, cookies)

                if (code in listOf(301, 302, 303, 307, 308)) {
                    val location = conn.getHeaderField("Location") ?: break
                    currentUrl = resolveUrl(currentUrl, location)
                    if (code == 301 || code == 302 || code == 303) {
                        currentMethod = "GET"
                        currentBody = null
                    }
                    continue
                }

                val rawStream: InputStream? = if (code >= 400) conn.errorStream else conn.inputStream
                val bodyText = if (rawStream != null) {
                    val encoding = conn.contentEncoding?.lowercase(Locale.US).orEmpty()
                    val decodedStream = if (encoding.contains("gzip")) {
                        GZIPInputStream(rawStream)
                    } else {
                        rawStream
                    }
                    decodedStream.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
                } else {
                    ""
                }

                return HttpProbeResponse(
                    statusCode = code,
                    finalUrl = currentUrl,
                    body = bodyText
                )
            } finally {
                try {
                    conn?.disconnect()
                } catch (_: Exception) {}
            }
        }
        return null
    }

    private fun extractCookies(conn: HttpURLConnection, cookies: LinkedHashMap<String, String>) {
        val headerFields = conn.headerFields ?: return
        for ((key, values) in headerFields) {
            if (key != null && key.equals("Set-Cookie", ignoreCase = true) && values != null) {
                for (rawCookie in values) {
                    val nameValue = rawCookie.substringBefore(';').trim()
                    val eqIdx = nameValue.indexOf('=')
                    if (eqIdx > 0) {
                        val cName = nameValue.substring(0, eqIdx).trim()
                        val cVal = nameValue.substring(eqIdx + 1).trim()
                        if (cName.isNotEmpty()) {
                            if (cVal.equals("deleted", ignoreCase = true)) {
                                cookies.remove(cName)
                            } else {
                                cookies[cName] = cVal
                            }
                        }
                    }
                }
            }
        }
    }

    private data class ParsedIdentifyForm(
        val actionUrl: String,
        val emailFieldName: String,
        val fields: LinkedHashMap<String, String>
    )

    private fun parseIdentifyForm(html: String, baseUrl: String): ParsedIdentifyForm? {
        val formMatcher = FORM_PATTERN.matcher(html)
        while (formMatcher.find()) {
            val attrs = formMatcher.group(1).orEmpty()
            val body = formMatcher.group(2).orEmpty()

            val fields = LinkedHashMap<String, String>()
            var emailFieldName: String? = null

            val inputMatcher = INPUT_TAG_PATTERN.matcher(body)
            while (inputMatcher.find()) {
                val inputAttrs = inputMatcher.group(1).orEmpty()
                val name = extractAttr(ATTR_NAME_PATTERN, inputAttrs) ?: continue
                val value = decodeHtmlEntities(extractAttr(ATTR_VALUE_PATTERN, inputAttrs).orEmpty())
                val type = extractAttr(ATTR_TYPE_PATTERN, inputAttrs)?.lowercase(Locale.US).orEmpty()

                if (name.equals("email", ignoreCase = true) ||
                    name.equals("identify_email", ignoreCase = true) ||
                    type == "tel" ||
                    type == "email"
                ) {
                    emailFieldName = name
                }
                if (!fields.containsKey(name)) {
                    fields[name] = value
                }
            }

            if (emailFieldName != null) {
                val rawAction = decodeHtmlEntities(extractAttr(ACTION_PATTERN, attrs).orEmpty())
                val resolvedAction = resolveUrl(baseUrl, rawAction)
                return ParsedIdentifyForm(
                    actionUrl = resolvedAction,
                    emailFieldName = emailFieldName,
                    fields = fields
                )
            }
        }
        return null
    }

    private fun extractAttr(pattern: Pattern, input: String): String? {
        val m = pattern.matcher(input)
        return if (m.find()) m.group(1) else null
    }

    private fun resolveUrl(baseUrl: String, rawTarget: String): String {
        if (rawTarget.isBlank()) return baseUrl
        return try {
            URI(baseUrl).resolve(rawTarget).toString()
        } catch (_: Exception) {
            baseUrl
        }
    }

    private fun decodeHtmlEntities(raw: String): String {
        if (!raw.contains('&')) return raw
        return raw
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#039;", "'")
            .replace("&#39;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
    }
}
