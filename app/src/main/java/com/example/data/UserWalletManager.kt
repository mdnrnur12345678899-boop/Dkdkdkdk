package com.example.data

import android.content.Context
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@Keep
@IgnoreExtraProperties
data class UserWalletProfile(
    @DocumentId val userUid: String = "",
    val userName: String = "",
    val passwordHash: String = "",
    val balance: Double = 0.0,
    val totalEarned: Double = 0.0,
    val totalWithdrawn: Double = 0.0,
    val totalOtps: Long = 0L,
    val customRate: Double? = null,
    val isBlocked: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserWithdrawRequest(
    @DocumentId val id: String = "",
    val agentId: String = "",
    val userUid: String = "",
    val userName: String = "",
    val paymentMethod: String = "Bkash",
    val accountNumber: String = "",
    val amount: Double = 0.0,
    val status: String = "PENDING",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

object UserWalletManager {
    val DEFAULT_PAYMENT_METHODS = listOf("Bkash", "Nagad", "Rocket", "USDT")
    private val bgScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _walletLiveUpdates = MutableSharedFlow<Pair<String, UserWalletProfile>>(extraBufferCapacity = 16)
    val walletLiveUpdates = _walletLiveUpdates.asSharedFlow()

    internal fun toSafeUserUid(cleanUser: String): String {
        val asciiSlug = cleanUser.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9_\\-]"), "_")
            .replace(Regex("_+"), "_")
            .trim('_', '-')
        return if (asciiSlug.length >= 2 && asciiSlug.any { it.isLetterOrDigit() }) {
            asciiSlug.take(48)
        } else {
            val digest = MessageDigest.getInstance(K.sha256)
                .digest(cleanUser.lowercase(Locale.US).toByteArray(Charsets.UTF_8))
                .take(8)
                .joinToString("") { "%02x".format(it) }
            "u_$digest"
        }
    }

    private fun hashPass(pass: String, userUid: String): String {
        val digest = MessageDigest.getInstance(K.sha256)
            .digest("${K.userPassSaltPrefix}${userUid}_$pass".toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    internal fun mapUserProfile(snap: DocumentSnapshot, fallbackUid: String = ""): UserWalletProfile? {
        if (!snap.exists()) return null
        val uid = snap.getString(K.fldUserUid)?.takeIf { it.isNotBlank() } ?: snap.id.ifBlank { fallbackUid }
        val name = snap.getString(K.fldUserName)?.takeIf { it.isNotBlank() } ?: uid
        return UserWalletProfile(
            userUid = uid,
            userName = name,
            passwordHash = snap.getString(K.fldPasswordHash).orEmpty(),
            balance = (snap.get(K.fldBalance) as? Number)?.toDouble() ?: 0.0,
            totalEarned = (snap.get(K.fldTotalEarned) as? Number)?.toDouble() ?: 0.0,
            totalWithdrawn = (snap.get(K.fldTotalWithdrawn) as? Number)?.toDouble() ?: 0.0,
            totalOtps = (snap.get(K.fldTotalOtps) as? Number)?.toLong() ?: 0L,
            customRate = (snap.get(K.fldCustomRate) as? Number)?.toDouble(),
            isBlocked = snap.getBoolean(K.fldIsBlocked) ?: false,
            updatedAt = snap.getTimestamp(K.fldUpdatedAt, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    internal fun validateSessionAgent(context: Context, expectedAgentId: String = ""): Boolean {
        val sp = context.getSharedPreferences(K.prefWallet, Context.MODE_PRIVATE)
        val savedUid = sp.getString(K.keyWalletUid, "")?.trim().orEmpty()
        if (savedUid.isEmpty()) return false
        val targetAgent = expectedAgentId.trim().ifBlank { AgentLockManager.getConfig(context).agentId.trim() }
        if (targetAgent.isEmpty()) return false
        val savedAgent = sp.getString(K.keyWalletAgentId, "")?.trim().orEmpty()
        if (savedAgent != targetAgent) {
            logoutUser(context)
            return false
        }
        return true
    }

    fun getLoggedInUserUid(context: Context, expectedAgentId: String = ""): String {
        if (!validateSessionAgent(context, expectedAgentId)) return ""
        return context.getSharedPreferences(K.prefWallet, Context.MODE_PRIVATE)
            .getString(K.keyWalletUid, "")?.trim().orEmpty()
    }

    fun getLoggedInUserName(context: Context, expectedAgentId: String = ""): String {
        if (!validateSessionAgent(context, expectedAgentId)) return ""
        return context.getSharedPreferences(K.prefWallet, Context.MODE_PRIVATE)
            .getString(K.keyWalletName, "")?.trim().orEmpty()
    }

    fun logoutUser(context: Context) {
        context.getSharedPreferences(K.prefWallet, Context.MODE_PRIVATE)
            .edit()
            .remove(K.keyWalletUid)
            .remove(K.keyWalletName)
            .remove(K.keyWalletAgentId)
            .apply()
    }

    private fun saveUserSession(context: Context, agentId: String, userUid: String, userName: String) {
        context.getSharedPreferences(K.prefWallet, Context.MODE_PRIVATE)
            .edit()
            .putString(K.keyWalletAgentId, agentId.trim())
            .putString(K.keyWalletUid, userUid.trim())
            .putString(K.keyWalletName, userName.trim())
            .apply()
    }

    private fun mapFirestoreError(e: Exception): String {
        val ffe = generateSequence<Throwable>(e) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        return when (ffe?.code) {
            FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "সার্ভার অনুমতি দেয়নি (Permission Denied)। অ্যাডমিনের সাথে যোগাযোগ করুন।"
            FirebaseFirestoreException.Code.UNAVAILABLE,
            FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
                "ইন্টারনেট সংযোগ দুর্বল বা অফলাইন। নেটওয়ার্ক চালু করে আবার চেষ্টা করুন।"
            else -> e.localizedMessage ?: "সার্ভারের সাথে সংযোগ ব্যর্থ হয়েছে।"
        }
    }

    internal fun computeOtpReward(
        globalRate: Double,
        rangeRates: Map<String, Double>,
        customUserRate: Double?,
        phoneNumber: String,
        rid: String = ""
    ): Double {
        if (customUserRate != null && customUserRate > 0.0) {
            return customUserRate
        }
        val cleanDigits = phoneNumber.replace(Regex("[^0-9]"), "")
        val cleanPhoneTrim = phoneNumber.trim()
        val cleanRid = rid.trim()
        val cleanRidDigits = cleanRid.replace(Regex("[^0-9]"), "")

        var matchedRangeRate: Double? = null
        var longestMatch = 0
        for ((rawKey, rVal) in rangeRates) {
            val prefix = rawKey.trim()
            if (prefix.isEmpty() || rVal <= 0.0) continue
            val prefixDigits = prefix.replace(Regex("[^0-9]"), "")
            val isMatch = (cleanDigits.isNotEmpty() && prefixDigits.isNotEmpty() && cleanDigits.startsWith(prefixDigits)) ||
                (cleanPhoneTrim.isNotEmpty() && cleanPhoneTrim.startsWith(prefix)) ||
                (cleanRid.isNotEmpty() && (cleanRid.equals(prefix, ignoreCase = true) || cleanRid.startsWith(prefix))) ||
                (cleanRidDigits.isNotEmpty() && prefixDigits.isNotEmpty() && cleanRidDigits.startsWith(prefixDigits))
            val matchScore = maxOf(prefixDigits.length, prefix.length)
            if (isMatch && matchScore > longestMatch) {
                longestMatch = matchScore
                matchedRangeRate = rVal
            }
        }
        return (matchedRangeRate ?: globalRate).coerceAtLeast(0.0)
    }

    suspend fun loginOrRegisterUser(
        context: Context,
        agentId: String,
        username: String,
        password: String,
        isSignUp: Boolean
    ): Result<UserWalletProfile> = withContext(Dispatchers.IO) {
        val cleanUser = username.trim()
        val cleanPass = password.trim()
        if (cleanUser.length !in 2..32) {
            return@withContext Result.failure(IllegalArgumentException("ইউজারনেম ২ থেকে ৩২ অক্ষরের মধ্যে দিন।"))
        }
        if (cleanPass.length < 4) {
            return@withContext Result.failure(IllegalArgumentException("পাসওয়ার্ড কমপক্ষে ৪ অক্ষরের দিন।"))
        }
        val cleanUid = toSafeUserUid(cleanUser)
        val cleanAgentId = agentId.trim()
        val lockedConfig = AgentLockManager.getConfig(context)
        if (cleanAgentId.isEmpty() || (lockedConfig.isLocked && lockedConfig.agentId.trim() != cleanAgentId)) {
            return@withContext Result.failure(IllegalStateException("এজেন্ট তথ্য যাচাই করা যায়নি।"))
        }

        try {
            val db = FirebaseManager.getFirestore(context)
            val userRef = db.collection(K.colAgents).document(cleanAgentId)
                .collection(K.colAgentUsers).document(cleanUid)
            val snap = try {
                userRef.get(Source.SERVER).await()
            } catch (serverErr: Exception) {
                if (isSignUp) throw serverErr
                userRef.get().await()
            }
            val passHash = hashPass(cleanPass, cleanUid)

            if (isSignUp) {
                if (snap.exists()) {
                    return@withContext Result.failure(IllegalStateException("এই ইউজারনেমটি ইতিমধ্যেই নেওয়া হয়েছে! লগইন করুন।"))
                }
                val payload = mapOf(
                    K.fldUserUid to cleanUid,
                    K.fldAgentId to cleanAgentId,
                    K.fldUserName to cleanUser,
                    K.fldPasswordHash to passHash,
                    K.fldBalance to 0.0,
                    K.fldTotalEarned to 0.0,
                    K.fldTotalWithdrawn to 0.0,
                    K.fldTotalOtps to 0L,
                    K.fldIsBlocked to false,
                    K.fldCreatedAt to FieldValue.serverTimestamp(),
                    K.fldUpdatedAt to FieldValue.serverTimestamp()
                )
                userRef.set(payload).await()
                val verifiedSnap = userRef.get(Source.SERVER).await()
                if (!verifiedSnap.exists()) {
                    return@withContext Result.failure(IllegalStateException("সার্ভারে অ্যাকাউন্ট সেভ নিশ্চিত করা যায়নি। আবার চেষ্টা করুন।"))
                }
                saveUserSession(context, cleanAgentId, cleanUid, cleanUser)
                val profile = UserWalletProfile(userUid = cleanUid, userName = cleanUser)
                _walletLiveUpdates.tryEmit("$cleanAgentId|$cleanUid" to profile)
                Result.success(profile)
            } else {
                if (!snap.exists()) {
                    return@withContext Result.failure(IllegalArgumentException("এই এজেন্টের অধীনে এই নামে কোনো অ্যাকাউন্ট নেই। নতুন অ্যাকাউন্ট খুলুন।"))
                }
                val docAgentId = snap.getString(K.fldAgentId)?.trim().orEmpty()
                if (docAgentId != cleanAgentId) {
                    return@withContext Result.failure(IllegalStateException("⛔ এই অ্যাকাউন্টটি অন্য এজেন্টের অধীনে নিবন্ধিত, এখানে লগইন করা যাবে না।"))
                }
                val storedHash = snap.getString(K.fldPasswordHash).orEmpty()
                if (storedHash.isEmpty() || storedHash != passHash) {
                    return@withContext Result.failure(IllegalArgumentException("ভুল পাসওয়ার্ড! সঠিক পাসওয়ার্ড দিন।"))
                }
                val isBlocked = snap.getBoolean(K.fldIsBlocked) ?: false
                if (isBlocked) {
                    return@withContext Result.failure(IllegalStateException("⛔ এজেন্ট আপনার অ্যাকাউন্টটি ব্লক করেছেন।"))
                }
                try {
                    userRef.update(K.fldUpdatedAt, FieldValue.serverTimestamp()).await()
                } catch (_: Throwable) {}
                val profile = mapUserProfile(snap, cleanUid)
                    ?: UserWalletProfile(userUid = cleanUid, userName = cleanUser)
                saveUserSession(context, cleanAgentId, cleanUid, profile.userName.ifBlank { cleanUser })
                _walletLiveUpdates.tryEmit("$cleanAgentId|$cleanUid" to profile)
                Result.success(profile)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(mapFirestoreError(e), e))
        }
    }

    suspend fun fetchUserWalletOnce(
        context: Context,
        agentId: String,
        userUid: String
    ): Result<UserWalletProfile?> = withContext(Dispatchers.IO) {
        val cleanAgent = agentId.trim()
        val cleanUid = userUid.trim()
        if (cleanAgent.isEmpty() || cleanUid.isEmpty()) {
            return@withContext Result.success(null)
        }
        try {
            val db = FirebaseManager.getFirestore(context)
            val ref = db.collection(K.colAgents).document(cleanAgent)
                .collection(K.colAgentUsers).document(cleanUid)
            val snap = try {
                ref.get(Source.SERVER).await()
            } catch (_: Exception) {
                ref.get().await()
            }
            if (!snap.exists()) {
                return@withContext Result.success(null)
            }
            val docAgentId = snap.getString(K.fldAgentId)?.trim().orEmpty()
            if (docAgentId.isNotEmpty() && docAgentId != cleanAgent) {
                logoutUser(context)
                return@withContext Result.success(null)
            }
            val profile = mapUserProfile(snap, cleanUid)
            if (profile != null) {
                _walletLiveUpdates.tryEmit("$cleanAgent|$cleanUid" to profile)
            }
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeUserWallet(context: Context, agentId: String, userUid: String): Flow<UserWalletProfile?> = flow {
        val cleanAgent = agentId.trim()
        val cleanUid = userUid.trim()
        if (cleanAgent.isEmpty() || cleanUid.isEmpty()) {
            emit(null)
            return@flow
        }
        if (!validateSessionAgent(context, cleanAgent)) {
            emit(null)
            return@flow
        }
        fetchUserWalletOnce(context, cleanAgent, cleanUid).getOrNull()?.let { initial ->
            emit(initial)
        }
        val db = FirebaseManager.getFirestore(context)
        val docRef = db.collection(K.colAgents)
            .document(cleanAgent)
            .collection(K.colAgentUsers)
            .document(cleanUid)

        while (true) {
            var retryNeeded = false
            emitAll(
                docRef.snapshots()
                    .map { snap ->
                        if (!snap.exists()) {
                            null
                        } else {
                            val docAgentId = snap.getString(K.fldAgentId)?.trim().orEmpty()
                            if (docAgentId.isNotEmpty() && docAgentId != cleanAgent) {
                                null
                            } else {
                                mapUserProfile(snap, cleanUid)
                            }
                        }
                    }
                    .catch { e ->
                        if (e is CancellationException) throw e
                        retryNeeded = true
                    }
            )
            if (!retryNeeded) break
            delay(2500L)
        }
    }

    fun observeMinWithdraw(context: Context, agentId: String): Flow<Double> = flow {
        val cleanAgent = agentId.trim()
        if (cleanAgent.isEmpty()) {
            emit(50.0)
            return@flow
        }
        val db = FirebaseManager.getFirestore(context)
        emitAll(
            db.collection(K.colAgents)
                .document(cleanAgent)
                .collection(K.colAgentRates)
                .document(K.docWithdrawSettings)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) {
                        50.0
                    } else {
                        ((snap.get(K.fldMinWithdraw) as? Number)?.toDouble() ?: 50.0).coerceAtLeast(1.0)
                    }
                }
                .catch { e ->
                    if (e is CancellationException) throw e
                    emit(50.0)
                }
        )
    }

    suspend fun fetchMinWithdrawOnce(context: Context, agentId: String): Double = withContext(Dispatchers.IO) {
        val cleanAgent = agentId.trim()
        if (cleanAgent.isEmpty()) return@withContext 50.0
        try {
            val db = FirebaseManager.getFirestore(context)
            val ref = db.collection(K.colAgents).document(cleanAgent)
                .collection(K.colAgentRates).document(K.docWithdrawSettings)
            val snap = try {
                ref.get(Source.SERVER).await()
            } catch (_: Exception) {
                ref.get().await()
            }
            if (!snap.exists()) 50.0
            else ((snap.get(K.fldMinWithdraw) as? Number)?.toDouble() ?: 50.0).coerceAtLeast(1.0)
        } catch (_: Throwable) {
            50.0
        }
    }

    fun observeUserWithdrawRequests(context: Context, agentId: String, userUid: String): Flow<List<UserWithdrawRequest>> = flow {
        val cleanAgent = agentId.trim()
        val cleanUid = userUid.trim()
        if (cleanAgent.isEmpty() || cleanUid.isEmpty()) {
            emit(emptyList())
            return@flow
        }
        val db = FirebaseManager.getFirestore(context)
        emitAll(
            db.collection(K.colAgents)
                .document(cleanAgent)
                .collection(K.colWithdrawRequests)
                .whereEqualTo(K.fldUserUid, cleanUid)
                .limit(100)
                .snapshots()
                .map { snap ->
                    snap.documents.map { doc ->
                        UserWithdrawRequest(
                            id = doc.id,
                            agentId = doc.getString(K.fldAgentId).orEmpty(),
                            userUid = doc.getString(K.fldUserUid).orEmpty(),
                            userName = doc.getString(K.fldUserName).orEmpty(),
                            paymentMethod = doc.getString(K.fldPaymentMethod) ?: "Bkash",
                            accountNumber = doc.getString(K.fldAccountNumber).orEmpty(),
                            amount = (doc.get(K.fldAmount) as? Number)?.toDouble() ?: 0.0,
                            status = doc.getString(K.fldStatus) ?: "PENDING",
                            createdAt = doc.getTimestamp(K.fldCreatedAt, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
                            updatedAt = doc.getTimestamp(K.fldUpdatedAt, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        )
                    }.sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { e ->
                    if (e is CancellationException) throw e
                }
        )
    }

    fun observePaymentMethods(context: Context, agentId: String): Flow<List<String>> = flow {
        val cleanAgent = agentId.trim()
        if (cleanAgent.isEmpty()) {
            emit(DEFAULT_PAYMENT_METHODS)
            return@flow
        }
        val db = FirebaseManager.getFirestore(context)
        emitAll(
            db.collection(K.colAgents)
                .document(cleanAgent)
                .collection(K.colAgentRates)
                .document(K.docPaymentMethods)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) {
                        DEFAULT_PAYMENT_METHODS
                    } else {
                        val raw = snap.get(K.fldMethods) as? List<*>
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

    suspend fun submitWithdrawRequest(
        context: Context,
        agentId: String,
        userUid: String,
        userName: String,
        paymentMethod: String,
        accountNumber: String,
        amount: Double
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanAgent = agentId.trim()
        val cleanUid = userUid.trim()
        val cleanNum = accountNumber.trim()
        if (cleanAgent.isEmpty() || cleanUid.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("ইউজার ওয়ালেট লগইন পাওয়া যায়নি।"))
        }
        if (cleanNum.length < 5) {
            return@withContext Result.failure(IllegalArgumentException("সঠিক অ্যাকাউন্ট নম্বর দিন।"))
        }
        if (amount <= 0.0) {
            return@withContext Result.failure(IllegalArgumentException("সঠিক পরিমাণ লিখুন।"))
        }

        try {
            val db = FirebaseManager.getFirestore(context)
            val minWithdraw = fetchMinWithdrawOnce(context, cleanAgent)
            if (amount < minWithdraw) {
                val minText = if (minWithdraw % 1.0 == 0.0) {
                    minWithdraw.toInt().toString()
                } else {
                    String.format(Locale.US, "%.2f", minWithdraw)
                }
                return@withContext Result.failure(IllegalArgumentException("সর্বনিম্ন উইথড্র পরিমাণ ৳ $minText"))
            }

            val userRef = db.collection(K.colAgents).document(cleanAgent).collection(K.colAgentUsers).document(cleanUid)
            val reqId = "wd_${UUID.randomUUID().toString().replace("-", "").take(14)}"
            val reqRef = db.collection(K.colAgents).document(cleanAgent).collection(K.colWithdrawRequests).document(reqId)

            val updatedProfile = db.runTransaction { tx ->
                val userSnap = tx.get(userRef)
                if (!userSnap.exists()) {
                    throw IllegalStateException("ইউজার অ্যাকাউন্ট পাওয়া যায়নি।")
                }
                val docAgentId = userSnap.getString(K.fldAgentId)?.trim().orEmpty()
                if (docAgentId.isNotEmpty() && docAgentId != cleanAgent) {
                    throw IllegalStateException("⛔ এই অ্যাকাউন্টটি অন্য এজেন্টের।")
                }
                if (userSnap.getBoolean(K.fldIsBlocked) == true) {
                    throw IllegalStateException("⛔ এজেন্ট আপনার অ্যাকাউন্টটি ব্লক করেছেন।")
                }
                val currentBal = (userSnap.get(K.fldBalance) as? Number)?.toDouble() ?: 0.0
                if (currentBal < amount) {
                    throw IllegalStateException("পর্যাপ্ত ব্যালেন্স নেই! (বর্তমান ব্যালেন্স: ৳ ${String.format(Locale.US, "%.2f", currentBal)})")
                }
                val nextBal = (currentBal - amount).coerceAtLeast(0.0)
                tx.update(
                    userRef,
                    mapOf(
                        K.fldBalance to nextBal,
                        K.fldUpdatedAt to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    reqRef,
                    mapOf(
                        K.fldAgentId to cleanAgent,
                        K.fldUserUid to cleanUid,
                        K.fldUserName to userName,
                        K.fldPaymentMethod to paymentMethod.trim(),
                        K.fldAccountNumber to cleanNum,
                        K.fldAmount to amount,
                        K.fldStatus to "PENDING",
                        K.fldCreatedAt to FieldValue.serverTimestamp(),
                        K.fldUpdatedAt to FieldValue.serverTimestamp()
                    )
                )
                mapUserProfile(userSnap, cleanUid)?.copy(balance = nextBal)
            }.await()

            if (updatedProfile != null) {
                _walletLiveUpdates.tryEmit("$cleanAgent|$cleanUid" to updatedProfile)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(mapFirestoreError(e), e))
        }
    }

    fun recordOtpEarnedAsync(
        context: Context,
        provider: NumberApiProvider,
        phoneNumber: String,
        rid: String = ""
    ) {
        val appCtx = context.applicationContext
        val lock = AgentLockManager.getEffectiveConfig(appCtx)
        val agentId = lock.agentId.trim()
        if (!lock.isLocked || agentId.isEmpty()) return

        bgScope.launch {
            val db = FirebaseManager.getFirestore(appCtx)
            val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            val statsRef = db.collection(K.colAgents).document(agentId)
                .collection(K.colAgentStats).document(todayKey)

            val fieldKey = when (provider) {
                NumberApiProvider.STEX -> K.fldStexCount
                NumberApiProvider.MK_NETWORK -> K.fldMkCount
                NumberApiProvider.SL_VIRTUAL -> K.fldSlCount
                NumberApiProvider.ARZEN_SMS -> K.fldArzenCount
            }

            try {
                statsRef.set(
                    mapOf(
                        fieldKey to FieldValue.increment(1L),
                        K.fldTotalCount to FieldValue.increment(1L),
                        K.fldUpdatedAt to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                ).await()
            } catch (_: Throwable) {}

            val userUid = getLoggedInUserUid(appCtx, agentId)
            if (userUid.isEmpty()) return@launch

            val userRef = db.collection(K.colAgents).document(agentId)
                .collection(K.colAgentUsers).document(userUid)
            val ratesRef = db.collection(K.colAgents).document(agentId)
                .collection(K.colAgentRates).document(K.docRatesCurrent)

            val ratesSnap = try {
                ratesRef.get(Source.SERVER).await()
            } catch (_: Throwable) {
                try { ratesRef.get().await() } catch (_: Throwable) { null }
            }
            val globalRate = (ratesSnap?.get(K.fldGlobalRate) as? Number)?.toDouble() ?: 5.0
            val rangeRatesRaw = ratesSnap?.get(K.fldRangeRates) as? Map<*, *>
            val rangeRatesClean = buildMap<String, Double> {
                rangeRatesRaw?.forEach { (k, v) ->
                    val pk = k?.toString()?.trim().orEmpty()
                    val pv = (v as? Number)?.toDouble()
                    if (pk.isNotEmpty() && pv != null) put(pk, pv)
                }
            }

            val fallbackUserName = getLoggedInUserName(appCtx, agentId).ifBlank { userUid }
            for (attempt in 1..3) {
                try {
                    val updatedProfile = db.runTransaction { tx ->
                        val userSnap = tx.get(userRef)
                        if (!userSnap.exists()) return@runTransaction null
                        val docAgentId = userSnap.getString(K.fldAgentId)?.trim().orEmpty()
                        if (docAgentId.isNotEmpty() && docAgentId != agentId) {
                            return@runTransaction null
                        }
                        if (userSnap.getBoolean(K.fldIsBlocked) == true) {
                            return@runTransaction null
                        }
                        val customUserRate = (userSnap.get(K.fldCustomRate) as? Number)?.toDouble()
                        val reward = computeOtpReward(
                            globalRate = globalRate,
                            rangeRates = rangeRatesClean,
                            customUserRate = customUserRate,
                            phoneNumber = phoneNumber,
                            rid = rid
                        )
                        val oldBalance = (userSnap.get(K.fldBalance) as? Number)?.toDouble() ?: 0.0
                        val oldEarned = (userSnap.get(K.fldTotalEarned) as? Number)?.toDouble() ?: 0.0
                        val oldOtps = (userSnap.get(K.fldTotalOtps) as? Number)?.toLong() ?: 0L
                        val newBalance = oldBalance + reward
                        val newEarned = oldEarned + reward
                        val newOtps = oldOtps + 1L
                        val cleanName = userSnap.getString(K.fldUserName)?.takeIf { it.isNotBlank() } ?: fallbackUserName

                        tx.update(
                            userRef,
                            mapOf(
                                K.fldAgentId to agentId,
                                K.fldUserName to cleanName,
                                K.fldBalance to newBalance,
                                K.fldTotalEarned to newEarned,
                                K.fldTotalOtps to newOtps,
                                K.fldUpdatedAt to FieldValue.serverTimestamp()
                            )
                        )
                        mapUserProfile(userSnap, userUid)?.copy(
                            userName = cleanName,
                            balance = newBalance,
                            totalEarned = newEarned,
                            totalOtps = newOtps
                        )
                    }.await()

                    if (updatedProfile != null) {
                        _walletLiveUpdates.tryEmit("$agentId|$userUid" to updatedProfile)
                    }
                    break
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Throwable) {
                    if (attempt < 3) delay(1000L * attempt)
                }
            }
        }
    }
}
