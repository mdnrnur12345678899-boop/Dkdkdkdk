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
import com.google.firebase.firestore.snapshots
import com.rc.admin.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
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
        withdrawEnabled: Boolean = true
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
                withdrawEnabled = withdrawEnabled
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
                "stexActive" to cleanStex.isNotBlank(),
                "mkActive" to cleanMk.isNotBlank(),
                "slActive" to cleanSl.isNotBlank(),
                "arzenActive" to cleanArzen.isNotBlank(),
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
                    withdrawEnabled = withdrawEnabled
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
        withdrawEnabled: Boolean = true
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
                withdrawEnabled = withdrawEnabled
            )
            val lockUpdates = mutableMapOf<String, Any?>(
                "agentName" to cleanName,
                "channelMode" to channelPair.first,
                "channelUrl" to channelPair.second,
                "username" to cleanUser,
                "withdrawEnabled" to withdrawEnabled,
                "stexActive" to cleanStex.isNotBlank(),
                "mkActive" to cleanMk.isNotBlank(),
                "slActive" to cleanSl.isNotBlank(),
                "arzenActive" to cleanArzen.isNotBlank(),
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
                    withdrawEnabled = withdrawEnabled
                )
            )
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
}
