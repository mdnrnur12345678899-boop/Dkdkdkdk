package com.rc.admin.data

import android.content.Context
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import com.rc.admin.R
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
import java.util.UUID

enum class AdminOpType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write")
}

fun handleFirestoreError(exception: Throwable, operationType: AdminOpType, path: String?): String {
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
    Log.e("AdminFirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

class AdminRepository(private val context: Context) {

    private val db: FirebaseFirestore
        get() = FirebaseFirestore.getInstance(context.applicationContext.getString(R.string.firestore_database_id))

    private fun isValidHttpUrl(url: String): Boolean {
        val lower = url.trim().lowercase()
        return lower.startsWith("https://") || lower.startsWith("http://")
    }

    private fun normalizeChannelOverride(mode: String, rawUrl: String): Result<Pair<String, String>> {
        val cleanMode = when (mode.trim().uppercase()) {
            AdminAgentDoc.CHANNEL_MODE_CUSTOM -> AdminAgentDoc.CHANNEL_MODE_CUSTOM
            AdminAgentDoc.CHANNEL_MODE_NONE -> AdminAgentDoc.CHANNEL_MODE_NONE
            else -> AdminAgentDoc.CHANNEL_MODE_GLOBAL
        }
        val cleanUrl = rawUrl.trim()
        return when (cleanMode) {
            AdminAgentDoc.CHANNEL_MODE_CUSTOM -> {
                if (!isValidHttpUrl(cleanUrl)) {
                    Result.failure(IllegalArgumentException("কাস্টম চ্যানেল লিংক অবশ্যই https:// বা http:// দিয়ে শুরু হতে হবে।"))
                } else {
                    Result.success(cleanMode to cleanUrl)
                }
            }
            AdminAgentDoc.CHANNEL_MODE_NONE -> Result.success(cleanMode to "")
            else -> Result.success(cleanMode to "")
        }
    }

    fun observeAgents(adminUid: String): Flow<Result<List<AdminAgentDoc>>> {
        val path = "admins/$adminUid/agents"
        return flow {
            emitAll(
                db.collection("admins")
                    .document(adminUid)
                    .collection("agents")
                    .orderBy("updatedAt", Query.Direction.DESCENDING)
                    .snapshots()
                    .map { snapshot ->
                        val list = snapshot.toObjects(
                            AdminAgentDoc::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                        Result.success(list)
                    }
            )
        }.catch { e ->
            val firestoreError = generateSequence(e) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && e is CancellationException) throw e
            val root = firestoreError ?: e
            handleFirestoreError(root, AdminOpType.LIST, path)
            emit(Result.failure(root))
        }
    }

    suspend fun createAgent(
        adminUid: String,
        agentName: String,
        stexApiKey: String,
        mkApiKey: String,
        slApiKey: String,
        arzenApiKey: String,
        channelMode: String = AdminAgentDoc.CHANNEL_MODE_GLOBAL,
        channelUrl: String = "",
        username: String = "",
        password: String = "",
        withdrawEnabled: Boolean = true,
        stexActive: Boolean = true,
        mkActive: Boolean = true,
        slActive: Boolean = true,
        arzenActive: Boolean = true
    ): Result<AdminAgentDoc> = withContext(Dispatchers.IO) {
        val cleanName = agentName.trim()
        if (cleanName.length !in 2..40) {
            return@withContext Result.failure(IllegalArgumentException("এজেন্টের নাম ২ থেকে ৪০ অক্ষরের মধ্যে হতে হবে।"))
        }
        val cleanUser = username.trim().lowercase()
        if (cleanUser.isNotEmpty() && cleanUser.length !in 2..40) {
            return@withContext Result.failure(IllegalArgumentException("এজেন্ট ইউজারনেম ২ থেকে ৪০ অক্ষরের মধ্যে হতে হবে।"))
        }
        val channelPair = normalizeChannelOverride(channelMode, channelUrl).getOrElse {
            return@withContext Result.failure(it)
        }
        val cleanStex = stexApiKey.trim()
        val cleanMk = mkApiKey.trim()
        val cleanSl = slApiKey.trim()
        val cleanArzen = arzenApiKey.trim()
        val effStexOn = stexActive && cleanStex.isNotBlank()
        val effMkOn = mkActive && cleanMk.isNotBlank()
        val effSlOn = slActive && cleanSl.isNotBlank()
        val effArzenOn = arzenActive && cleanArzen.isNotBlank()

        val agentId = "ag_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val agentPath = "admins/$adminUid/agents/$agentId"
        try {
            if (cleanUser.isNotEmpty()) {
                val dupSnap = db.collection("agent_locks")
                    .whereEqualTo("username", cleanUser)
                    .limit(5)
                    .get()
                    .await()
                if (dupSnap.documents.any { it.id != agentId }) {
                    return@withContext Result.failure(
                        IllegalStateException("এই ইউজারনেমটি (@$cleanUser) অন্য এজেন্ট ব্যবহার করছে। আলাদা ইউজারনেম দিন।")
                    )
                }
            }
            val agentRef = db.collection("admins").document(adminUid)
                .collection("agents").document(agentId)
            val lockRef = db.collection("agent_locks").document(agentId)

            val hashed = if (password.isNotBlank()) PasswordHasher.hashNewPassword(password) else null

            val agentPayload = mutableMapOf<String, Any?>(
                "adminUid" to adminUid,
                "agentName" to cleanName,
                "stexApiKey" to cleanStex,
                "mkApiKey" to cleanMk,
                "slApiKey" to cleanSl,
                "arzenApiKey" to cleanArzen,
                "status" to AdminAgentDoc.STATUS_ACTIVE,
                "portalStatus" to AdminAgentDoc.STATUS_ACTIVE,
                "channelMode" to channelPair.first,
                "channelUrl" to channelPair.second,
                "username" to cleanUser,
                "withdrawEnabled" to withdrawEnabled,
                "stexActive" to effStexOn,
                "mkActive" to effMkOn,
                "slActive" to effSlOn,
                "arzenActive" to effArzenOn,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (hashed != null) {
                agentPayload["passwordSalt"] = hashed.saltBase64
                agentPayload["passwordHash"] = hashed.hashBase64
            }

            val encodedPayload = com.rc.admin.apk.AgentApkBuilder.encodePayload(
                stex = cleanStex,
                mk = cleanMk,
                sl = cleanSl,
                arzen = cleanArzen,
                agentId = agentId,
                channelMode = channelPair.first,
                channelUrl = channelPair.second,
                withdrawEnabled = withdrawEnabled,
                stexOn = effStexOn,
                mkOn = effMkOn,
                slOn = effSlOn,
                arzenOn = effArzenOn
            )
            val lockPayload = mutableMapOf<String, Any?>(
                "adminUid" to adminUid,
                "agentName" to cleanName,
                "status" to AdminAgentDoc.STATUS_ACTIVE,
                "portalStatus" to AdminAgentDoc.STATUS_ACTIVE,
                "channelMode" to channelPair.first,
                "channelUrl" to channelPair.second,
                "username" to cleanUser,
                "withdrawEnabled" to withdrawEnabled,
                "stexActive" to effStexOn,
                "mkActive" to effMkOn,
                "slActive" to effSlOn,
                "arzenActive" to effArzenOn,
                "payload" to encodedPayload,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (hashed != null) {
                lockPayload["passwordSalt"] = hashed.saltBase64
                lockPayload["passwordHash"] = hashed.hashBase64
            }

            db.runBatch { batch ->
                batch.set(agentRef, agentPayload)
                batch.set(lockRef, lockPayload)
            }.await()

            Result.success(
                AdminAgentDoc(
                    id = agentId,
                    adminUid = adminUid,
                    agentName = cleanName,
                    stexApiKey = cleanStex,
                    mkApiKey = cleanMk,
                    slApiKey = cleanSl,
                    arzenApiKey = cleanArzen,
                    status = AdminAgentDoc.STATUS_ACTIVE,
                    portalStatus = AdminAgentDoc.STATUS_ACTIVE,
                    channelMode = channelPair.first,
                    channelUrl = channelPair.second,
                    username = cleanUser,
                    passwordSalt = hashed?.saltBase64 ?: "",
                    passwordHash = hashed?.hashBase64 ?: "",
                    withdrawEnabled = withdrawEnabled,
                    stexActive = effStexOn,
                    mkActive = effMkOn,
                    slActive = effSlOn,
                    arzenActive = effArzenOn
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, AdminOpType.CREATE, agentPath)
            Result.failure(e)
        }
    }

    suspend fun updateAgent(
        adminUid: String,
        agentId: String,
        agentName: String,
        stexApiKey: String,
        mkApiKey: String,
        slApiKey: String,
        arzenApiKey: String,
        channelMode: String = AdminAgentDoc.CHANNEL_MODE_GLOBAL,
        channelUrl: String = "",
        username: String = "",
        password: String = "",
        withdrawEnabled: Boolean = true,
        stexActive: Boolean = true,
        mkActive: Boolean = true,
        slActive: Boolean = true,
        arzenActive: Boolean = true
    ): Result<AdminAgentDoc> = withContext(Dispatchers.IO) {
        val cleanName = agentName.trim()
        if (cleanName.length !in 2..40) {
            return@withContext Result.failure(IllegalArgumentException("এজেন্টের নাম ২ থেকে ৪০ অক্ষরের মধ্যে হতে হবে।"))
        }
        val cleanUser = username.trim().lowercase()
        if (cleanUser.isNotEmpty() && cleanUser.length !in 2..40) {
            return@withContext Result.failure(IllegalArgumentException("এজেন্ট ইউজারনেম ২ থেকে ৪০ অক্ষরের মধ্যে হতে হবে।"))
        }
        val channelPair = normalizeChannelOverride(channelMode, channelUrl).getOrElse {
            return@withContext Result.failure(it)
        }
        val cleanStex = stexApiKey.trim()
        val cleanMk = mkApiKey.trim()
        val cleanSl = slApiKey.trim()
        val cleanArzen = arzenApiKey.trim()
        val effStexOn = stexActive && cleanStex.isNotBlank()
        val effMkOn = mkActive && cleanMk.isNotBlank()
        val effSlOn = slActive && cleanSl.isNotBlank()
        val effArzenOn = arzenActive && cleanArzen.isNotBlank()
        val agentPath = "admins/$adminUid/agents/$agentId"

        try {
            if (cleanUser.isNotEmpty()) {
                val dupSnap = db.collection("agent_locks")
                    .whereEqualTo("username", cleanUser)
                    .limit(5)
                    .get()
                    .await()
                if (dupSnap.documents.any { it.id != agentId }) {
                    return@withContext Result.failure(
                        IllegalStateException("এই ইউজারনেমটি (@$cleanUser) অন্য এজেন্ট ব্যবহার করছে। আলাদা ইউজারনেম দিন।")
                    )
                }
            }
            val agentRef = db.collection("admins").document(adminUid)
                .collection("agents").document(agentId)
            val lockRef = db.collection("agent_locks").document(agentId)

            val hashed = if (password.isNotBlank()) PasswordHasher.hashNewPassword(password) else null

            val agentUpdates = mutableMapOf<String, Any?>(
                "agentName" to cleanName,
                "stexApiKey" to cleanStex,
                "mkApiKey" to cleanMk,
                "slApiKey" to cleanSl,
                "arzenApiKey" to cleanArzen,
                "channelMode" to channelPair.first,
                "channelUrl" to channelPair.second,
                "username" to cleanUser,
                "withdrawEnabled" to withdrawEnabled,
                "stexActive" to effStexOn,
                "mkActive" to effMkOn,
                "slActive" to effSlOn,
                "arzenActive" to effArzenOn,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (hashed != null) {
                agentUpdates["passwordSalt"] = hashed.saltBase64
                agentUpdates["passwordHash"] = hashed.hashBase64
            }

            val encodedPayload = com.rc.admin.apk.AgentApkBuilder.encodePayload(
                stex = cleanStex,
                mk = cleanMk,
                sl = cleanSl,
                arzen = cleanArzen,
                agentId = agentId,
                channelMode = channelPair.first,
                channelUrl = channelPair.second,
                withdrawEnabled = withdrawEnabled,
                stexOn = effStexOn,
                mkOn = effMkOn,
                slOn = effSlOn,
                arzenOn = effArzenOn
            )
            val lockUpdates = mutableMapOf<String, Any?>(
                "agentName" to cleanName,
                "channelMode" to channelPair.first,
                "channelUrl" to channelPair.second,
                "username" to cleanUser,
                "withdrawEnabled" to withdrawEnabled,
                "stexActive" to effStexOn,
                "mkActive" to effMkOn,
                "slActive" to effSlOn,
                "arzenActive" to effArzenOn,
                "payload" to encodedPayload,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (hashed != null) {
                lockUpdates["passwordSalt"] = hashed.saltBase64
                lockUpdates["passwordHash"] = hashed.hashBase64
            }

            db.runBatch { batch ->
                batch.set(agentRef, agentUpdates, com.google.firebase.firestore.SetOptions.merge())
                batch.set(lockRef, lockUpdates, com.google.firebase.firestore.SetOptions.merge())
            }.await()

            Result.success(
                AdminAgentDoc(
                    id = agentId,
                    adminUid = adminUid,
                    agentName = cleanName,
                    stexApiKey = cleanStex,
                    mkApiKey = cleanMk,
                    slApiKey = cleanSl,
                    arzenApiKey = cleanArzen,
                    status = AdminAgentDoc.STATUS_ACTIVE,
                    portalStatus = AdminAgentDoc.STATUS_ACTIVE,
                    channelMode = channelPair.first,
                    channelUrl = channelPair.second,
                    username = cleanUser,
                    passwordSalt = hashed?.saltBase64 ?: "",
                    passwordHash = hashed?.hashBase64 ?: "",
                    withdrawEnabled = withdrawEnabled,
                    stexActive = effStexOn,
                    mkActive = effMkOn,
                    slActive = effSlOn,
                    arzenActive = effArzenOn
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, AdminOpType.UPDATE, agentPath)
            Result.failure(e)
        }
    }

    suspend fun setAgentPanelStates(
        adminUid: String,
        agent: AdminAgentDoc,
        stexActive: Boolean,
        mkActive: Boolean,
        slActive: Boolean,
        arzenActive: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val effStexOn = stexActive && agent.stexApiKey.isNotBlank()
        val effMkOn = mkActive && agent.mkApiKey.isNotBlank()
        val effSlOn = slActive && agent.slApiKey.isNotBlank()
        val effArzenOn = arzenActive && agent.arzenApiKey.isNotBlank()
        val agentPath = "admins/$adminUid/agents/${agent.id}"
        try {
            val agentRef = db.collection("admins").document(adminUid)
                .collection("agents").document(agent.id)
            val lockRef = db.collection("agent_locks").document(agent.id)
            val encodedPayload = com.rc.admin.apk.AgentApkBuilder.encodePayload(
                stex = agent.stexApiKey,
                mk = agent.mkApiKey,
                sl = agent.slApiKey,
                arzen = agent.arzenApiKey,
                agentId = agent.id,
                channelMode = agent.channelMode,
                channelUrl = agent.channelUrl,
                withdrawEnabled = agent.withdrawEnabled,
                stexOn = effStexOn,
                mkOn = effMkOn,
                slOn = effSlOn,
                arzenOn = effArzenOn
            )
            val agentUpdates = mapOf(
                "stexActive" to effStexOn,
                "mkActive" to effMkOn,
                "slActive" to effSlOn,
                "arzenActive" to effArzenOn,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val lockUpdates = mapOf(
                "stexActive" to effStexOn,
                "mkActive" to effMkOn,
                "slActive" to effSlOn,
                "arzenActive" to effArzenOn,
                "payload" to encodedPayload,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.runBatch { batch ->
                batch.set(agentRef, agentUpdates, com.google.firebase.firestore.SetOptions.merge())
                batch.set(lockRef, lockUpdates, com.google.firebase.firestore.SetOptions.merge())
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, AdminOpType.UPDATE, agentPath)
            Result.failure(e)
        }
    }

    suspend fun setAgentBlockStates(
        adminUid: String,
        agentId: String,
        blockWorkerApp: Boolean,
        blockAgentPortal: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val newAppStatus = if (blockWorkerApp) AdminAgentDoc.STATUS_BLOCKED else AdminAgentDoc.STATUS_ACTIVE
        val newPortalStatus = if (blockAgentPortal) AdminAgentDoc.STATUS_BLOCKED else AdminAgentDoc.STATUS_ACTIVE
        val agentPath = "admins/$adminUid/agents/$agentId"
        try {
            val agentRef = db.collection("admins").document(adminUid)
                .collection("agents").document(agentId)
            val lockRef = db.collection("agent_locks").document(agentId)

            val updates = mapOf(
                "status" to newAppStatus,
                "portalStatus" to newPortalStatus,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.runBatch { batch ->
                batch.set(agentRef, updates, com.google.firebase.firestore.SetOptions.merge())
                batch.set(lockRef, updates, com.google.firebase.firestore.SetOptions.merge())
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, AdminOpType.UPDATE, agentPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAgent(
        adminUid: String,
        agentId: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val agentPath = "admins/$adminUid/agents/$agentId"
        try {
            val agentRef = db.collection("admins").document(adminUid)
                .collection("agents").document(agentId)
            val lockRef = db.collection("agent_locks").document(agentId)

            db.runBatch { batch ->
                batch.delete(agentRef)
                batch.delete(lockRef)
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, AdminOpType.DELETE, agentPath)
            Result.failure(e)
        }
    }

    fun observeBroadcastNotices(adminUid: String): Flow<Result<List<BroadcastNoticeDoc>>> {
        val path = "broadcast_notices"
        return flow {
            emitAll(
                db.collection("broadcast_notices")
                    .orderBy("noticeSeqId", Query.Direction.DESCENDING)
                    .limit(50)
                    .snapshots()
                    .map { snap ->
                        val items = snap.toObjects(
                            BroadcastNoticeDoc::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ).filter { it.adminUid == adminUid }
                        Result.success(items)
                    }
            )
        }.catch { e ->
            val firestoreError = generateSequence(e) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && e is CancellationException) throw e
            val root = firestoreError ?: e
            handleFirestoreError(root, AdminOpType.LIST, path)
            emit(Result.failure(root))
        }
    }

    suspend fun sendBroadcastNotice(
        adminUid: String,
        title: String,
        message: String
    ): Result<BroadcastNoticeDoc> = withContext(Dispatchers.IO) {
        val cleanTitle = title.trim()
        val cleanMessage = message.trim()
        if (cleanTitle.length > 120) {
            return@withContext Result.failure(IllegalArgumentException("নোটিশ টাইটেল সর্বোচ্চ ১২০ অক্ষরের হতে হবে।"))
        }
        if (cleanMessage.isEmpty() || cleanMessage.length > 2000) {
            return@withContext Result.failure(IllegalArgumentException("নোটিশ বার্তা ১ থেকে ২০০০ অক্ষরের মধ্যে হতে হবে।"))
        }
        val noticeId = "nt_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val seqId = System.currentTimeMillis()
        val path = "broadcast_notices/$noticeId"
        try {
            val payload = mapOf(
                "adminUid" to adminUid,
                "noticeSeqId" to seqId,
                "title" to cleanTitle,
                "message" to cleanMessage,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("broadcast_notices").document(noticeId).set(payload).await()
            Result.success(
                BroadcastNoticeDoc(
                    id = noticeId,
                    adminUid = adminUid,
                    noticeSeqId = seqId,
                    title = cleanTitle,
                    message = cleanMessage,
                    noticeType = "text"
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, AdminOpType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteBroadcastNotice(noticeId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val path = "broadcast_notices/$noticeId"
        try {
            db.collection("broadcast_notices").document(noticeId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, AdminOpType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeChannelSettings(adminUid: String): Flow<Result<AppSettingsDoc?>> {
        val path = "app_settings/$adminUid"
        return flow {
            emitAll(
                db.collection("app_settings")
                    .document(adminUid)
                    .snapshots()
                    .map { snap ->
                        val doc = if (snap.exists()) {
                            snap.toObject(
                                AppSettingsDoc::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )
                        } else null
                        Result.success(doc)
                    }
            )
        }.catch { e ->
            val firestoreError = generateSequence(e) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && e is CancellationException) throw e
            val root = firestoreError ?: e
            handleFirestoreError(root, AdminOpType.GET, path)
            emit(Result.failure(root))
        }
    }

    suspend fun saveChannelSettings(
        adminUid: String,
        channelEnabled: Boolean,
        channelUrl: String
    ): Result<AppSettingsDoc> = withContext(Dispatchers.IO) {
        val cleanUrl = if (channelEnabled) channelUrl.trim() else ""
        if (channelEnabled && !isValidHttpUrl(cleanUrl)) {
            return@withContext Result.failure(IllegalArgumentException("চ্যানেল লিংক অবশ্যই https:// বা http:// দিয়ে শুরু হতে হবে।"))
        }
        val path = "app_settings/$adminUid"
        try {
            val docRef = db.collection("app_settings").document(adminUid)
            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                docRef.update(
                    mapOf(
                        "channelEnabled" to channelEnabled,
                        "channelUrl" to cleanUrl,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "adminUid" to adminUid,
                        "channelEnabled" to channelEnabled,
                        "channelUrl" to cleanUrl,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(
                AppSettingsDoc(
                    id = adminUid,
                    adminUid = adminUid,
                    channelEnabled = channelEnabled,
                    channelUrl = cleanUrl
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, AdminOpType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeAdminCredentials(adminUid: String): Flow<Result<AdminCredentialsDoc?>> {
        val path = "admins/$adminUid/security/credentials"
        return flow {
            emitAll(
                db.collection("admins")
                    .document(adminUid)
                    .collection("security")
                    .document("credentials")
                    .snapshots()
                    .map { snapshot ->
                        if (!snapshot.exists()) {
                            Result.success(null)
                        } else {
                            val doc = snapshot.toObject(
                                AdminCredentialsDoc::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )
                            Result.success(doc)
                        }
                    }
            )
        }.catch { e ->
            val firestoreError = generateSequence(e) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && e is CancellationException) throw e
            val root = firestoreError ?: e
            handleFirestoreError(root, AdminOpType.GET, path)
            emit(Result.failure(root))
        }
    }

    suspend fun claimAdminCredentials(
        adminUid: String,
        username: String,
        password: String
    ): Result<AdminCredentialsDoc> = withContext(Dispatchers.IO) {
        val cleanUser = username.trim()
        if (cleanUser.length !in 2..40) {
            return@withContext Result.failure(IllegalArgumentException("ইউজারনেম ২ থেকে ৪০ অক্ষরের মধ্যে হতে হবে।"))
        }
        if (password.length < 6) {
            return@withContext Result.failure(IllegalArgumentException("পাসওয়ার্ড কমপক্ষে ৬ অক্ষরের হতে হবে।"))
        }

        val path = "admins/$adminUid/security/credentials"
        try {
            val docRef = db.collection("admins").document(adminUid)
                .collection("security").document("credentials")
            val existing = docRef.get().await()
            if (existing.exists()) {
                return@withContext Result.failure(IllegalStateException("এই অ্যাডমিন অ্যাকাউন্টে ইতিমধ্যেই লগইন পাসওয়ার্ড সেট করা আছে।"))
            }

            val hashed = PasswordHasher.hashNewPassword(password)
            val payload = mapOf(
                "adminUid" to adminUid,
                "username" to cleanUser,
                "passwordSalt" to hashed.saltBase64,
                "passwordHash" to hashed.hashBase64,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(
                AdminCredentialsDoc(
                    id = "credentials",
                    adminUid = adminUid,
                    username = cleanUser,
                    passwordSalt = hashed.saltBase64,
                    passwordHash = hashed.hashBase64
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, AdminOpType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateAdminCredentials(
        adminUid: String,
        newUsername: String,
        newPassword: String
    ): Result<AdminCredentialsDoc> = withContext(Dispatchers.IO) {
        val cleanUser = newUsername.trim()
        if (cleanUser.length !in 2..40) {
            return@withContext Result.failure(IllegalArgumentException("ইউজারনেম ২ থেকে ৪০ অক্ষরের মধ্যে হতে হবে।"))
        }
        if (newPassword.length < 6) {
            return@withContext Result.failure(IllegalArgumentException("নতুন পাসওয়ার্ড কমপক্ষে ৬ অক্ষরের হতে হবে।"))
        }

        val path = "admins/$adminUid/security/credentials"
        try {
            val docRef = db.collection("admins").document(adminUid)
                .collection("security").document("credentials")
            val hashed = PasswordHasher.hashNewPassword(newPassword)
            docRef.update(
                mapOf(
                    "username" to cleanUser,
                    "passwordSalt" to hashed.saltBase64,
                    "passwordHash" to hashed.hashBase64,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(
                AdminCredentialsDoc(
                    id = "credentials",
                    adminUid = adminUid,
                    username = cleanUser,
                    passwordSalt = hashed.saltBase64,
                    passwordHash = hashed.hashBase64
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, AdminOpType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeAppUpdate(adminUid: String): Flow<Result<AppUpdateDoc?>> {
        val path = "app_updates/$adminUid"
        return flow {
            emitAll(
                db.collection("app_updates")
                    .document(adminUid)
                    .snapshots()
                    .map { snap ->
                        val doc = if (snap.exists()) {
                            snap.toObject(
                                AppUpdateDoc::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )
                        } else null
                        Result.success(doc)
                    }
            )
        }.catch { e ->
            val firestoreError = generateSequence(e) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && e is CancellationException) throw e
            val root = firestoreError ?: e
            handleFirestoreError(root, AdminOpType.GET, path)
            emit(Result.failure(root))
        }
    }

    suspend fun publishAppUpdate(
        adminUid: String,
        versionCode: Int,
        versionName: String,
        apkUrl: String,
        notes: String,
        mandatory: Boolean
    ): Result<AppUpdateDoc> = withContext(Dispatchers.IO) {
        val cleanVerName = versionName.trim()
        val cleanUrl = apkUrl.trim()
        val cleanNotes = notes.trim()
        if (versionCode <= 0) {
            return@withContext Result.failure(IllegalArgumentException("Version Code অবশ্যই ১ বা তার বেশি হতে হবে।"))
        }
        if (cleanVerName.isEmpty() || cleanVerName.length > 40) {
            return@withContext Result.failure(IllegalArgumentException("Version Name ১ থেকে ৪০ অক্ষরের মধ্যে হতে হবে।"))
        }
        if (cleanUrl.length !in 10..1024 || !isValidHttpUrl(cleanUrl)) {
            return@withContext Result.failure(IllegalArgumentException("সঠিক APK Download URL দিন (https:// বা http://)।"))
        }
        if (cleanNotes.length > 1000) {
            return@withContext Result.failure(IllegalArgumentException("আপডেট নোট সর্বোচ্চ ১০০০ অক্ষরের হতে হবে।"))
        }

        val path = "app_updates/$adminUid"
        var primaryOk = false
        var lastErr: Exception? = null
        try {
            val docRef = db.collection("app_updates").document(adminUid)
            docRef.set(
                mapOf(
                    "adminUid" to adminUid,
                    "versionCode" to versionCode,
                    "versionName" to cleanVerName,
                    "apkUrl" to cleanUrl,
                    "notes" to cleanNotes,
                    "mandatory" to mandatory,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
            primaryOk = true
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            lastErr = e
        }

        // Dual fallback: Also write update to all managed agents so update succeeds even before custom Firestore rules are applied
        try {
            val agentsSnap = db.collection("admins")
                .document(adminUid)
                .collection("agents")
                .get()
                .await()
            val updatePayload = mapOf(
                "adminUid" to adminUid,
                "versionCode" to versionCode,
                "versionName" to cleanVerName,
                "apkUrl" to cleanUrl,
                "notes" to cleanNotes,
                "mandatory" to mandatory,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            for (agentDoc in agentsSnap.documents) {
                try {
                    db.collection("agents")
                        .document(agentDoc.id)
                        .collection("rates")
                        .document("app_update")
                        .set(updatePayload, SetOptions.merge())
                        .await()
                    primaryOk = true
                } catch (_: Exception) {}
            }
        } catch (_: Exception) {}

        if (primaryOk) {
            Result.success(
                AppUpdateDoc(
                    id = adminUid,
                    adminUid = adminUid,
                    versionCode = versionCode,
                    versionName = cleanVerName,
                    apkUrl = cleanUrl,
                    notes = cleanNotes,
                    mandatory = mandatory
                )
            )
        } else {
            handleFirestoreError(lastErr ?: IllegalStateException("পাবলিশ করা যায়নি"), AdminOpType.WRITE, path)
            Result.failure(lastErr ?: IllegalStateException("পাবলিশ করা যায়নি। ফায়ারবেস রুলসে app_updates কালেকশন যোগ করুন।"))
        }
    }

    suspend fun clearAppUpdate(adminUid: String): Result<Unit> = withContext(Dispatchers.IO) {
        val path = "app_updates/$adminUid"
        try {
            db.collection("app_updates").document(adminUid).delete().await()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
        }
        try {
            val agentsSnap = db.collection("admins")
                .document(adminUid)
                .collection("agents")
                .get()
                .await()
            for (agentDoc in agentsSnap.documents) {
                try {
                    db.collection("agents")
                        .document(agentDoc.id)
                        .collection("rates")
                        .document("app_update")
                        .delete()
                        .await()
                } catch (_: Exception) {}
            }
        } catch (_: Exception) {}
        Result.success(Unit)
    }

    private fun mapAgentUserDoc(doc: DocumentSnapshot, agent: AdminAgentDoc): AdminAgentUserDoc {
        val uid = doc.getString("userUid")?.takeIf { it.isNotBlank() } ?: doc.id
        return AdminAgentUserDoc(
            userUid = uid,
            userName = doc.getString("userName")?.takeIf { it.isNotBlank() } ?: uid,
            agentId = doc.getString("agentId")?.takeIf { it.isNotBlank() } ?: agent.id,
            agentName = agent.agentName,
            balance = (doc.get("balance") as? Number)?.toDouble() ?: 0.0,
            totalEarned = (doc.get("totalEarned") as? Number)?.toDouble() ?: 0.0,
            totalWithdrawn = (doc.get("totalWithdrawn") as? Number)?.toDouble() ?: 0.0,
            totalOtps = (doc.get("totalOtps") as? Number)?.toLong() ?: 0L,
            customRate = (doc.get("customRate") as? Number)?.toDouble(),
            isBlocked = doc.getBoolean("isBlocked") ?: false,
            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    fun observeUsersForAgents(agents: List<AdminAgentDoc>): Flow<Result<List<AdminAgentUserDoc>>> {
        if (agents.isEmpty()) return flowOf(Result.success(emptyList()))
        val perAgentFlows = agents.map { agent ->
            db.collection("agents")
                .document(agent.id)
                .collection("users")
                .limit(300)
                .snapshots()
                .map { snap -> snap.documents.map { doc -> mapAgentUserDoc(doc, agent) } }
                .catch { e ->
                    if (e is CancellationException) throw e
                    handleFirestoreError(e, AdminOpType.LIST, "agents/${agent.id}/users")
                    emit(emptyList())
                }
        }
        return combine(perAgentFlows) { arrays ->
            Result.success(arrays.flatMap { it })
        }.catch { e ->
            if (e is CancellationException) throw e
            emit(Result.failure(e))
        }
    }

    suspend fun setAgentUserBlocked(
        agentId: String,
        userUid: String,
        blocked: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanAgent = agentId.trim()
        val cleanUid = userUid.trim()
        if (cleanAgent.isEmpty() || cleanUid.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("ইউজার বা এজেন্ট তথ্য পাওয়া যায়নি।"))
        }
        val path = "agents/$cleanAgent/users/$cleanUid"
        try {
            db.collection("agents")
                .document(cleanAgent)
                .collection("users")
                .document(cleanUid)
                .set(
                    mapOf(
                        "userUid" to cleanUid,
                        "agentId" to cleanAgent,
                        "isBlocked" to blocked,
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, AdminOpType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeUserAppUpdates(adminUid: String): Flow<Result<Map<String, AppUpdateDoc>>> {
        val path = "app_updates/$adminUid/user_updates"
        return flow {
            emitAll(
                db.collection("app_updates")
                    .document(adminUid)
                    .collection("user_updates")
                    .snapshots()
                    .map { snap ->
                        val mapped = snap.documents.mapNotNull { doc ->
                            val parsed = doc.toObject(
                                AppUpdateDoc::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            ) ?: return@mapNotNull null
                            doc.id to parsed.copy(id = doc.id)
                        }.toMap()
                        Result.success(mapped)
                    }
            )
        }.catch { e ->
            val firestoreError = generateSequence(e) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && e is CancellationException) throw e
            val root = firestoreError ?: e
            handleFirestoreError(root, AdminOpType.LIST, path)
            emit(Result.failure(root))
        }
    }

    suspend fun publishUserAppUpdate(
        adminUid: String,
        userUid: String,
        versionCode: Int,
        versionName: String,
        apkUrl: String,
        notes: String,
        mandatory: Boolean
    ): Result<AppUpdateDoc> = withContext(Dispatchers.IO) {
        val cleanUid = userUid.trim()
        val cleanVerName = versionName.trim()
        val cleanUrl = apkUrl.trim()
        val cleanNotes = notes.trim()
        if (cleanUid.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("ইউজার আইডি পাওয়া যায়নি।"))
        }
        if (versionCode <= 0) {
            return@withContext Result.failure(IllegalArgumentException("Version Code অবশ্যই ১ বা তার বেশি হতে হবে।"))
        }
        if (cleanVerName.isEmpty() || cleanVerName.length > 40) {
            return@withContext Result.failure(IllegalArgumentException("Version Name ১ থেকে ৪০ অক্ষরের মধ্যে হতে হবে।"))
        }
        if (cleanUrl.length !in 10..1024 || !isValidHttpUrl(cleanUrl)) {
            return@withContext Result.failure(IllegalArgumentException("সঠিক APK Download URL দিন (https:// বা http://)।"))
        }
        if (cleanNotes.length > 1000) {
            return@withContext Result.failure(IllegalArgumentException("আপডেট নোট সর্বোচ্চ ১০০০ অক্ষরের হতে হবে।"))
        }

        val path = "app_updates/$adminUid/user_updates/$cleanUid"
        try {
            val docRef = db.collection("app_updates")
                .document(adminUid)
                .collection("user_updates")
                .document(cleanUid)
            docRef.set(
                mapOf(
                    "adminUid" to adminUid,
                    "versionCode" to versionCode,
                    "versionName" to cleanVerName,
                    "apkUrl" to cleanUrl,
                    "notes" to cleanNotes,
                    "mandatory" to mandatory,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
            Result.success(
                AppUpdateDoc(
                    id = cleanUid,
                    adminUid = adminUid,
                    versionCode = versionCode,
                    versionName = cleanVerName,
                    apkUrl = cleanUrl,
                    notes = cleanNotes,
                    mandatory = mandatory
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, AdminOpType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun clearUserAppUpdate(adminUid: String, userUid: String): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanUid = userUid.trim()
        if (cleanUid.isEmpty()) return@withContext Result.success(Unit)
        val path = "app_updates/$adminUid/user_updates/$cleanUid"
        try {
            db.collection("app_updates")
                .document(adminUid)
                .collection("user_updates")
                .document(cleanUid)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, AdminOpType.DELETE, path)
            Result.failure(e)
        }
    }
}
