package com.example.data

import android.content.Context
import android.util.Base64
import android.util.Log
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONObject

@Keep
@IgnoreExtraProperties
data class AgentLockDoc(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val agentName: String = "",
    val status: String = "ACTIVE",
    val channelMode: String = "GLOBAL",
    val channelUrl: String = "",
    val withdrawEnabled: Boolean = true,
    val stexActive: Boolean = true,
    val mkActive: Boolean = true,
    val slActive: Boolean = true,
    val arzenActive: Boolean = true,
    val payload: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class AgentLockConfig(
    val isLocked: Boolean = false,
    val agentId: String = "",
    val agentName: String = "",
    val adminUid: String = "",
    val stexApiKey: String = "",
    val mkApiKey: String = "",
    val slApiKey: String = "",
    val arzenApiKey: String = "",
    val stexActive: Boolean = true,
    val mkActive: Boolean = true,
    val slActive: Boolean = true,
    val arzenActive: Boolean = true,
    val channelMode: String = "GLOBAL",
    val channelUrl: String = "",
    val withdrawEnabled: Boolean = true
) {
    fun isPanelActive(provider: NumberApiProvider): Boolean = when (provider) {
        NumberApiProvider.STEX -> stexActive
        NumberApiProvider.MK_NETWORK -> mkActive
        NumberApiProvider.SL_VIRTUAL -> slActive
        NumberApiProvider.ARZEN_SMS -> arzenActive
    }

    fun rawKey(provider: NumberApiProvider): String = when (provider) {
        NumberApiProvider.STEX -> stexApiKey.trim()
        NumberApiProvider.MK_NETWORK -> mkApiKey.trim()
        NumberApiProvider.SL_VIRTUAL -> slApiKey.trim()
        NumberApiProvider.ARZEN_SMS -> arzenApiKey.trim()
    }

    fun activeKey(provider: NumberApiProvider): String =
        if (isPanelActive(provider)) rawKey(provider) else ""
}

sealed interface AgentLockStatus {
    data object Unlocked : AgentLockStatus
    data class Active(
        val agentName: String,
        val channelUrl: String = Z.TELEGRAM_URL,
        val stexApiKey: String = "",
        val mkApiKey: String = "",
        val slApiKey: String = "",
        val arzenApiKey: String = "",
        val stexActive: Boolean = true,
        val mkActive: Boolean = true,
        val slActive: Boolean = true,
        val arzenActive: Boolean = true,
        val withdrawEnabled: Boolean = true
    ) : AgentLockStatus
    data class Blocked(val reason: String) : AgentLockStatus
}

object AgentLockManager {
    private const val TAG = "AgentLockManager"

    @Volatile
    private var cachedConfig: AgentLockConfig? = null

    @Volatile
    private var liveConfigOverride: AgentLockConfig? = null

    fun getConfig(context: Context): AgentLockConfig {
        cachedConfig?.let { return it }
        val loaded = readFromAssets(context.applicationContext)
        cachedConfig = loaded
        return loaded
    }

    fun getEffectiveConfig(context: Context): AgentLockConfig {
        val base = getConfig(context)
        val live = liveConfigOverride
        return if (live != null && live.isLocked && live.agentId == base.agentId) live else base
    }

    internal fun updateLiveConfig(
        agentId: String,
        agentName: String,
        adminUid: String,
        stexApiKey: String,
        mkApiKey: String,
        slApiKey: String,
        arzenApiKey: String,
        stexActive: Boolean = true,
        mkActive: Boolean = true,
        slActive: Boolean = true,
        arzenActive: Boolean = true,
        channelMode: String,
        channelUrl: String,
        withdrawEnabled: Boolean
    ) {
        val cleanId = agentId.trim()
        if (cleanId.isEmpty()) return
        liveConfigOverride = AgentLockConfig(
            isLocked = true,
            agentId = cleanId,
            agentName = agentName,
            adminUid = adminUid,
            stexApiKey = stexApiKey.trim(),
            mkApiKey = mkApiKey.trim(),
            slApiKey = slApiKey.trim(),
            arzenApiKey = arzenApiKey.trim(),
            stexActive = stexActive,
            mkActive = mkActive,
            slActive = slActive,
            arzenActive = arzenActive,
            channelMode = channelMode,
            channelUrl = channelUrl,
            withdrawEnabled = withdrawEnabled
        )
    }

    private fun readFromAssets(context: Context): AgentLockConfig {
        return try {
            val raw = context.assets.open(K.lockFileName).bufferedReader(Charsets.UTF_8).use { it.readText() }
            val json = JSONObject(raw)
            val locked = json.optBoolean(K.lockKeyLocked, false)
            val assetAgentId = json.optString(K.lockKeyAgentId, "").trim()
            val assetAgentName = json.optString(K.lockKeyAgentName, "").trim()
            val assetAdminUid = json.optString(K.lockKeyAdminUid, "").trim()
            val payloadEncoded = json.optString(K.lockKeyPayload, "").trim()

            if (!locked || assetAgentId.isEmpty() || assetAgentName.isEmpty()) {
                return AgentLockConfig(isLocked = false)
            }

            if (assetAgentId == K.universalAgentId) {
                val cacheSp = context.getSharedPreferences(K.prefCache, Context.MODE_PRIVATE)
                val walletSp = context.getSharedPreferences(K.prefWallet, Context.MODE_PRIVATE)
                val savedAgentId = (cacheSp.getString(K.cachedLockedAgentId, "") ?: "").trim()
                    .ifBlank { (walletSp.getString(K.keyWalletAgentId, "") ?: "").trim() }
                val savedAdminUid = (cacheSp.getString(K.cachedLockedAdminUid, "") ?: "").trim()
                    .ifBlank { assetAdminUid }
                val savedAgentName = (cacheSp.getString(K.cachedLockedAgentName, "") ?: "").trim()
                    .ifBlank { "Agent" }
                val savedCertSha = (cacheSp.getString(K.cachedLockedCertSha, "") ?: "").trim()
                val currentCertSha = IntegrityGuard.getApkSigningCertSha256(context).orEmpty()
                if (savedAgentId.isEmpty() || savedAdminUid.isEmpty()) {
                    return AgentLockConfig(isLocked = false)
                }
                if (assetAdminUid.isNotEmpty() && savedAdminUid != assetAdminUid) {
                    return AgentLockConfig(isLocked = false)
                }
                if (savedCertSha.isNotEmpty() && currentCertSha.isNotEmpty() &&
                    !savedCertSha.equals(currentCertSha, ignoreCase = true)
                ) {
                    return AgentLockConfig(isLocked = false)
                }
                return AgentLockConfig(
                    isLocked = true,
                    agentId = savedAgentId,
                    agentName = savedAgentName,
                    adminUid = savedAdminUid
                )
            }

            val keysJson = if (payloadEncoded.isNotEmpty()) {
                JSONObject(decodePayload(payloadEncoded, assetAgentId))
            } else {
                JSONObject()
            }

            val rawMode = keysJson.optString(K.payloadKeyChMode, K.modeGlobal).trim().uppercase()
            val cleanMode = when (rawMode) {
                K.modeCustom, K.modeNone -> rawMode
                else -> K.modeGlobal
            }

            try {
                val certSha = IntegrityGuard.getApkSigningCertSha256(context).orEmpty()
                context.getSharedPreferences(K.prefCache, Context.MODE_PRIVATE).edit()
                    .putString(K.cachedLockedAgentId, assetAgentId)
                    .putString(K.cachedLockedAdminUid, assetAdminUid)
                    .putString(K.cachedLockedAgentName, assetAgentName)
                    .apply {
                        if (certSha.isNotEmpty()) putString(K.cachedLockedCertSha, certSha)
                    }
                    .apply()
            } catch (_: Throwable) {}

            AgentLockConfig(
                isLocked = true,
                agentId = assetAgentId,
                agentName = assetAgentName,
                adminUid = assetAdminUid,
                stexApiKey = keysJson.optString(K.payloadKeyStex, "").trim(),
                mkApiKey = keysJson.optString(K.payloadKeyMk, "").trim(),
                slApiKey = keysJson.optString(K.payloadKeySl, "").trim(),
                arzenApiKey = keysJson.optString(K.payloadKeyArzen, "").trim(),
                stexActive = keysJson.optBoolean(K.payloadKeyStexOn, true),
                mkActive = keysJson.optBoolean(K.payloadKeyMkOn, true),
                slActive = keysJson.optBoolean(K.payloadKeySlOn, true),
                arzenActive = keysJson.optBoolean(K.payloadKeyArzenOn, true),
                channelMode = cleanMode,
                channelUrl = keysJson.optString(K.payloadKeyChUrl, "").trim(),
                withdrawEnabled = keysJson.optBoolean(K.payloadKeyWEn, true)
            )
        } catch (_: Exception) {
            AgentLockConfig(isLocked = false)
        }
    }

    internal fun decodePayloadKeys(agentId: String, payloadEncoded: String): JSONObject? {
        val cleanPayload = payloadEncoded.trim()
        val cleanId = agentId.trim()
        if (cleanPayload.isEmpty() || cleanId.isEmpty()) return null
        return try {
            JSONObject(decodePayload(cleanPayload, cleanId))
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun refreshLiveConfigIfNeeded(
        context: Context,
        db: FirebaseFirestore,
        force: Boolean = false
    ) {
        val base = getConfig(context)
        if (!base.isLocked || base.agentId.isBlank()) return
        val existingLive = liveConfigOverride
        if (!force && existingLive != null && existingLive.agentId == base.agentId &&
            (existingLive.stexApiKey.isNotEmpty() || existingLive.mkApiKey.isNotEmpty() ||
                existingLive.slApiKey.isNotEmpty() || existingLive.arzenApiKey.isNotEmpty())
        ) {
            return
        }
        try {
            val snap = kotlinx.coroutines.withTimeoutOrNull(5000L) {
                db.collection(K.colAgentLocks).document(base.agentId).get().await()
            } ?: return
            if (!snap.exists()) return
            val doc = snap.toObject(AgentLockDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return
            if (!doc.status.trim().equals(K.fldStatusActive, ignoreCase = true)) return
            val keysJson = decodePayloadKeys(base.agentId, doc.payload)
            updateLiveConfig(
                agentId = base.agentId,
                agentName = doc.agentName.ifBlank { base.agentName },
                adminUid = doc.adminUid.trim().ifBlank { base.adminUid },
                stexApiKey = keysJson?.optString(K.payloadKeyStex, "")?.trim() ?: base.stexApiKey,
                mkApiKey = keysJson?.optString(K.payloadKeyMk, "")?.trim() ?: base.mkApiKey,
                slApiKey = keysJson?.optString(K.payloadKeySl, "")?.trim() ?: base.slApiKey,
                arzenApiKey = keysJson?.optString(K.payloadKeyArzen, "")?.trim() ?: base.arzenApiKey,
                stexActive = doc.stexActive && (keysJson?.optBoolean(K.payloadKeyStexOn, true) ?: true),
                mkActive = doc.mkActive && (keysJson?.optBoolean(K.payloadKeyMkOn, true) ?: true),
                slActive = doc.slActive && (keysJson?.optBoolean(K.payloadKeySlOn, true) ?: true),
                arzenActive = doc.arzenActive && (keysJson?.optBoolean(K.payloadKeyArzenOn, true) ?: true),
                channelMode = doc.channelMode.trim().ifBlank { base.channelMode },
                channelUrl = doc.channelUrl.trim().ifBlank { base.channelUrl },
                withdrawEnabled = doc.withdrawEnabled
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {}
    }

    private fun decodePayload(encodedBase64: String, agentId: String): String {
        val cipherBytes = Base64.decode(encodedBase64, Base64.DEFAULT)
        val keyBytes = ("${K.payloadPrefix}$agentId").toByteArray(Charsets.UTF_8)
        val out = ByteArray(cipherBytes.size)
        for (i in cipherBytes.indices) {
            val k = keyBytes[i % keyBytes.size].toInt() and 0xFF
            val mix = (i * 41 + 0x5D) and 0xFF
            out[i] = ((cipherBytes[i].toInt() and 0xFF) xor k xor mix).toByte()
        }
        return String(out, Charsets.UTF_8)
    }

    internal fun sanitizeHttpUrl(raw: String): String {
        val clean = raw.trim()
        if (clean.isEmpty()) return ""
        val lower = clean.lowercase()
        return if (lower.startsWith("http://") || lower.startsWith("https://")) clean else ""
    }

    internal fun resolveChannelUrl(
        agentMode: String,
        agentCustomUrl: String,
        globalSettings: AppSettingsDoc?
    ): String {
        val normalizedMode = agentMode.trim().uppercase()
        return when (normalizedMode) {
            K.modeNone -> ""
            K.modeCustom -> sanitizeHttpUrl(agentCustomUrl)
            else -> {
                if (globalSettings != null) {
                    if (globalSettings.channelEnabled) sanitizeHttpUrl(globalSettings.channelUrl) else ""
                } else {
                    Z.TELEGRAM_URL
                }
            }
        }
    }

    fun observeAgentLockStatus(
        db: FirebaseFirestore,
        agentId: String
    ): Flow<AgentLockStatus> = observeAgentLockStatus(
        context = null,
        db = db,
        agentId = agentId,
        adminUid = ""
    )

    fun observeAgentLockStatus(
        context: Context?,
        db: FirebaseFirestore,
        agentId: String,
        adminUid: String = ""
    ): Flow<AgentLockStatus> {
        val localConfig = context?.let { getConfig(it) }
        val effectiveAdminUid = adminUid.trim().ifBlank { localConfig?.adminUid?.trim().orEmpty() }

        val lockFlow: Flow<DocumentSnapshot?> = db.collection(K.colAgentLocks)
            .document(agentId)
            .snapshots()
            .map<DocumentSnapshot, DocumentSnapshot?> { it }

        val settingsFlow: Flow<AppSettingsDoc?> = if (effectiveAdminUid.isNotBlank()) {
            db.collection(K.colAppSettings)
                .document(effectiveAdminUid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            AppSettingsDoc::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { e ->
                    if (e is CancellationException) throw e
                    emit(null)
                }
        } else {
            flowOf(null)
        }

        return combine(lockFlow, settingsFlow) { snapshot, globalSettings ->
            if (snapshot == null || !snapshot.exists()) {
                AgentLockStatus.Blocked(
                    "অ্যাডমিন এই এজেন্ট অ্যাকাউন্টটি রিমুভ করেছেন। আপনার API ও অ্যাপ ব্যবহারের অ্যাক্সেস স্থায়ীভাবে বন্ধ করা হয়েছে।"
                )
            } else {
                val doc = snapshot.toObject(
                    AgentLockDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                val status = doc?.status?.trim()?.uppercase() ?: ""
                if (status == K.fldStatusActive) {
                    val remoteKeysJson = doc?.payload?.trim()?.takeIf { it.isNotEmpty() }?.let { enc ->
                        try {
                            JSONObject(decodePayload(enc, agentId))
                        } catch (_: Throwable) {
                            null
                        }
                    }
                    val liveStex = remoteKeysJson?.optString(K.payloadKeyStex, "")?.trim()
                        ?: localConfig?.stexApiKey.orEmpty()
                    val liveMk = remoteKeysJson?.optString(K.payloadKeyMk, "")?.trim()
                        ?: localConfig?.mkApiKey.orEmpty()
                    val liveSl = remoteKeysJson?.optString(K.payloadKeySl, "")?.trim()
                        ?: localConfig?.slApiKey.orEmpty()
                    val liveArzen = remoteKeysJson?.optString(K.payloadKeyArzen, "")?.trim()
                        ?: localConfig?.arzenApiKey.orEmpty()

                    val effectiveStexActive = (doc?.stexActive ?: true) &&
                        (remoteKeysJson?.optBoolean(K.payloadKeyStexOn, true) ?: true)
                    val effectiveMkActive = (doc?.mkActive ?: true) &&
                        (remoteKeysJson?.optBoolean(K.payloadKeyMkOn, true) ?: true)
                    val effectiveSlActive = (doc?.slActive ?: true) &&
                        (remoteKeysJson?.optBoolean(K.payloadKeySlOn, true) ?: true)
                    val effectiveArzenActive = (doc?.arzenActive ?: true) &&
                        (remoteKeysJson?.optBoolean(K.payloadKeyArzenOn, true) ?: true)

                    val effectiveMode = doc?.channelMode?.trim()?.ifBlank {
                        localConfig?.channelMode ?: K.modeGlobal
                    } ?: (localConfig?.channelMode ?: K.modeGlobal)
                    val effectiveCustomUrl = doc?.channelUrl?.trim()?.ifBlank {
                        localConfig?.channelUrl.orEmpty()
                    } ?: localConfig?.channelUrl.orEmpty()
                    val resolvedChannel = resolveChannelUrl(
                        agentMode = effectiveMode,
                        agentCustomUrl = effectiveCustomUrl,
                        globalSettings = globalSettings
                    )
                    val effectiveName = doc?.agentName?.ifBlank { "Agent" } ?: "Agent"
                    val effectiveWithdraw = doc?.withdrawEnabled ?: true
                    updateLiveConfig(
                        agentId = agentId,
                        agentName = effectiveName,
                        adminUid = effectiveAdminUid,
                        stexApiKey = liveStex,
                        mkApiKey = liveMk,
                        slApiKey = liveSl,
                        arzenApiKey = liveArzen,
                        stexActive = effectiveStexActive,
                        mkActive = effectiveMkActive,
                        slActive = effectiveSlActive,
                        arzenActive = effectiveArzenActive,
                        channelMode = effectiveMode,
                        channelUrl = effectiveCustomUrl,
                        withdrawEnabled = effectiveWithdraw
                    )
                    AgentLockStatus.Active(
                        agentName = effectiveName,
                        channelUrl = resolvedChannel,
                        stexApiKey = liveStex,
                        mkApiKey = liveMk,
                        slApiKey = liveSl,
                        arzenApiKey = liveArzen,
                        stexActive = effectiveStexActive,
                        mkActive = effectiveMkActive,
                        slActive = effectiveSlActive,
                        arzenActive = effectiveArzenActive,
                        withdrawEnabled = effectiveWithdraw
                    )
                } else {
                    AgentLockStatus.Blocked(
                        "অ্যাডমিন সাময়িকভাবে আপনার এজেন্ট অ্যাক্সেস ও API ব্লক করেছেন। অনুগ্রহ করে অ্যাডমিনের সাথে যোগাযোগ করুন।"
                    )
                }
            }
        }.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            handleFirestoreError(root, OperationType.GET, "${K.colAgentLocks}/$agentId")
            Log.w(TAG, "Error observing agent lock for $agentId", root)
            if (firestoreError?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                emit(
                    AgentLockStatus.Blocked(
                        "আপনার এজেন্ট লাইসেন্স যাচাই করা যায়নি অথবা অ্যাডমিন কর্তৃক অ্যাক্সেস বন্ধ করা হয়েছে।"
                    )
                )
            }
        }
    }
}
