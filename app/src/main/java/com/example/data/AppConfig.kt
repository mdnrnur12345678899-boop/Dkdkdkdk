package com.example.data

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import java.nio.ByteBuffer
import java.util.regex.Pattern
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

object Z {
    val STEX_BASE_URL: String get() = EncodedLinks.rcBaseUrl
    val RC_BASE_URL: String get() = EncodedLinks.rcBaseUrl
    val MK_BASE_URL: String get() = EncodedLinks.mkBaseUrl
    val SL_BASE_URL: String get() = EncodedLinks.slBaseUrl
    val ARZEN_BASE_URL: String get() = EncodedLinks.arzenBaseUrl
    val DEFAULT_RC_API_KEY: String get() = EncodedLinks.defaultRcApiKey
    val FACEBOOK_MOBILE_URL: String get() = EncodedLinks.fbMobileUrl
    val FACEBOOK_REG_URL: String get() = EncodedLinks.fbRegUrl
    val FACEBOOK_MBASIC_URL: String get() = EncodedLinks.fbMbasicUrl
    val FACEBOOK_ROOT_URL: String get() = EncodedLinks.fbRootUrl
    val FACEBOOK_PROFILE_DESKTOP_URL: String get() = EncodedLinks.fbProfileDesktopUrl
    val FACEBOOK_LIMITED_ROOT_URL: String get() = EncodedLinks.fbLimitedRootUrl
    val FACEBOOK_IDENTIFY_URL: String get() = EncodedLinks.fbIdentifyUrl
    val FACEBOOK_MBASIC_IDENTIFY_URL: String get() = EncodedLinks.fbIdentifyUrl
    val FACEBOOK_CONTACT_POINTS_URL: String get() = EncodedLinks.fbContactPointsUrl
    val FACEBOOK_2FA_URL: String get() = EncodedLinks.fbTwoFaUrl
    val DONGVAN_OAUTH_URL: String get() = EncodedLinks.dvOauthUrl
    val DONGVAN_CODE_URL: String get() = EncodedLinks.dvCodeUrl
    val DONGVAN_CHECK_UID_URL: String get() = EncodedLinks.dvCheckUidUrl
    const val DEFAULT_DONGVAN_API_KEY = ""
    val TELEGRAM_URL: String get() = EncodedLinks.tgChannelUrl
    val FB_COOKIE_DOMAIN: String get() = EncodedLinks.fbCookieDomain
    val FB_DOMAIN: String get() = EncodedLinks.fbDomain
    val FB_LIMITED_REG_PATH: String get() = EncodedLinks.fbLimitedRegPath
    val FB_REG_PATH: String get() = EncodedLinks.fbRegPath
    val APP_TITLE: String get() = EncodedLinks.appTitle
    val HUB_TITLE: String get() = EncodedLinks.hubTitle
    val TG_HANDLE: String get() = EncodedLinks.tgHandle
    val KEY_PREFIX: String get() = EncodedLinks.rcKeyPrefix
}

data class FbLanguageOption(
    val locale: String,
    val englishName: String,
    val nativeName: String
)

object FacebookLanguages {
    val all: List<FbLanguageOption> = listOf(
        FbLanguageOption("en_US", "English (US)", "English (US)"),
        FbLanguageOption("en_GB", "English (UK)", "English (UK)"),
        FbLanguageOption("bn_IN", "Bengali", "বাংলা"),
        FbLanguageOption("hi_IN", "Hindi", "हिन्दी"),
        FbLanguageOption("id_ID", "Indonesian", "Bahasa Indonesia"),
        FbLanguageOption("ar_AR", "Arabic", "العربية"),
        FbLanguageOption("es_LA", "Spanish", "Español"),
        FbLanguageOption("es_ES", "Spanish (Spain)", "Español (España)"),
        FbLanguageOption("pt_BR", "Portuguese (Brazil)", "Português (Brasil)"),
        FbLanguageOption("pt_PT", "Portuguese (Portugal)", "Português (Portugal)"),
        FbLanguageOption("fr_FR", "French (France)", "Français (France)"),
        FbLanguageOption("fr_CA", "French (Canada)", "Français (Canada)"),
        FbLanguageOption("de_DE", "German", "Deutsch"),
        FbLanguageOption("it_IT", "Italian", "Italiano"),
        FbLanguageOption("tr_TR", "Turkish", "Türkçe"),
        FbLanguageOption("vi_VN", "Vietnamese", "Tiếng Việt"),
        FbLanguageOption("th_TH", "Thai", "ภาษาไทย"),
        FbLanguageOption("ms_MY", "Malay", "Bahasa Melayu"),
        FbLanguageOption("tl_PH", "Filipino", "Filipino"),
        FbLanguageOption("ru_RU", "Russian", "Русский"),
        FbLanguageOption("uk_UA", "Ukrainian", "Українська"),
        FbLanguageOption("ur_PK", "Urdu", "اردو"),
        FbLanguageOption("fa_IR", "Persian", "فارسی"),
        FbLanguageOption("ne_NP", "Nepali", "नेपाली"),
        FbLanguageOption("mr_IN", "Marathi", "मराठी"),
        FbLanguageOption("ta_IN", "Tamil", "தமிழ்"),
        FbLanguageOption("te_IN", "Telugu", "తెలుగు"),
        FbLanguageOption("gu_IN", "Gujarati", "ગુજરાતી"),
        FbLanguageOption("pa_IN", "Punjabi", "ਪੰਜਾਬੀ"),
        FbLanguageOption("kn_IN", "Kannada", "ಕನ್ನಡ"),
        FbLanguageOption("ml_IN", "Malayalam", "മലയാളം"),
        FbLanguageOption("si_LK", "Sinhala", "සිංහල"),
        FbLanguageOption("my_MM", "Burmese", "မြန်မာဘာသာ"),
        FbLanguageOption("km_KH", "Khmer", "ភាសាខ្មែរ"),
        FbLanguageOption("zh_CN", "Chinese (Simplified)", "中文(简体)"),
        FbLanguageOption("zh_TW", "Chinese (Traditional)", "中文(台灣)"),
        FbLanguageOption("zh_HK", "Chinese (Hong Kong)", "中文(香港)"),
        FbLanguageOption("ja_JP", "Japanese", "日本語"),
        FbLanguageOption("ko_KR", "Korean", "한국어"),
        FbLanguageOption("pl_PL", "Polish", "Polski"),
        FbLanguageOption("nl_NL", "Dutch", "Nederlands"),
        FbLanguageOption("sv_SE", "Swedish", "Svenska"),
        FbLanguageOption("nb_NO", "Norwegian", "Norsk (bokmål)"),
        FbLanguageOption("da_DK", "Danish", "Dansk"),
        FbLanguageOption("fi_FI", "Finnish", "Suomi"),
        FbLanguageOption("cs_CZ", "Czech", "Čeština"),
        FbLanguageOption("hu_HU", "Hungarian", "Magyar"),
        FbLanguageOption("ro_RO", "Romanian", "Română"),
        FbLanguageOption("el_GR", "Greek", "Ελληνικά"),
        FbLanguageOption("he_IL", "Hebrew", "עברית"),
        FbLanguageOption("sw_KE", "Swahili", "Kiswahili"),
        FbLanguageOption("ha_NG", "Hausa", "Hausa"),
        FbLanguageOption("am_ET", "Amharic", "አማርኛ"),
        FbLanguageOption("af_ZA", "Afrikaans", "Afrikaans")
    )

    fun findByLocale(locale: String): FbLanguageOption {
        return all.firstOrNull { it.locale.equals(locale, ignoreCase = true) } ?: all.first()
    }
}

object LinkGuard {
    fun openTelegram(context: Context) {
        openChannelUrl(context, Z.TELEGRAM_URL)
    }

    fun openChannelUrl(context: Context, rawUrl: String) {
        val cleanUrl = rawUrl.trim()
        val lower = cleanUrl.lowercase()
        if (cleanUrl.isEmpty() || (!lower.startsWith("http://") && !lower.startsWith("https://"))) {
            return
        }
        IntegrityGuard.verifyOrCrash(context)
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(cleanUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(context, cleanUrl, Toast.LENGTH_SHORT).show()
        }
    }
}

object TotpHelper {
    fun generateTOTP(base32Secret: String): String {
        val key = decodeBase32(base32Secret)
        if (key.isEmpty()) throw IllegalArgumentException("Invalid Base32 secret")
        val timeStep = System.currentTimeMillis() / 1000L / 30L
        val data = ByteBuffer.allocate(8).putLong(timeStep).array()
        val mac = Mac.getInstance("HmacSHA1")
        mac.init(SecretKeySpec(key, "RAW"))
        val hash = mac.doFinal(data)
        val offset = hash[hash.size - 1].toInt() and 0xF
        val binary = ((hash[offset].toInt() and 0x7F) shl 24) or
            ((hash[offset + 1].toInt() and 0xFF) shl 16) or
            ((hash[offset + 2].toInt() and 0xFF) shl 8) or
            (hash[offset + 3].toInt() and 0xFF)
        val otp = binary % 1000000
        return String.format(java.util.Locale.US, "%06d", otp)
    }

    fun decodeBase32(secret: String): ByteArray {
        val base32Chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
        val cleanSecret = secret.trim().uppercase().replace("=", "").replace(Regex("[^A-Z2-7]"), "")
        val bytes = ByteArray(cleanSecret.length * 5 / 8)
        var buffer = 0
        var next = 0
        var bitsLeft = 0
        for (c in cleanSecret.toCharArray()) {
            val value = base32Chars.indexOf(c)
            if (value < 0) continue
            buffer = (buffer shl 5) or value
            bitsLeft += 5
            if (bitsLeft >= 8) {
                if (next < bytes.size) {
                    bytes[next++] = ((buffer shr (bitsLeft - 8)) and 0xFF).toByte()
                }
                bitsLeft -= 8
            }
        }
        return bytes
    }

    fun extractCode(message: String): String {
        if (message.isEmpty()) return ""
        val cleanMsg = message.replace("\r", " ").replace("\n", " ")

        val fbMatcher = Pattern.compile("(?i)(?:fb-|c-|code\\s*is\\s*|code\\s*:\\s*|কোড\\s*(?:হলো|হল)\\s*)([0-9]{4,8})").matcher(cleanMsg)
        if (fbMatcher.find()) return fbMatcher.group(1) ?: ""

        val spaceMatcher = Pattern.compile("\\b(\\d{3})\\s+(\\d{3})\\b").matcher(cleanMsg)
        if (spaceMatcher.find()) {
            return "${spaceMatcher.group(1)}${spaceMatcher.group(2)}"
        }

        val digitMatcher = Pattern.compile("\\b\\d{5,8}\\b").matcher(cleanMsg)
        while (digitMatcher.find()) {
            val potentialCode = digitMatcher.group(0)
            if (potentialCode != null && potentialCode != "32665" && potentialCode != "32664") return potentialCode
        }

        val fourDigit = Pattern.compile("\\b\\d{4}\\b").matcher(cleanMsg)
        if (fourDigit.find()) {
            val code = fourDigit.group(0)
            if (code != null) return code
        }

        return ""
    }
}

fun copyToClipboard(context: Context, label: String, text: String, showToast: Boolean = true): Boolean {
    if (text.isEmpty()) return false
    return try {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return false
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
        val verified = try {
            val current = clipboard.primaryClip
            val itemText = if (current != null && current.itemCount > 0) {
                current.getItemAt(0)?.text?.toString()
            } else null
            itemText == text
        } catch (_: Throwable) {
            false
        }
        if (showToast && verified) {
            Toast.makeText(context, "Copied: $label", Toast.LENGTH_SHORT).show()
        }
        verified
    } catch (_: Exception) {
        false
    }
}

internal fun normalizeLimitedFacebookUrl(rawUrl: String, locale: String): String? {
    val trimmed = rawUrl.trim()
    if (trimmed.isEmpty()) return null
    val lower = trimmed.lowercase()
    if (!lower.startsWith("http://") && !lower.startsWith("https://")) return null
    val uri = try {
        java.net.URI(trimmed)
    } catch (_: Exception) {
        return null
    }
    val host = uri.host?.lowercase() ?: return null
    val isRedirectSourceHost = host == "mbasic.facebook.com" ||
        host == "m.facebook.com" ||
        host == "www.facebook.com" ||
        host == "facebook.com"
    if (!isRedirectSourceHost) return null

    val cleanLocale = locale.trim().ifEmpty { "en_US" }
    val encodedLocale = try {
        java.net.URLEncoder.encode(cleanLocale, "UTF-8")
    } catch (_: Exception) {
        cleanLocale
    }
    val limitedRegUrl = "${Z.FACEBOOK_REG_URL}locale=$encodedLocale"
    val path = (uri.rawPath ?: "").lowercase()
    val query = (uri.rawQuery ?: "").lowercase()

    val isLandingOrMbasicReg = path.isEmpty() ||
        path == "/" ||
        path == "/login" ||
        path == "/login/" ||
        path == "/login.php" ||
        path.contains("mbasic_registration") ||
        query.contains("mbasic_registration")

    if (isLandingOrMbasicReg) {
        return limitedRegUrl
    }

    val limitedHost = try {
        java.net.URI(Z.FACEBOOK_LIMITED_ROOT_URL).host ?: "limited.facebook.com"
    } catch (_: Exception) {
        "limited.facebook.com"
    }

    val isRegSubPath = path.startsWith("/reg") ||
        path.startsWith("/r.php") ||
        path.startsWith("/registration")
    val finalQuery = if (isRegSubPath && !query.contains("locale=")) {
        val rawQ = uri.rawQuery
        if (rawQ.isNullOrBlank()) "locale=$encodedLocale" else "$rawQ&locale=$encodedLocale"
    } else {
        uri.rawQuery
    }

    return try {
        java.net.URI(
            "https",
            uri.rawUserInfo,
            limitedHost,
            uri.port,
            uri.rawPath,
            finalQuery,
            uri.rawFragment
        ).toASCIIString()
    } catch (_: Exception) {
        trimmed.replaceFirst(Regex("(?i)^https?://[^/]+"), Z.FACEBOOK_LIMITED_ROOT_URL.trimEnd('/'))
    }
}

