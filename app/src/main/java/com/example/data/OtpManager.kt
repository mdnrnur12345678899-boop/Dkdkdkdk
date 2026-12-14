package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

data class OtpRecord(
    val number: String,
    val rid: String,
    val otp: String = "",
    val message: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

data class OtpLiveStatus(
    val number: String,
    val statusText: String,
    val otpCode: String = "",
    val message: String = "",
    val isReceived: Boolean = false,
    val isFinished: Boolean = false,
    val eventSeq: Long = 0L
)

object OtpManager {
    private const val PREF_OTP = "RC_OTP_HISTORY_STORE"
    private const val KEY_LIST = "otp_records_json_v1"
    private const val KEY_PENDING_COPY_OTP = "pending_auto_copy_otp_v1"
    private const val KEY_LAST_COPIED_OTP = "last_copied_otp_code_v1"

    fun shouldCopyOtp(context: Context, otp: String): Boolean {
        if (otp.isBlank()) return false
        val sp = context.getSharedPreferences(PREF_OTP, Context.MODE_PRIVATE)
        val lastCopied = sp.getString(KEY_LAST_COPIED_OTP, "") ?: ""
        if (lastCopied == otp.trim()) return false
        sp.edit().putString(KEY_LAST_COPIED_OTP, otp.trim()).apply()
        return true
    }

    private val _records = MutableStateFlow<List<OtpRecord>>(emptyList())
    val records: StateFlow<List<OtpRecord>> = _records.asStateFlow()

    private val _liveStatus = MutableStateFlow<OtpLiveStatus?>(null)
    val liveStatus: StateFlow<OtpLiveStatus?> = _liveStatus.asStateFlow()

    private var eventCounter = 0L

    @Synchronized
    fun loadFromPrefs(context: Context) {
        val sp = context.getSharedPreferences(PREF_OTP, Context.MODE_PRIVATE)
        val raw = sp.getString(KEY_LIST, "[]") ?: "[]"
        val loaded = mutableListOf<OtpRecord>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                loaded.add(
                    OtpRecord(
                        number = obj.optString("number", ""),
                        rid = obj.optString("rid", ""),
                        otp = obj.optString("otp", ""),
                        message = obj.optString("message", ""),
                        timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                    )
                )
            }
        } catch (_: Exception) {}
        _records.value = loaded
    }

    @Synchronized
    fun publishLiveStatus(
        number: String,
        statusText: String,
        otpCode: String = "",
        message: String = "",
        isReceived: Boolean = false,
        isFinished: Boolean = false
    ) {
        eventCounter++
        _liveStatus.value = OtpLiveStatus(
            number = number,
            statusText = statusText,
            otpCode = otpCode,
            message = message,
            isReceived = isReceived,
            isFinished = isFinished,
            eventSeq = eventCounter
        )
    }

    fun setPendingAutoCopyOtp(context: Context, otp: String) {
        if (otp.isBlank()) return
        context.getSharedPreferences(PREF_OTP, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PENDING_COPY_OTP, otp.trim())
            .apply()
    }

    fun peekPendingAutoCopyOtp(context: Context): String? {
        val sp = context.getSharedPreferences(PREF_OTP, Context.MODE_PRIVATE)
        return sp.getString(KEY_PENDING_COPY_OTP, null)?.trim()?.takeIf { it.isNotEmpty() }
    }

    fun clearPendingAutoCopyOtp(context: Context, expectedOtp: String? = null) {
        val sp = context.getSharedPreferences(PREF_OTP, Context.MODE_PRIVATE)
        val current = sp.getString(KEY_PENDING_COPY_OTP, null)?.trim() ?: return
        if (expectedOtp == null || current == expectedOtp.trim()) {
            sp.edit().remove(KEY_PENDING_COPY_OTP).apply()
        }
    }

    fun consumePendingAutoCopyOtp(context: Context): String? {
        val sp = context.getSharedPreferences(PREF_OTP, Context.MODE_PRIVATE)
        val pending = sp.getString(KEY_PENDING_COPY_OTP, null)?.trim()
        if (!pending.isNullOrEmpty()) {
            sp.edit().remove(KEY_PENDING_COPY_OTP).apply()
            return pending
        }
        return null
    }

    @Synchronized
    fun addNumber(context: Context, number: String, rid: String) {
        val clean = number.replace(Regex("[^0-9]"), "")
        if (clean.isEmpty()) return
        val current = _records.value.toMutableList()
        current.removeAll { it.number == clean }
        current.add(0, OtpRecord(number = clean, rid = rid, timestamp = System.currentTimeMillis()))
        if (current.size > 200) {
            current.subList(200, current.size).clear()
        }
        save(context, current)
    }

    @Synchronized
    fun updateOtp(context: Context, number: String, otp: String, message: String) {
        val clean = number.replace(Regex("[^0-9]"), "")
        val current = _records.value.toMutableList()
        val idx = current.indexOfFirst { it.number == clean }
        if (idx >= 0) {
            val old = current[idx]
            current[idx] = old.copy(otp = otp, message = message, timestamp = System.currentTimeMillis())
        } else {
            current.add(0, OtpRecord(number = clean, rid = "-", otp = otp, message = message, timestamp = System.currentTimeMillis()))
        }
        save(context, current)
    }

    @Synchronized
    fun clearAll(context: Context) {
        save(context, emptyList())
    }

    private fun save(context: Context, list: List<OtpRecord>) {
        _records.value = list
        val arr = JSONArray()
        list.forEach { r ->
            arr.put(
                JSONObject()
                    .put("number", r.number)
                    .put("rid", r.rid)
                    .put("otp", r.otp)
                    .put("message", r.message)
                    .put("timestamp", r.timestamp)
            )
        }
        context.getSharedPreferences(PREF_OTP, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LIST, arr.toString())
            .apply()
    }
}
