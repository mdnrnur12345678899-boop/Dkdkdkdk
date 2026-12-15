package com.example.data

import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = try {
        Firebase.auth.currentUser
    } catch (_: Exception) {
        null
    }

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

@Keep
@IgnoreExtraProperties
data class UsedPhotoDoc(
    @DocumentId val id: String = "",
    val photoKey: String = "",
    val category: String = "male",
    val photoIndex: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BroadcastNoticeDoc(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val noticeSeqId: Long = 0L,
    val title: String = "",
    val message: String = "",
    val noticeType: String = "text",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toNoticeItem(): NoticeItem {
        val cleanTitle = title.trim()
        val cleanMsg = message.trim()
        val combinedText = when {
            cleanTitle.isNotEmpty() && cleanMsg.isNotEmpty() -> "$cleanTitle\n$cleanMsg"
            cleanMsg.isNotEmpty() -> cleanMsg
            else -> cleanTitle
        }
        val ts = createdAt?.seconds?.takeIf { it > 0L } ?: (noticeSeqId / 1000L)
        return NoticeItem(
            id = noticeSeqId,
            timeSec = ts,
            type = noticeType.ifBlank { "text" },
            text = combinedText
        )
    }
}

@Keep
@IgnoreExtraProperties
data class AppSettingsDoc(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val channelEnabled: Boolean = true,
    val channelUrl: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class AppControlStatus(
    val isEnabled: Boolean = true,
    val noticeMessage: String = FirebaseConfig.DEFAULT_OFF_NOTICE,
    val telegramUrl: String = FirebaseConfig.DEFAULT_TELEGRAM_URL
)

@Keep
@IgnoreExtraProperties
data class AppUpdateDoc(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val versionCode: Int = 0,
    val versionName: String = "",
    val apkUrl: String = "",
    val notes: String = "",
    val mandatory: Boolean = false
)

object FirebaseManager {

    fun getFirestore(context: Context): FirebaseFirestore {
        val appCtx = context.applicationContext
        if (FirebaseApp.getApps(appCtx).isEmpty()) {
            FirebaseApp.initializeApp(appCtx)
        }
        val dbId = appCtx.getString(R.string.firestore_database_id)
        return FirebaseFirestore.getInstance(dbId)
    }

    private fun currentUserIdOrNull(): String? = try {
        Firebase.auth.currentUser?.uid?.takeIf { it.isNotBlank() }
    } catch (_: Exception) {
        null
    }

    fun cacheResolvedChannelUrl(context: Context, url: String) {
        context.applicationContext.getSharedPreferences(K.prefCache, Context.MODE_PRIVATE).edit()
            .putString(K.kTelegramUrl, url.trim())
            .putBoolean(K.kChannelSet, true)
            .apply()
    }

    fun getCachedAppControlStatus(context: Context): AppControlStatus {
        val sp = context.getSharedPreferences(K.prefCache, Context.MODE_PRIVATE)
        val lock = AgentLockManager.getConfig(context)
        val cachedEnabled = if (lock.isLocked) sp.getBoolean(K.kAppEnabled, true) else true
        val resolvedTelegram = if (sp.getBoolean(K.kChannelSet, false)) {
            (sp.getString(K.kTelegramUrl, "") ?: "").trim()
        } else if (lock.isLocked && lock.channelMode.equals(K.modeNone, ignoreCase = true)) {
            ""
        } else if (lock.isLocked && lock.channelMode.equals(K.modeCustom, ignoreCase = true)) {
            AgentLockManager.sanitizeHttpUrl(lock.channelUrl)
        } else {
            FirebaseConfig.DEFAULT_TELEGRAM_URL
        }
        return AppControlStatus(
            isEnabled = cachedEnabled,
            noticeMessage = (sp.getString(K.kOffNotice, FirebaseConfig.DEFAULT_OFF_NOTICE)
                ?: FirebaseConfig.DEFAULT_OFF_NOTICE).ifBlank { FirebaseConfig.DEFAULT_OFF_NOTICE },
            telegramUrl = resolvedTelegram
        )
    }

    suspend fun fetchAppControlStatus(context: Context): AppControlStatus = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val lock = AgentLockManager.getConfig(appCtx)
        if (!lock.isLocked) {
            appCtx.getSharedPreferences(K.prefCache, Context.MODE_PRIVATE).edit()
                .putBoolean(K.kAppEnabled, true)
                .apply()
            return@withContext getCachedAppControlStatus(appCtx)
        }

        val path = "${K.colAgentLocks}/${lock.agentId}"
        try {
            val db = getFirestore(appCtx)
            val snap = db.collection(K.colAgentLocks).document(lock.agentId).get().await()
            val lockDoc = if (snap.exists()) {
                snap.toObject(
                    AgentLockDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            } else null

            val enabled = lockDoc?.status?.equals(K.fldStatusActive, ignoreCase = true) == true
            val effectiveAdminUid = lockDoc?.adminUid?.trim()?.ifBlank { lock.adminUid } ?: lock.adminUid
            val globalSettings = if (effectiveAdminUid.isNotBlank()) {
                try {
                    val sSnap = db.collection(K.colAppSettings).document(effectiveAdminUid).get().await()
                    if (sSnap.exists()) {
                        sSnap.toObject(
                            AppSettingsDoc::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                } catch (_: Exception) {
                    null
                }
            } else null

            val effectiveMode = lockDoc?.channelMode?.trim()?.ifBlank { lock.channelMode } ?: lock.channelMode
            val effectiveCustomUrl = lockDoc?.channelUrl?.trim()?.ifBlank { lock.channelUrl } ?: lock.channelUrl
            val resolvedChannel = AgentLockManager.resolveChannelUrl(
                agentMode = effectiveMode,
                agentCustomUrl = effectiveCustomUrl,
                globalSettings = globalSettings
            )

            val effectiveName = lockDoc?.agentName?.ifBlank { lock.agentName } ?: lock.agentName
            val effectiveWithdraw = lockDoc?.withdrawEnabled ?: lock.withdrawEnabled
            if (enabled) {
                val keysJson = AgentLockManager.decodePayloadKeys(lock.agentId, lockDoc?.payload.orEmpty())
                AgentLockManager.updateLiveConfig(
                    agentId = lock.agentId,
                    agentName = effectiveName,
                    adminUid = effectiveAdminUid,
                    stexApiKey = keysJson?.optString(K.payloadKeyStex, "")?.trim() ?: lock.stexApiKey,
                    mkApiKey = keysJson?.optString(K.payloadKeyMk, "")?.trim() ?: lock.mkApiKey,
                    slApiKey = keysJson?.optString(K.payloadKeySl, "")?.trim() ?: lock.slApiKey,
                    arzenApiKey = keysJson?.optString(K.payloadKeyArzen, "")?.trim() ?: lock.arzenApiKey,
                    stexActive = (lockDoc?.stexActive ?: true) &&
                        (keysJson?.optBoolean(K.payloadKeyStexOn, true) ?: true),
                    mkActive = (lockDoc?.mkActive ?: true) &&
                        (keysJson?.optBoolean(K.payloadKeyMkOn, true) ?: true),
                    slActive = (lockDoc?.slActive ?: true) &&
                        (keysJson?.optBoolean(K.payloadKeySlOn, true) ?: true),
                    arzenActive = (lockDoc?.arzenActive ?: true) &&
                        (keysJson?.optBoolean(K.payloadKeyArzenOn, true) ?: true),
                    channelMode = effectiveMode,
                    channelUrl = effectiveCustomUrl,
                    withdrawEnabled = effectiveWithdraw
                )
            }

            val notice = if (!snap.exists()) {
                "অ্যাডমিন এই এজেন্ট অ্যাকাউন্টটি রিমুভ করেছেন। আপনার API ও অ্যাপ ব্যবহারের অ্যাক্সেস বন্ধ করা হয়েছে।"
            } else if (!enabled) {
                "অ্যাডমিন সাময়িকভাবে আপনার এজেন্ট অ্যাক্সেস ও API ব্লক করেছেন।"
            } else {
                FirebaseConfig.DEFAULT_OFF_NOTICE
            }
            appCtx.getSharedPreferences(K.prefCache, Context.MODE_PRIVATE).edit()
                .putBoolean(K.kAppEnabled, enabled)
                .putString(K.kOffNotice, notice)
                .putString(K.kTelegramUrl, resolvedChannel)
                .putBoolean(K.kChannelSet, true)
                .apply()
            return@withContext AppControlStatus(
                isEnabled = enabled,
                noticeMessage = notice,
                telegramUrl = resolvedChannel
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "$path (agentId=${lock.agentId})")
        }
        getCachedAppControlStatus(appCtx)
    }

    private fun mapAgentNoticeSnap(doc: DocumentSnapshot): NoticeItem? {
        val seqId = (doc.get(K.fldNoticeSeqId) as? Number)?.toLong() ?: 0L
        if (seqId <= 0L) return null
        val rawTitle = doc.getString(K.fldTitle)?.trim().orEmpty()
        val rawMsg = doc.getString(K.fldMessage)?.trim().orEmpty()
        if (rawTitle.isEmpty() && rawMsg.isEmpty()) return null
        val displayTitle = if (rawTitle.isNotEmpty()) "[Agent] $rawTitle" else "[Agent Notice]"
        val combinedText = if (rawMsg.isNotEmpty()) "$displayTitle\n$rawMsg" else displayTitle
        val ts = doc.getTimestamp(K.fldCreatedAt, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?.seconds?.takeIf { it > 0L } ?: (seqId / 1000L)
        return NoticeItem(
            id = seqId,
            timeSec = ts,
            type = "text",
            text = combinedText
        )
    }

    private fun mapAgentFallbackNoticesDoc(snap: DocumentSnapshot): List<NoticeItem> {
        if (!snap.exists()) return emptyList()
        val rawItems = snap.get(K.fldNoticeItems) as? List<*> ?: return emptyList()
        return rawItems.mapNotNull { entry ->
            val map = entry as? Map<*, *> ?: return@mapNotNull null
            val seqId = (map[K.fldNoticeSeqId] as? Number)?.toLong() ?: 0L
            if (seqId <= 0L) return@mapNotNull null
            val rawTitle = (map[K.fldTitle] as? String)?.trim().orEmpty()
            val rawMsg = (map[K.fldMessage] as? String)?.trim().orEmpty()
            if (rawTitle.isEmpty() && rawMsg.isEmpty()) return@mapNotNull null
            val displayTitle = if (rawTitle.isNotEmpty()) "[Agent] $rawTitle" else "[Agent Notice]"
            val combinedText = if (rawMsg.isNotEmpty()) "$displayTitle\n$rawMsg" else displayTitle
            val ts = (map[K.fldCreatedAt] as? Number)?.toLong()?.takeIf { it > 0L } ?: (seqId / 1000L)
            NoticeItem(
                id = seqId,
                timeSec = ts,
                type = "text",
                text = combinedText
            )
        }
    }

    suspend fun fetchBroadcastNoticesOnce(context: Context): List<NoticeItem>? = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val lock = AgentLockManager.getConfig(appCtx)
        val filterAdminUid = if (lock.isLocked && lock.adminUid.isNotBlank()) lock.adminUid.trim() else ""
        val cleanAgentId = if (lock.isLocked && lock.agentId.isNotBlank()) lock.agentId.trim() else ""
        try {
            val db = getFirestore(appCtx)
            var anySuccess = false
            val adminList = try {
                val snap = db.collection(K.colBroadcastNotices)
                    .orderBy(K.fldNoticeSeqId, Query.Direction.DESCENDING)
                    .limit(50)
                    .get()
                    .await()
                anySuccess = true
                val docs = snap.toObjects(
                    BroadcastNoticeDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                docs.filter { doc ->
                    doc.noticeSeqId > 0L && (filterAdminUid.isEmpty() || doc.adminUid == filterAdminUid)
                }.map { it.toNoticeItem() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.LIST, K.colBroadcastNotices)
                emptyList()
            }

            val agentPrimaryList = if (cleanAgentId.isNotEmpty()) {
                try {
                    val agentSnap = db.collection(K.colAgents)
                        .document(cleanAgentId)
                        .collection(K.colAgentNotices)
                        .orderBy(K.fldNoticeSeqId, Query.Direction.DESCENDING)
                        .limit(50)
                        .get()
                        .await()
                    anySuccess = true
                    agentSnap.documents.mapNotNull { mapAgentNoticeSnap(it) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    handleFirestoreError(e, OperationType.LIST, "${K.colAgents}/$cleanAgentId/${K.colAgentNotices}")
                    emptyList()
                }
            } else {
                emptyList()
            }

            val agentFallbackList = if (cleanAgentId.isNotEmpty()) {
                try {
                    val fbSnap = db.collection(K.colAgents)
                        .document(cleanAgentId)
                        .collection(K.colAgentRates)
                        .document(K.docAgentNoticesFallback)
                        .get()
                        .await()
                    anySuccess = true
                    mapAgentFallbackNoticesDoc(fbSnap)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    emptyList()
                }
            } else {
                emptyList()
            }

            if (!anySuccess) null
            else (adminList + agentPrimaryList + agentFallbackList)
                .distinctBy { it.id }
                .sortedByDescending { it.id }
                .take(80)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, K.colBroadcastNotices)
            null
        }
    }

    fun observeBroadcastNotices(context: Context): Flow<List<NoticeItem>> {
        val appCtx = context.applicationContext
        val lock = AgentLockManager.getConfig(appCtx)
        val filterAdminUid = if (lock.isLocked && lock.adminUid.isNotBlank()) lock.adminUid.trim() else ""
        val cleanAgentId = if (lock.isLocked && lock.agentId.isNotBlank()) lock.agentId.trim() else ""
        return flow {
            val db = getFirestore(appCtx)
            val adminFlow: Flow<List<NoticeItem>> = db.collection(K.colBroadcastNotices)
                .orderBy(K.fldNoticeSeqId, Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snap ->
                    val docs = snap.toObjects(
                        BroadcastNoticeDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                    docs.filter { doc ->
                        doc.noticeSeqId > 0L && (filterAdminUid.isEmpty() || doc.adminUid == filterAdminUid)
                    }.map { it.toNoticeItem() }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, K.colBroadcastNotices)
                    emit(emptyList())
                }

            val agentPrimaryFlow: Flow<List<NoticeItem>> = if (cleanAgentId.isNotEmpty()) {
                db.collection(K.colAgents)
                    .document(cleanAgentId)
                    .collection(K.colAgentNotices)
                    .orderBy(K.fldNoticeSeqId, Query.Direction.DESCENDING)
                    .limit(50)
                    .snapshots()
                    .map { snap ->
                        snap.documents.mapNotNull { mapAgentNoticeSnap(it) }
                    }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        handleFirestoreError(
                            firestoreError ?: error,
                            OperationType.LIST,
                            "${K.colAgents}/$cleanAgentId/${K.colAgentNotices}"
                        )
                        emit(emptyList())
                    }
            } else {
                flowOf(emptyList())
            }

            val agentFallbackFlow: Flow<List<NoticeItem>> = if (cleanAgentId.isNotEmpty()) {
                db.collection(K.colAgents)
                    .document(cleanAgentId)
                    .collection(K.colAgentRates)
                    .document(K.docAgentNoticesFallback)
                    .snapshots()
                    .map { snap -> mapAgentFallbackNoticesDoc(snap) }
                    .catch { error ->
                        if (error is CancellationException) throw error
                        emit(emptyList())
                    }
            } else {
                flowOf(emptyList())
            }

            emitAll(
                combine(adminFlow, agentPrimaryFlow, agentFallbackFlow) { adminList, primaryList, fallbackList ->
                    (adminList + primaryList + fallbackList)
                        .distinctBy { it.id }
                        .sortedByDescending { it.id }
                        .take(80)
                }
            )
        }.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            handleFirestoreError(firestoreError ?: error, OperationType.LIST, K.colBroadcastNotices)
        }
    }

    private fun parseAppUpdateSnap(snap: DocumentSnapshot): AppUpdateDoc? {
        if (!snap.exists()) return null
        val versionCode = (snap.get(K.fldVersionCode) as? Number)?.toInt() ?: 0
        val versionName = snap.getString(K.fldVersionName)?.trim().orEmpty()
        val apkUrl = AgentLockManager.sanitizeHttpUrl(snap.getString(K.fldApkUrl).orEmpty())
        if (versionCode <= 0 || apkUrl.isEmpty()) return null
        return AppUpdateDoc(
            id = snap.id,
            adminUid = snap.getString(K.fldAdminUid)?.trim().orEmpty(),
            versionCode = versionCode,
            versionName = versionName.ifBlank { versionCode.toString() },
            apkUrl = apkUrl,
            notes = snap.getString(K.fldNotes)?.trim().orEmpty(),
            mandatory = snap.getBoolean(K.fldMandatory) ?: false
        )
    }

    fun observeAppUpdate(
        context: Context,
        adminUid: String,
        userUid: String = ""
    ): Flow<AppUpdateDoc?> {
        val cleanAdmin = adminUid.trim()
        val cleanUser = userUid.trim()
        if (cleanAdmin.isEmpty()) return flowOf(null)
        return flow {
            val db = getFirestore(context.applicationContext)
            val globalFlow = db.collection(K.colAppUpdates)
                .document(cleanAdmin)
                .snapshots()
                .map { snap -> parseAppUpdateSnap(snap) }
                .catch { e ->
                    if (e is CancellationException) throw e
                    emit(null)
                }

            val userFlow = if (cleanUser.isNotEmpty()) {
                db.collection(K.colAppUpdates)
                    .document(cleanAdmin)
                    .collection(K.colUserUpdates)
                    .document(cleanUser)
                    .snapshots()
                    .map { snap -> parseAppUpdateSnap(snap) }
                    .catch { e ->
                        if (e is CancellationException) throw e
                        emit(null)
                    }
            } else {
                flowOf(null)
            }

            val lock = AgentLockManager.getConfig(context.applicationContext)
            val fallbackFlow: Flow<AppUpdateDoc?> = if (lock.isLocked && lock.agentId.isNotBlank()) {
                db.collection(K.colAgents)
                    .document(lock.agentId)
                    .collection(K.colAgentRates)
                    .document("app_update")
                    .snapshots()
                    .map { snap -> parseAppUpdateSnap(snap) }
                    .catch { emit(null) }
            } else {
                flowOf(null)
            }

            emitAll(
                combine(globalFlow, userFlow, fallbackFlow) { globalDoc, userDoc, fbDoc ->
                    selectEffectiveAppUpdate(globalDoc ?: fbDoc, userDoc)
                }
            )
        }.catch { e ->
            if (e is CancellationException) throw e
            emit(null)
        }
    }

    internal fun selectEffectiveAppUpdate(
        globalDoc: AppUpdateDoc?,
        userDoc: AppUpdateDoc?
    ): AppUpdateDoc? {
        val validUser = userDoc?.takeIf { it.apkUrl.isNotBlank() && it.versionCode > 0 }
        val validGlobal = globalDoc?.takeIf { it.apkUrl.isNotBlank() && it.versionCode > 0 }
        return when {
            validUser != null && validGlobal != null -> {
                if (validUser.versionCode >= validGlobal.versionCode) validUser else validGlobal
            }
            validUser != null -> validUser
            else -> validGlobal
        }
    }

    suspend fun fetchAppUpdateOnce(context: Context, adminUid: String): AppUpdateDoc? = withContext(Dispatchers.IO) {
        val cleanAdmin = adminUid.trim()
        if (cleanAdmin.isEmpty()) return@withContext null
        try {
            val snap = getFirestore(context.applicationContext)
                .collection(K.colAppUpdates)
                .document(cleanAdmin)
                .get()
                .await()
            parseAppUpdateSnap(snap)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    enum class PhotoClaimStatus {
        CLAIMED,
        ALREADY_CLAIMED,
        ERROR_LOCAL_ONLY
    }

    suspend fun syncAllClaimedPhotoKeys(context: Context): Map<String, Set<Int>> = withContext(Dispatchers.IO) {
        val uid = currentUserIdOrNull() ?: return@withContext emptyMap()
        val path = "${K.colUsers}/$uid/${K.colUsedPhotos}"
        try {
            val db = getFirestore(context)
            val snap = db.collection(K.colUsers).document(uid).collection(K.colUsedPhotos).get().await()
            val grouped = mutableMapOf<String, MutableSet<Int>>()
            val items = snap.toObjects(UsedPhotoDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            for (item in items) {
                val cat = item.category.lowercase()
                val idx = item.photoIndex.toInt()
                if (cat.isNotEmpty() && idx in 0 until PpCategory.TOTAL_BUILTIN_PHOTOS) {
                    grouped.getOrPut(cat) { mutableSetOf() }.add(idx)
                }
            }
            return@withContext grouped
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            emptyMap()
        }
    }

    suspend fun releaseUnclaimedPhotoKey(context: Context, photoKey: String) = withContext(Dispatchers.IO) {
        val cleanKey = photoKey.trim()
        val uid = currentUserIdOrNull() ?: return@withContext
        if (cleanKey.isEmpty()) return@withContext
        val path = "${K.colUsers}/$uid/${K.colUsedPhotos}/$cleanKey"
        try {
            getFirestore(context).collection(K.colUsers).document(uid)
                .collection(K.colUsedPhotos).document(cleanKey)
                .delete()
                .await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
        }
    }

    suspend fun syncClaimedPhotoIndices(context: Context, categoryPrefix: String): Set<Int> {
        val prefix = categoryPrefix.trim().lowercase()
        if (prefix.isEmpty()) return emptySet()
        return syncAllClaimedPhotoKeys(context)[prefix] ?: emptySet()
    }

    suspend fun claimPhotoAtomically(context: Context, photoKey: String): PhotoClaimStatus = withContext(Dispatchers.IO) {
        val cleanKey = photoKey.trim()
        val uid = currentUserIdOrNull() ?: return@withContext PhotoClaimStatus.ERROR_LOCAL_ONLY
        val sep = cleanKey.lastIndexOf('_')
        if (sep <= 0 || sep >= cleanKey.length - 1) return@withContext PhotoClaimStatus.ERROR_LOCAL_ONLY
        val cat = cleanKey.substring(0, sep).lowercase()
        val idx = cleanKey.substring(sep + 1).toIntOrNull() ?: return@withContext PhotoClaimStatus.ERROR_LOCAL_ONLY
        if (cat !in setOf("male", "female", "nature") || idx !in 0 until PpCategory.TOTAL_BUILTIN_PHOTOS) {
            return@withContext PhotoClaimStatus.ERROR_LOCAL_ONLY
        }
        val path = "${K.colUsers}/$uid/${K.colUsedPhotos}/$cleanKey"
        try {
            val docRef = getFirestore(context).collection(K.colUsers).document(uid)
                .collection(K.colUsedPhotos).document(cleanKey)
            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                return@withContext PhotoClaimStatus.ALREADY_CLAIMED
            }
            val payload = mapOf(
                K.fldPhotoKey to cleanKey,
                K.fldCategory to cat,
                K.fldPhotoIndex to idx.toLong(),
                K.fldCreatedAt to FieldValue.serverTimestamp(),
                K.fldUpdatedAt to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            PhotoClaimStatus.CLAIMED
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            PhotoClaimStatus.ERROR_LOCAL_ONLY
        }
    }

    suspend fun isPhotoClaimed(context: Context, photoKey: String): Boolean = withContext(Dispatchers.IO) {
        val cleanKey = photoKey.trim()
        val uid = currentUserIdOrNull() ?: return@withContext false
        if (cleanKey.isEmpty()) return@withContext false
        val path = "${K.colUsers}/$uid/${K.colUsedPhotos}/$cleanKey"
        try {
            getFirestore(context).collection(K.colUsers).document(uid)
                .collection(K.colUsedPhotos).document(cleanKey)
                .get().await().exists()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            false
        }
    }

    suspend fun markPhotoClaimed(context: Context, photoKey: String) {
        claimPhotoAtomically(context, photoKey)
    }
}
