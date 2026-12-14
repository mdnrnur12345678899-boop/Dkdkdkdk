package com.rc.agent

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rc.agent.data.AgentAuthManager
import com.rc.agent.data.AgentRepository
import com.rc.agent.data.AgentSession
import com.rc.agent.data.DailyOtpStatsDoc
import com.rc.agent.data.IntegrityGuard
import com.rc.agent.data.OtpRatesDoc
import com.rc.agent.ui.AgentDashboardScreen
import com.rc.agent.ui.AgentLoginScreen
import com.rc.agent.ui.theme.AgentTheme
import kotlinx.coroutines.launch

class AgentMainActivity : ComponentActivity() {

    override fun onResume() {
        super.onResume()
        IntegrityGuard.verifyOrCrash(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        IntegrityGuard.verifyOrCrash(this)
        enableEdgeToEdge()

        val authManager = AgentAuthManager(this)
        val repository = AgentRepository(this)

        setContent {
            AgentTheme {
                val scope = rememberCoroutineScope()
                var currentSession by remember { mutableStateOf(authManager.getStoredSession()) }
                var isLoggingIn by remember { mutableStateOf(false) }
                var loginError by remember { mutableStateOf<String?>(null) }
                var isSavingRates by remember { mutableStateOf(false) }
                var isWorkingNotice by remember { mutableStateOf(false) }

                val session = currentSession
                if (session == null) {
                    AgentLoginScreen(
                        isLoading = isLoggingIn,
                        errorMessage = loginError,
                        onLogin = { username, password ->
                            isLoggingIn = true
                            loginError = null
                            scope.launch {
                                val result = repository.loginAgent(username, password)
                                result.fold(
                                    onSuccess = { loggedInSession ->
                                        authManager.saveSession(loggedInSession)
                                        currentSession = loggedInSession
                                        isLoggingIn = false
                                    },
                                    onFailure = { err ->
                                        isLoggingIn = false
                                        loginError = err.localizedMessage ?: "লগইন ব্যর্থ হয়েছে।"
                                    }
                                )
                            }
                        }
                    )
                } else {
                    val liveSession by repository.observeAgentStatus(session.agentId)
                        .collectAsStateWithLifecycle(initialValue = session)

                    var refreshedSession by remember(session.agentId) { mutableStateOf<AgentSession?>(null) }
                    LaunchedEffect(liveSession) {
                        val ls = liveSession
                        if (ls != null) {
                            refreshedSession = ls
                            authManager.saveSession(ls)
                        }
                    }

                    val todayStats by repository.observeTodayStats(session.agentId)
                        .collectAsStateWithLifecycle(initialValue = DailyOtpStatsDoc(dateKey = repository.getTodayDateKey()))

                    val ratesDoc by repository.observeOtpRates(session.agentId)
                        .collectAsStateWithLifecycle(initialValue = OtpRatesDoc())

                    val withdrawStreamResult by repository.observeWithdrawRequests(session.agentId)
                        .collectAsStateWithLifecycle(initialValue = Result.success(emptyList()))

                    val usersStreamResult by repository.observeUsers(session.agentId)
                        .collectAsStateWithLifecycle(initialValue = Result.success(emptyList()))

                    var manualUsers by remember(session.agentId) { mutableStateOf<List<com.rc.agent.data.UserBalanceDoc>?>(null) }
                    var usersError by remember(session.agentId) { mutableStateOf<String?>(null) }
                    var manualWithdraws by remember(session.agentId) { mutableStateOf<List<com.rc.agent.data.WithdrawRequestDoc>?>(null) }

                    LaunchedEffect(usersStreamResult) {
                        usersStreamResult.onSuccess { list ->
                            if (list.isNotEmpty() || manualUsers == null) {
                                manualUsers = list
                            }
                            usersError = null
                        }.onFailure { err ->
                            usersError = err.localizedMessage ?: "ইউজার লোড করা যায়নি।"
                        }
                    }

                    LaunchedEffect(withdrawStreamResult) {
                        withdrawStreamResult.onSuccess { list ->
                            if (list.isNotEmpty() || manualWithdraws == null) {
                                manualWithdraws = list
                            }
                        }
                    }

                    fun triggerRefreshUsers(showToast: Boolean) {
                        scope.launch {
                            val res = repository.fetchUsersOnce(session.agentId)
                            res.onSuccess { fetched ->
                                manualUsers = fetched
                                usersError = null
                                if (showToast) {
                                    android.widget.Toast.makeText(
                                        this@AgentMainActivity,
                                        "রিফ্রেশ সম্পন্ন! মোট ইউজার: ${fetched.size}",
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }.onFailure { err ->
                                val msg = err.localizedMessage ?: "নেটওয়ার্ক সমস্যা"
                                usersError = "ইউজার লোড এরর: $msg"
                                if (showToast) {
                                    android.widget.Toast.makeText(
                                        this@AgentMainActivity,
                                        "ইউজার লোড এরর: $msg",
                                        android.widget.Toast.LENGTH_LONG
                                    ).show()
                                }
                            }
                        }
                    }

                    fun triggerRefreshSession(showToast: Boolean) {
                        scope.launch {
                            val res = repository.refreshSession(session.agentId)
                            res.onSuccess { fetched ->
                                if (fetched != null) {
                                    refreshedSession = fetched
                                    authManager.saveSession(fetched)
                                } else {
                                    val blockedSession = (refreshedSession ?: liveSession ?: session).copy(
                                        portalStatus = "BLOCKED",
                                        status = "BLOCKED"
                                    )
                                    refreshedSession = blockedSession
                                    authManager.saveSession(blockedSession)
                                }
                                if (showToast) {
                                    val msg = if (fetched == null || !fetched.isPortalActive) {
                                        "এখনো অ্যাডমিন কর্তৃক ব্লকড রয়েছে।"
                                    } else {
                                        "স্ট্যাটাস আপডেট হয়েছে!"
                                    }
                                    android.widget.Toast.makeText(
                                        this@AgentMainActivity,
                                        msg,
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }.onFailure { err ->
                                if (showToast) {
                                    android.widget.Toast.makeText(
                                        this@AgentMainActivity,
                                        err.localizedMessage ?: "স্ট্যাটাস চেক করা যায়নি",
                                        android.widget.Toast.LENGTH_LONG
                                    ).show()
                                }
                            }
                        }
                    }

                    LaunchedEffect(session.agentId) {
                        triggerRefreshSession(showToast = false)
                        triggerRefreshUsers(showToast = false)
                        val wdRes = repository.fetchWithdrawRequestsOnce(session.agentId)
                        wdRes.onSuccess { fetched -> manualWithdraws = fetched }
                    }

                    val users = manualUsers ?: usersStreamResult.getOrNull().orEmpty()
                    val withdrawRequests = manualWithdraws ?: withdrawStreamResult.getOrNull().orEmpty()

                    val paymentMethods by repository.observePaymentMethods(session.agentId)
                        .collectAsStateWithLifecycle(initialValue = AgentRepository.DEFAULT_PAYMENT_METHODS)

                    val displaySession = refreshedSession ?: liveSession ?: session
                    val minWithdraw by repository.observeMinWithdraw(session.agentId)
                        .collectAsStateWithLifecycle(initialValue = displaySession.minWithdraw)
                    val agentNotices by repository.observeAgentNotices(session.agentId)
                        .collectAsStateWithLifecycle(initialValue = emptyList())

                    AgentDashboardScreen(
                        session = displaySession,
                        todayStats = todayStats,
                        otpRates = ratesDoc,
                        withdrawRequests = withdrawRequests,
                        users = users,
                        usersError = usersError,
                        paymentMethods = paymentMethods,
                        minWithdraw = minWithdraw,
                        isSavingRates = isSavingRates,
                        notices = agentNotices,
                        isWorkingNotice = isWorkingNotice,
                        onSendNotice = { title, message, onDone ->
                            isWorkingNotice = true
                            scope.launch {
                                val res = repository.sendAgentNotice(session.agentId, title, message)
                                isWorkingNotice = false
                                res.onSuccess {
                                    android.widget.Toast.makeText(
                                        this@AgentMainActivity,
                                        "লাইভ নোটিশ পাঠানো হয়েছে!",
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                    onDone(true, null)
                                }.onFailure { err ->
                                    onDone(false, err.localizedMessage ?: "নোটিশ পাঠানো যায়নি।")
                                }
                            }
                        },
                        onDeleteNotice = { noticeId ->
                            scope.launch {
                                val res = repository.deleteAgentNotice(session.agentId, noticeId)
                                res.onSuccess {
                                    android.widget.Toast.makeText(
                                        this@AgentMainActivity,
                                        "নোটিশ ডিলিট করা হয়েছে",
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                }.onFailure { err ->
                                    android.widget.Toast.makeText(
                                        this@AgentMainActivity,
                                        "ত্রুটি: ${err.localizedMessage ?: "ডিলিট করা যায়নি"}",
                                        android.widget.Toast.LENGTH_LONG
                                    ).show()
                                }
                            }
                        },
                        onSaveRates = { gRate, rRates ->
                            isSavingRates = true
                            scope.launch {
                                val res = repository.saveOtpRates(session.agentId, gRate, rRates)
                                isSavingRates = false
                                res.onSuccess {
                                    android.widget.Toast.makeText(
                                        this@AgentMainActivity,
                                        "OTP রেট সফলভাবে সেভ হয়েছে!",
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                }.onFailure { err ->
                                    android.widget.Toast.makeText(
                                        this@AgentMainActivity,
                                        "ত্রুটি: ${err.localizedMessage ?: "সেভ করা যায়নি"}",
                                        android.widget.Toast.LENGTH_LONG
                                    ).show()
                                }
                            }
                        },
                        onSaveMinWithdraw = { amount ->
                            scope.launch {
                                val res = repository.saveMinWithdraw(session.agentId, amount)
                                res.onSuccess {
                                    android.widget.Toast.makeText(
                                        this@AgentMainActivity,
                                        "সর্বনিম্ন উইথড্র ৳ ${String.format(java.util.Locale.US, "%.0f", amount.coerceAtLeast(1.0))} সেভ হয়েছে!",
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                }.onFailure { err ->
                                    android.widget.Toast.makeText(
                                        this@AgentMainActivity,
                                        "ত্রুটি: ${err.localizedMessage ?: "সেভ করা যায়নি"}",
                                        android.widget.Toast.LENGTH_LONG
                                    ).show()
                                }
                            }
                        },
                        onUpdateWithdrawStatus = { reqId, status ->
                            scope.launch {
                                val res = repository.updateWithdrawRequestStatus(session.agentId, reqId, status)
                                res.onSuccess {
                                    val wdRes = repository.fetchWithdrawRequestsOnce(session.agentId)
                                    wdRes.onSuccess { fetched -> manualWithdraws = fetched }
                                    triggerRefreshUsers(showToast = false)
                                    android.widget.Toast.makeText(
                                        this@AgentMainActivity,
                                        "রিকোয়েস্ট আপডেট হয়েছে ($status)",
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                }.onFailure { err ->
                                    android.widget.Toast.makeText(
                                        this@AgentMainActivity,
                                        "ত্রুটি: ${err.localizedMessage ?: "আপডেট ব্যর্থ হয়েছে"}",
                                        android.widget.Toast.LENGTH_LONG
                                    ).show()
                                }
                            }
                        },
                        onAddPaymentMethod = { newMethod ->
                            val clean = newMethod.trim()
                            if (clean.isNotEmpty() && paymentMethods.none { it.equals(clean, ignoreCase = true) }) {
                                scope.launch {
                                    val res = repository.savePaymentMethods(session.agentId, paymentMethods + clean)
                                    res.onFailure { err ->
                                        android.widget.Toast.makeText(
                                            this@AgentMainActivity,
                                            "ত্রুটি: ${err.localizedMessage ?: "মেথড যোগ করা যায়নি"}",
                                            android.widget.Toast.LENGTH_LONG
                                        ).show()
                                    }
                                }
                            }
                        },
                        onRemovePaymentMethod = { methodToRemove ->
                            scope.launch {
                                val updated = paymentMethods.filterNot { it.equals(methodToRemove, ignoreCase = true) }
                                val res = repository.savePaymentMethods(session.agentId, updated)
                                res.onFailure { err ->
                                    android.widget.Toast.makeText(
                                        this@AgentMainActivity,
                                        "ত্রুটি: ${err.localizedMessage ?: "রিমুভ করা যায়নি"}",
                                        android.widget.Toast.LENGTH_LONG
                                    ).show()
                                }
                            }
                        },
                        onRefreshUsers = { showToast -> triggerRefreshUsers(showToast) },
                        onRefreshSession = { triggerRefreshSession(showToast = true) },
                        onAdjustUserBalance = { userUid, delta ->
                            scope.launch {
                                val res = repository.adjustUserBalance(session.agentId, userUid, delta)
                                res.onSuccess {
                                    triggerRefreshUsers(showToast = false)
                                    android.widget.Toast.makeText(
                                        this@AgentMainActivity,
                                        if (delta > 0) "ব্যালেন্স যোগ হয়েছে (+৳ ${String.format(java.util.Locale.US, "%.2f", delta)})"
                                        else "ব্যালেন্স বিয়োগ হয়েছে (-৳ ${String.format(java.util.Locale.US, "%.2f", -delta)})",
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                }.onFailure { err ->
                                    android.widget.Toast.makeText(
                                        this@AgentMainActivity,
                                        "ত্রুটি: ${err.localizedMessage ?: "ব্যালেন্স আপডেট ব্যর্থ হয়েছে"}",
                                        android.widget.Toast.LENGTH_LONG
                                    ).show()
                                }
                            }
                        },
                        onSetUserCustomRate = { userUid, rate ->
                            scope.launch {
                                val res = repository.setUserCustomRate(session.agentId, userUid, rate)
                                res.onSuccess {
                                    triggerRefreshUsers(showToast = false)
                                    android.widget.Toast.makeText(
                                        this@AgentMainActivity,
                                        "VIP রেট আপডেট হয়েছে",
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                }.onFailure { err ->
                                    android.widget.Toast.makeText(
                                        this@AgentMainActivity,
                                        "ত্রুটি: ${err.localizedMessage ?: "রেট আপডেট ব্যর্থ হয়েছে"}",
                                        android.widget.Toast.LENGTH_LONG
                                    ).show()
                                }
                            }
                        },
                        onToggleUserBlocked = { userUid, blocked ->
                            scope.launch {
                                val res = repository.setUserBlocked(session.agentId, userUid, blocked)
                                res.onSuccess {
                                    triggerRefreshUsers(showToast = false)
                                    android.widget.Toast.makeText(
                                        this@AgentMainActivity,
                                        if (blocked) "ইউজার ব্লক করা হয়েছে" else "ইউজার আনব্লক করা হয়েছে",
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                }.onFailure { err ->
                                    android.widget.Toast.makeText(
                                        this@AgentMainActivity,
                                        "ত্রুটি: ${err.localizedMessage ?: "ব্যর্থ হয়েছে"}",
                                        android.widget.Toast.LENGTH_LONG
                                    ).show()
                                }
                            }
                        },
                        onLogout = {
                            authManager.clearSession()
                            currentSession = null
                        }
                    )
                }
            }
        }
    }
}
