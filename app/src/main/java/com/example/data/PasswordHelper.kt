package com.example.data

import android.content.Context
import android.content.SharedPreferences
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class PasswordConfig(
    val manualPassword: String = "",
    val isRandomPassword: Boolean = false,
    val useDateSuffix: Boolean = false,
    val dateSuffix: String = "",
    val activeSessionPassword: String = ""
) {
    val isConfigured: Boolean
        get() = isRandomPassword || manualPassword.trim().isNotEmpty()
}

object PasswordHelper {
    const val PREF_NAME = "FBToolSecretStore"
    const val KEY_PASSWORD = "permanent_password"
    const val KEY_RANDOM_PASSWORD = "is_random_password_v1"
    const val KEY_USE_PASSWORD_DATE = "use_password_date_v1"
    const val KEY_PASSWORD_DATE_SUFFIX = "password_date_suffix_v1"
    const val KEY_ACTIVE_SESSION_PASSWORD = "active_session_password_v1"

    private const val UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ"
    private const val LOWER = "abcdefghijkmnopqrstuvwxyz"
    private const val DIGITS = "23456789"
    private const val ALL_CHARS = UPPER + LOWER + DIGITS
    private val secureRandom = SecureRandom()

    fun sanitizeDateSuffix(raw: String): String {
        return raw.trim().replace(Regex("[\\r\\n\",]"), "")
    }

    fun getTodayDateHint(): String {
        return SimpleDateFormat("ddMM", Locale.US).format(Date())
    }

    fun generateRandomPassword(
        useDate: Boolean,
        dateSuffix: String,
        randomLength: Int = 8
    ): String {
        val len = randomLength.coerceIn(6, 16)
        val chars = CharArray(len)
        chars[0] = UPPER[secureRandom.nextInt(UPPER.length)]
        chars[1] = LOWER[secureRandom.nextInt(LOWER.length)]
        chars[2] = DIGITS[secureRandom.nextInt(DIGITS.length)]
        for (i in 3 until len) {
            chars[i] = ALL_CHARS[secureRandom.nextInt(ALL_CHARS.length)]
        }
        for (i in chars.lastIndex downTo 1) {
            val j = secureRandom.nextInt(i + 1)
            val tmp = chars[i]
            chars[i] = chars[j]
            chars[j] = tmp
        }
        val baseRandom = String(chars)
        val cleanDate = sanitizeDateSuffix(dateSuffix)
        return if (useDate && cleanDate.isNotEmpty()) {
            "$baseRandom$cleanDate"
        } else {
            baseRandom
        }
    }

    fun readConfig(sp: SharedPreferences): PasswordConfig {
        return PasswordConfig(
            manualPassword = (sp.getString(KEY_PASSWORD, "") ?: "").trim(),
            isRandomPassword = sp.getBoolean(KEY_RANDOM_PASSWORD, false),
            useDateSuffix = sp.getBoolean(KEY_USE_PASSWORD_DATE, false),
            dateSuffix = sanitizeDateSuffix(sp.getString(KEY_PASSWORD_DATE_SUFFIX, "") ?: ""),
            activeSessionPassword = (sp.getString(KEY_ACTIVE_SESSION_PASSWORD, "") ?: "").trim()
        )
    }

    fun readConfig(context: Context): PasswordConfig {
        val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return readConfig(sp)
    }

    /**
     * Resolves a password for an automation session (creating a fresh random one when Random Pass is ON).
     */
    fun resolveAutomationPassword(context: Context, forceNew: Boolean = true): String {
        val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val cfg = readConfig(sp)
        if (!cfg.isRandomPassword) {
            return cfg.manualPassword
        }
        if (!forceNew && cfg.activeSessionPassword.isNotEmpty()) {
            return cfg.activeSessionPassword
        }
        val generated = generateRandomPassword(
            useDate = cfg.useDateSuffix,
            dateSuffix = cfg.dateSuffix
        )
        sp.edit().putString(KEY_ACTIVE_SESSION_PASSWORD, generated).apply()
        return generated
    }
}
