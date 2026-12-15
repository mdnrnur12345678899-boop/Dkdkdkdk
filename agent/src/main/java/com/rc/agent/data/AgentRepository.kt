package com.rc.agent.data

import android.content.Context
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import com.rc.agent.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class AgentRepository(private val context: Context) {

    init {
        IntegrityGuard.verifyOrCrash(context)
    }

    companion object {
        val DEFAULT_PAYMENT_METHODS = listOf("Bkash", "Nagad", "Rocket", "USDT")
    }

    private val db: FirebaseFirestore
        get() = FirebaseFirestore.getInstance(context.applicationContext.getString(R.string.firestore_database_id))

    fun getTodayDateKey(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }

    private fun mapAgentSession(doc: DocumentSnapshot): AgentSession {
        return AgentSession(
            agentId = doc.id,
            agentName = doc.getString(V.fldAgentName) ?: "Agent",
            username = doc.getString(V.fldUsername).orEmpty(),
            adminUid = doc.getString(V.fldAdminUid).orEmpty(),
            status = doc.getString(V.fldStatus) ?: V.statusActive,
            portalStatus = doc.getString(V.fldPortalStatus) ?: V.statusActive,
            withdrawEnabled = doc.getBoolean(V.fldWithdrawEnabled) ?: true,
            minWithdraw = doc.getDouble(V.fldMinWithdraw) ?: 50.0,
            stexActive = doc.getBoolean(V.fldStexActive) ?: false,
            mkActive = doc.getBoolean(V.fldMkActive) ?: false,
            slActive = doc.getBoolean(V.fldSlActive) ?: false,
            arzenActive = doc.getBoolean(V.fldArzenActive) ?: false,
            channelUrl = doc.getString(V.fldChannelUrl).orEmpty()
        )
    }

    private fun mapFirestoreErrorMsg(e: Throwable): String {
        val ffe = generateSequence(e) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        return when (ffe?.code) {
            FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "ডাটাবেস অনুমতি পাওয়া যায়নি (Permission Denied)।"
            FirebaseFirestoreException.Code.UNAVAILABLE,
            FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
                "ইন্টারনেট সংযোগ দুর্বল বা অফলাইন। নেটওয়ার্ক চেক করে রিফ্রেশ করুন।"
            else -> e.localizedMessage ?: "সার্ভারের সাথে সংযোগ ব্যর্থ হয়েছে।"
        }
    }

    suspend fun loginAgent(username: String, password: String): Result<AgentSession> = withContext(Dispatchers.IO) {
        IntegrityGuard.verifyOrCrash(context)
        val cleanUser = username.trim().lowercase(Locale.US)
        val cleanPass = password.trim()
        if (cleanUser.isEmpty() || cleanPass.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("ইউজারনেম এবং পাসওয়ার্ড উভয়ই প্রদান করুন।"))
        }

        try {
            val query = db.collection(V.colAgentLocks).whereEqualTo(V.fldUsername, cleanUser).limit(5)
            val querySnapshot = try {
                query.get(Source.SERVER).await()
            } catch (serverErr: Exception) {
                val ffe = generateSequence<Throwable>(serverErr) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (ffe?.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
                    ffe?.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED
                ) {
                    query.get().await()
                } else {
                    throw serverErr
                }
            }

            if (querySnapshot.isEmpty) {
                return@withContext Result.failure(IllegalArgumentException("এই ইউজারনেমে কোনো এজেন্ট অ্যাকাউন্ট পাওয়া যায়নি। অ্যাডমিনের সাথে যোগাযোগ করুন।"))
            }

            val withPassword = querySnapshot.documents.filter { doc ->
                !doc.getString(V.fldPasswordSalt).isNullOrBlank() &&
                    !doc.getString(V.fldPasswordHash).isNullOrBlank()
            }
            if (withPassword.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("এই অ্যাকাউন্টে পাসওয়ার্ড সেট করা নেই। অ্যাডমিন প্যানেল থেকে পাসওয়ার্ড সেট করুন।"))
            }

            val matched = withPassword.filter { doc ->
                val salt = doc.getString(V.fldPasswordSalt).orEmpty()
                val hash = doc.getString(V.fldPasswordHash).orEmpty()
                PasswordHasher.verifyPassword(cleanPass, salt, hash)
            }
            if (matched.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("ভুল পাসওয়ার্ড! সঠিক পাসওয়ার্ড দিয়ে চেষ্টা করুন।"))
            }

            val bestDoc = matched.sortedWith(
                compareByDescending<DocumentSnapshot> {
                    val p = (it.getString(V.fldPortalStatus) ?: V.statusActive).equals(V.statusActive, ignoreCase = true)
                    val s = (it.getString(V.fldStatus) ?: V.statusActive).equals(V.statusActive, ignoreCase = true)
                    p && s
                }.thenByDescending {
                    (it.getString(V.fldPortalStatus) ?: V.statusActive).equals(V.statusActive, ignoreCase = true)
                }.thenByDescending {
                    it.getTimestamp(V.fldUpdatedAt)?.seconds ?: 0L
                }
            ).first()

            val session = mapAgentSession(bestDoc)
            if (!session.isPortalActive) {
                return@withContext Result.failure(IllegalStateException("⛔ অ্যাডমিন আপনার RC AJENT অ্যাকাউন্টটি ব্লক করেছেন।"))
            }
            Result.success(session)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(mapFirestoreErrorMsg(e), e))
        }
    }

    suspend fun refreshSession(agentId: String): Result<AgentSession?> = withContext(Dispatchers.IO) {
        IntegrityGuard.verifyOrCrash(context)
        try {
            val ref = db.collection(V.colAgentLocks).document(agentId)
            val snap = try {
                ref.get(Source.SERVER).await()
            } catch (serverErr: Exception) {
                val ffe = generateSequence<Throwable>(serverErr) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (ffe?.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
                    ffe?.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED
                ) {
                    ref.get().await()
                } else {
                    throw serverErr
                }
            }
            Result.success(if (snap.exists()) mapAgentSession(snap) else null)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(mapFirestoreErrorMsg(e), e))
        }
    }

    fun observeAgentStatus(agentId: String): Flow<AgentSession?> = flow {
        emitAll(
            db.collection(V.colAgentLocks)
                .document(agentId)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) {
                        if (!snap.metadata.isFromCache) {
                            AgentSession(
                                agentId = agentId,
                                status = V.statusBlocked,
                                portalStatus = V.statusBlocked
                            )
                        } else {
                            null
                        }
                    } else {
                        mapAgentSession(snap)
                    }
                }
                .catch { e ->
                    if (e is CancellationException) throw e
                }
        )
    }

    fun observeTodayStats(agentId: String): Flow<DailyOtpStatsDoc> = flow {
        val todayKey = getTodayDateKey()
        emitAll(
            db.collection(V.colAgents)
                .document(agentId)
                .collection(V.colStats)
                .document(todayKey)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(DailyOtpStatsDoc::class.java) ?: DailyOtpStatsDoc(dateKey = todayKey)
                    } else {
                        DailyOtpStatsDoc(dateKey = todayKey)
                    }
                }
        )
    }

    fun observeOtpRates(agentId: String): Flow<OtpRatesDoc> = flow {
        emitAll(
            db.collection(V.colAgents)
                .document(agentId)
                .collection(V.colRates)
                .document(V.docCurrent)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        val gRate = snap.getDouble(V.fldGlobalRate) ?: 5.0
                        val rawRanges = snap.get(V.fldRangeRates) as? Map<*, *> ?: emptyMap<String, Any>()
                        val cleanRanges = rawRanges.entries.mapNotNull { entry ->
                            val k = entry.key?.toString() ?: return@mapNotNull null
                            val v = (entry.value as? Number)?.toDouble() ?: return@mapNotNull null
                            k to v
                        }.toMap()
                        OtpRatesDoc(id = V.docCurrent, globalRate = gRate, rangeRates = cleanRanges)
                    } else {
                        OtpRatesDoc(id = V.docCurrent, globalRate = 5.0, rangeRates = emptyMap())
                    }
                }
        )
    }

    suspend fun saveOtpRates(
        agentId: String,
        globalRate: Double,
        rangeRates: Map<String, Double>
    ): Result<Unit> = withContext(Dispatchers.IO) {
        IntegrityGuard.verifyOrCrash(context)
        try {
            val payload = mapOf(
                V.fldGlobalRate to globalRate.coerceAtLeast(0.1),
                V.fldRangeRates to rangeRates,
                V.fldUpdatedAt to FieldValue.serverTimestamp()
            )
            db.collection(V.colAgents).document(agentId)
                .collection(V.colRates).document(V.docCurrent)
                .set(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(mapFirestoreErrorMsg(e), e))
        }
    }

    private fun mapWithdrawDoc(doc: DocumentSnapshot): WithdrawRequestDoc {
        return WithdrawRequestDoc(
            id = doc.id,
            agentId = doc.getString(V.fldAgentId).orEmpty(),
            userUid = doc.getString(V.fldUserUid).orEmpty(),
            userName = doc.getString(V.fldUserName).orEmpty(),
            paymentMethod = doc.getString(V.fldPaymentMethod) ?: "Bkash",
            accountNumber = doc.getString(V.fldAccountNumber).orEmpty(),
            amount = (doc.get(V.fldAmount) as? Number)?.toDouble() ?: 0.0,
            status = doc.getString(V.fldStatus) ?: WithdrawRequestDoc.STATUS_PENDING,
            createdAt = doc.getTimestamp(V.fldCreatedAt),
            updatedAt = doc.getTimestamp(V.fldUpdatedAt)
        )
    }

    fun observeWithdrawRequests(agentId: String): Flow<Result<List<WithdrawRequestDoc>>> = flow {
        emitAll(
            db.collection(V.colAgents)
                .document(agentId)
                .collection(V.colWithdrawRequests)
                .limit(200)
                .snapshots()
                .map { snap ->
                    val list = snap.documents.map { mapWithdrawDoc(it) }
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                    Result.success(list)
                }
                .catch { e ->
                    if (e is CancellationException) throw e
                    emit(Result.failure(IllegalStateException(mapFirestoreErrorMsg(e), e)))
                }
        )
    }

    suspend fun fetchWithdrawRequestsOnce(agentId: String): Result<List<WithdrawRequestDoc>> = withContext(Dispatchers.IO) {
        try {
            val snap = db.collection(V.colAgents)
                .document(agentId)
                .collection(V.colWithdrawRequests)
                .limit(200)
                .get(Source.SERVER)
                .await()
            val list = snap.documents
                .map { mapWithdrawDoc(it) }
                .sortedByDescending { it.createdAt?.seconds ?: 0L }
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(mapFirestoreErrorMsg(e), e))
        }
    }

    fun observePaymentMethods(agentId: String): Flow<List<String>> = flow {
        emitAll(
            db.collection(V.colAgents)
                .document(agentId)
                .collection(V.colRates)
                .document(V.docPaymentMethods)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) {
                        DEFAULT_PAYMENT_METHODS
                    } else {
                        val raw = snap.get(V.fldMethods) as? List<*>
                        raw?.mapNotNull { it?.toString()?.trim()?.takeIf { m -> m.isNotEmpty() } }
                            ?: DEFAULT_PAYMENT_METHODS
                    }
                }
                .catch { e ->
                    if (e is CancellationException) throw e
                    emit(DEFAULT_PAYMENT_METHODS)
                }
        )
    }

    suspend fun savePaymentMethods(
        agentId: String,
        methods: List<String>
    ): Result<Unit> = withContext(Dispatchers.IO) {
        IntegrityGuard.verifyOrCrash(context)
        try {
            val clean = methods.map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }
            db.collection(V.colAgents).document(agentId)
                .collection(V.colRates).document(V.docPaymentMethods)
                .set(
                    mapOf(
                        V.fldMethods to clean,
                        V.fldUpdatedAt to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(mapFirestoreErrorMsg(e), e))
        }
    }

    suspend fun updateWithdrawRequestStatus(
        agentId: String,
        reqId: String,
        newStatus: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        IntegrityGuard.verifyOrCrash(context)
        try {
            val agentRef = db.collection(V.colAgents).document(agentId)
            val reqRef = agentRef.collection(V.colWithdrawRequests).document(reqId)
            db.runTransaction { tx ->
                val reqSnap = tx.get(reqRef)
                if (!reqSnap.exists()) {
                    throw IllegalStateException("উইথড্র রিকোয়েস্ট পাওয়া যায়নি।")
                }
                val currentStatus = reqSnap.getString(V.fldStatus) ?: WithdrawRequestDoc.STATUS_PENDING
                if (!currentStatus.equals(WithdrawRequestDoc.STATUS_PENDING, ignoreCase = true)) {
                    throw IllegalStateException("এই রিকোয়েস্টটি ইতিমধ্যেই $currentStatus করা হয়েছে।")
                }
                val userUid = reqSnap.getString(V.fldUserUid).orEmpty()
                val amount = reqSnap.getDouble(V.fldAmount) ?: 0.0
                val userSnap = if (userUid.isNotEmpty() && amount > 0.0) {
                    tx.get(agentRef.collection(V.colUsers).document(userUid))
                } else {
                    null
                }

                if (userSnap != null && userSnap.exists()) {
                    val userRef = userSnap.reference
                    if (newStatus.equals(WithdrawRequestDoc.STATUS_REJECTED, ignoreCase = true)) {
                        val currentBal = userSnap.getDouble(V.fldBalance) ?: 0.0
                        tx.update(
                            userRef,
                            mapOf(
                                V.fldBalance to (currentBal + amount),
                                V.fldUpdatedAt to FieldValue.serverTimestamp()
                            )
                        )
                    } else if (newStatus.equals(WithdrawRequestDoc.STATUS_APPROVED, ignoreCase = true)) {
                        val currentWithdrawn = userSnap.getDouble(V.fldTotalWithdrawn) ?: 0.0
                        tx.update(
                            userRef,
                            mapOf(
                                V.fldTotalWithdrawn to (currentWithdrawn + amount),
                                V.fldUpdatedAt to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }

                tx.update(
                    reqRef,
                    mapOf(
                        V.fldStatus to newStatus,
                        V.fldUpdatedAt to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(mapFirestoreErrorMsg(e), e))
        }
    }

    private fun mapUserDoc(doc: DocumentSnapshot): UserBalanceDoc {
        val rawUid = doc.getString(V.fldUserUid)?.takeIf { it.isNotBlank() } ?: doc.id
        return UserBalanceDoc(
            userUid = rawUid,
            userName = doc.getString(V.fldUserName)?.takeIf { it.isNotBlank() } ?: rawUid,
            balance = (doc.get(V.fldBalance) as? Number)?.toDouble() ?: 0.0,
            totalEarned = (doc.get(V.fldTotalEarned) as? Number)?.toDouble() ?: 0.0,
            totalWithdrawn = (doc.get(V.fldTotalWithdrawn) as? Number)?.toDouble() ?: 0.0,
            totalOtps = (doc.get(V.fldTotalOtps) as? Number)?.toLong() ?: 0L,
            customRate = (doc.get(V.fldCustomRate) as? Number)?.toDouble(),
            isBlocked = doc.getBoolean(V.fldIsBlocked) ?: false,
            updatedAt = doc.getTimestamp(V.fldUpdatedAt)
        )
    }

    fun observeUsers(agentId: String): Flow<Result<List<UserBalanceDoc>>> = flow {
        emitAll(
            db.collection(V.colAgents)
                .document(agentId)
                .collection(V.colUsers)
                .limit(300)
                .snapshots()
                .map { snap ->
                    val list = snap.documents
                        .map { mapUserDoc(it) }
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                    Result.success(list)
                }
                .catch { e ->
                    if (e is CancellationException) throw e
                    emit(Result.failure(IllegalStateException(mapFirestoreErrorMsg(e), e)))
                }
        )
    }

    suspend fun fetchUsersOnce(agentId: String): Result<List<UserBalanceDoc>> = withContext(Dispatchers.IO) {
        try {
            val snap = db.collection(V.colAgents)
                .document(agentId)
                .collection(V.colUsers)
                .limit(300)
                .get(Source.SERVER)
                .await()
            val list = snap.documents
                .map { mapUserDoc(it) }
                .sortedByDescending { it.updatedAt?.seconds ?: 0L }
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(mapFirestoreErrorMsg(e), e))
        }
    }

    suspend fun setUserBlocked(
        agentId: String,
        userUid: String,
        blocked: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        IntegrityGuard.verifyOrCrash(context)
        try {
            db.collection(V.colAgents).document(agentId)
                .collection(V.colUsers).document(userUid)
                .set(
                    mapOf(
                        V.fldUserUid to userUid,
                        V.fldAgentId to agentId,
                        V.fldIsBlocked to blocked,
                        V.fldUpdatedAt to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(mapFirestoreErrorMsg(e), e))
        }
    }

    suspend fun adjustUserBalance(
        agentId: String,
        userUid: String,
        delta: Double
    ): Result<Unit> = withContext(Dispatchers.IO) {
        IntegrityGuard.verifyOrCrash(context)
        try {
            val userRef = db.collection(V.colAgents).document(agentId)
                .collection(V.colUsers).document(userUid)
            db.runTransaction { tx ->
                val snap = tx.get(userRef)
                val currentBal = if (snap.exists()) ((snap.get(V.fldBalance) as? Number)?.toDouble() ?: 0.0) else 0.0
                val currentEarned = if (snap.exists()) ((snap.get(V.fldTotalEarned) as? Number)?.toDouble() ?: 0.0) else 0.0
                val newBal = (currentBal + delta).coerceAtLeast(0.0)
                val newEarned = if (delta > 0) currentEarned + delta else currentEarned
                val updates = mapOf(
                    V.fldUserUid to userUid,
                    V.fldAgentId to agentId,
                    V.fldBalance to newBal,
                    V.fldTotalEarned to newEarned,
                    V.fldUpdatedAt to FieldValue.serverTimestamp()
                )
                tx.set(userRef, updates, SetOptions.merge())
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(mapFirestoreErrorMsg(e), e))
        }
    }

    fun observeMinWithdraw(agentId: String): Flow<Double> = flow {
        emitAll(
            db.collection(V.colAgents)
                .document(agentId)
                .collection(V.colRates)
                .document(V.docWithdrawSettings)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) {
                        50.0
                    } else {
                        ((snap.get(V.fldMinWithdraw) as? Number)?.toDouble() ?: 50.0).coerceAtLeast(1.0)
                    }
                }
                .catch { e ->
                    if (e is CancellationException) throw e
                    emit(50.0)
                }
        )
    }

    suspend fun saveMinWithdraw(
        agentId: String,
        minWithdraw: Double
    ): Result<Unit> = withContext(Dispatchers.IO) {
        IntegrityGuard.verifyOrCrash(context)
        val cleanMin = minWithdraw.coerceAtLeast(1.0)
        try {
            db.collection(V.colAgents).document(agentId)
                .collection(V.colRates).document(V.docWithdrawSettings)
                .set(
                    mapOf(
                        V.fldMinWithdraw to cleanMin,
                        V.fldUpdatedAt to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(mapFirestoreErrorMsg(e), e))
        }
    }

    suspend fun setUserCustomRate(
        agentId: String,
        userUid: String,
        customRate: Double?
    ): Result<Unit> = withContext(Dispatchers.IO) {
        IntegrityGuard.verifyOrCrash(context)
        try {
            db.collection(V.colAgents).document(agentId)
                .collection(V.colUsers).document(userUid)
                .set(
                    mapOf(
                        V.fldUserUid to userUid,
                        V.fldAgentId to agentId,
                        V.fldCustomRate to customRate,
                        V.fldUpdatedAt to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(mapFirestoreErrorMsg(e), e))
        }
    }

    private fun mapAgentNoticeDoc(doc: DocumentSnapshot): AgentNoticeDoc {
        return AgentNoticeDoc(
            id = doc.id,
            agentId = doc.getString(V.fldAgentId).orEmpty(),
            noticeSeqId = (doc.get(V.fldNoticeSeqId) as? Number)?.toLong() ?: 0L,
            title = doc.getString(V.fldTitle).orEmpty(),
            message = doc.getString(V.fldMessage).orEmpty(),
            createdAt = doc.getTimestamp(V.fldCreatedAt),
            updatedAt = doc.getTimestamp(V.fldUpdatedAt)
        )
    }

    private fun mapFallbackNoticeMap(raw: Map<*, *>, fallbackAgentId: String): AgentNoticeDoc? {
        val seqId = (raw[V.fldNoticeSeqId] as? Number)?.toLong() ?: 0L
        val title = (raw[V.fldTitle] as? String)?.trim().orEmpty()
        val message = (raw[V.fldMessage] as? String)?.trim().orEmpty()
        if (seqId <= 0L || (title.isEmpty() && message.isEmpty())) return null
        val id = (raw[V.fldNoticeId] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: "fb_$seqId"
        val agentId = (raw[V.fldAgentId] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: fallbackAgentId
        val createdSec = (raw[V.fldCreatedAt] as? Number)?.toLong()?.takeIf { it > 0L } ?: (seqId / 1000L)
        return AgentNoticeDoc(
            id = id,
            agentId = agentId,
            noticeSeqId = seqId,
            title = title,
            message = message,
            createdAt = if (createdSec > 0L) Timestamp(createdSec, 0) else null,
            updatedAt = if (createdSec > 0L) Timestamp(createdSec, 0) else null
        )
    }

    private fun isPermissionDeniedError(e: Throwable): Boolean {
        val ffe = generateSequence(e) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        return ffe?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
    }

    fun observeAgentNotices(agentId: String): Flow<List<AgentNoticeDoc>> = flow {
        val primaryFlow = db.collection(V.colAgents)
            .document(agentId)
            .collection(V.colNotices)
            .orderBy(V.fldNoticeSeqId, Query.Direction.DESCENDING)
            .limit(50)
            .snapshots()
            .map { snap -> snap.documents.map { mapAgentNoticeDoc(it) } }
            .catch { e ->
                if (e is CancellationException) throw e
                emit(emptyList())
            }

        val fallbackFlow = db.collection(V.colAgents)
            .document(agentId)
            .collection(V.colRates)
            .document(V.docAgentNoticesFallback)
            .snapshots()
            .map { snap ->
                if (!snap.exists()) {
                    emptyList()
                } else {
                    val items = snap.get(V.fldNoticeItems) as? List<*> ?: emptyList<Any>()
                    items.mapNotNull { entry ->
                        (entry as? Map<*, *>)?.let { mapFallbackNoticeMap(it, agentId) }
                    }
                }
            }
            .catch { e ->
                if (e is CancellationException) throw e
                emit(emptyList())
            }

        emitAll(
            combine(primaryFlow, fallbackFlow) { primary, fallback ->
                (primary + fallback)
                    .distinctBy { if (it.noticeSeqId > 0L) it.noticeSeqId else it.id }
                    .sortedByDescending { it.noticeSeqId }
                    .take(50)
            }
        )
    }

    suspend fun sendAgentNotice(
        agentId: String,
        title: String,
        message: String
    ): Result<AgentNoticeDoc> = withContext(Dispatchers.IO) {
        IntegrityGuard.verifyOrCrash(context)
        val cleanTitle = title.trim()
        val cleanMessage = message.trim()
        if (cleanTitle.length > 100) {
            return@withContext Result.failure(IllegalArgumentException("নোটিশ টাইটেল সর্বোচ্চ ১০০ অক্ষরের হতে হবে।"))
        }
        if (cleanMessage.isEmpty() || cleanMessage.length > 2000) {
            return@withContext Result.failure(IllegalArgumentException("নোটিশ বার্তা ১ থেকে ২০০০ অক্ষরের মধ্যে হতে হবে।"))
        }
        val noticeId = "ag_nt_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val seqId = System.currentTimeMillis()
        try {
            val payload = mapOf(
                V.fldAgentId to agentId,
                V.fldNoticeSeqId to seqId,
                V.fldTitle to cleanTitle,
                V.fldMessage to cleanMessage,
                V.fldCreatedAt to FieldValue.serverTimestamp(),
                V.fldUpdatedAt to FieldValue.serverTimestamp()
            )
            try {
                db.collection(V.colAgents)
                    .document(agentId)
                    .collection(V.colNotices)
                    .document(noticeId)
                    .set(payload)
                    .await()
            } catch (primaryErr: Exception) {
                if (primaryErr is CancellationException) throw primaryErr
                val fallbackRef = db.collection(V.colAgents)
                    .document(agentId)
                    .collection(V.colRates)
                    .document(V.docAgentNoticesFallback)
                val snap = try { fallbackRef.get().await() } catch (_: Exception) { null }
                val existing = (snap?.get(V.fldNoticeItems) as? List<*>)
                    ?.mapNotNull { it as? Map<*, *> }
                    ?: emptyList()
                val newEntry = mapOf(
                    V.fldNoticeId to noticeId,
                    V.fldAgentId to agentId,
                    V.fldNoticeSeqId to seqId,
                    V.fldTitle to cleanTitle,
                    V.fldMessage to cleanMessage,
                    V.fldCreatedAt to (seqId / 1000L)
                )
                val merged = (listOf(newEntry) + existing).take(50)
                fallbackRef.set(
                    mapOf(
                        V.fldNoticeItems to merged,
                        V.fldUpdatedAt to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                ).await()
            }
            Result.success(
                AgentNoticeDoc(
                    id = noticeId,
                    agentId = agentId,
                    noticeSeqId = seqId,
                    title = cleanTitle,
                    message = cleanMessage
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(mapFirestoreErrorMsg(e), e))
        }
    }

    suspend fun deleteAgentNotice(
        agentId: String,
        noticeId: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        IntegrityGuard.verifyOrCrash(context)
        try {
            var primaryDeleted = false
            var primaryPermDenied = false
            try {
                db.collection(V.colAgents)
                    .document(agentId)
                    .collection(V.colNotices)
                    .document(noticeId)
                    .delete()
                    .await()
                primaryDeleted = true
            } catch (primaryErr: Exception) {
                if (primaryErr is CancellationException) throw primaryErr
                if (isPermissionDeniedError(primaryErr)) {
                    primaryPermDenied = true
                } else {
                    throw primaryErr
                }
            }

            val fallbackRef = db.collection(V.colAgents)
                .document(agentId)
                .collection(V.colRates)
                .document(V.docAgentNoticesFallback)
            val fallbackSnap = fallbackRef.get().await()
            var removedFromFallback = false
            if (fallbackSnap.exists()) {
                val existing = (fallbackSnap.get(V.fldNoticeItems) as? List<*>)
                    ?.mapNotNull { it as? Map<*, *> }
                    ?: emptyList()
                val filtered = existing.filterNot { item ->
                    val itemId = (item[V.fldNoticeId] as? String)?.trim().orEmpty()
                    val seqId = (item[V.fldNoticeSeqId] as? Number)?.toLong() ?: 0L
                    itemId == noticeId || "fb_$seqId" == noticeId
                }
                if (filtered.size != existing.size) {
                    fallbackRef.set(
                        mapOf(
                            V.fldNoticeItems to filtered,
                            V.fldUpdatedAt to FieldValue.serverTimestamp()
                        ),
                        SetOptions.merge()
                    ).await()
                    removedFromFallback = true
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(mapFirestoreErrorMsg(e), e))
        }
    }
}
