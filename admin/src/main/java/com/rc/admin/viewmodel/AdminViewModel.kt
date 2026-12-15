package com.rc.admin.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rc.admin.apk.AgentApkBuilder
import com.rc.admin.apk.BuiltAgentApk
import com.rc.admin.data.AdminAgentDoc
import com.rc.admin.data.AdminAgentUserDoc
import com.rc.admin.data.AdminCredentialsDoc
import com.rc.admin.data.AdminRepository
import com.rc.admin.data.AppSettingsDoc
import com.rc.admin.data.AppUpdateDoc
import com.rc.admin.data.BroadcastNoticeDoc
import com.rc.admin.data.PasswordHasher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AdminLockStage {
    LOADING,
    SETUP_REQUIRED,
    LOCKED,
    UNLOCKED
}

data class AdminUiState(
    val lockStage: AdminLockStage = AdminLockStage.LOADING,
    val storedCredentials: AdminCredentialsDoc? = null,
    val authActionWorking: Boolean = false,
    val authError: String? = null,
    val agents: List<AdminAgentDoc> = emptyList(),
    val agentUsers: List<AdminAgentUserDoc> = emptyList(),
    val isLoadingUsers: Boolean = false,
    val userSearchQuery: String = "",
    val selectedUserAgentFilter: String? = null,
    val notices: List<BroadcastNoticeDoc> = emptyList(),
    val channelSettings: AppSettingsDoc? = null,
    val appUpdate: AppUpdateDoc? = null,
    val userAppUpdates: Map<String, AppUpdateDoc> = emptyMap(),
    val isLoadingList: Boolean = true,
    val isWorking: Boolean = false,
    val isBuildingUpdateApk: Boolean = false,
    val buildingAgentId: String? = null,
    val statusBanner: String? = null,
    val isErrorBanner: Boolean = false,
    val lastBuiltApk: BuiltAgentApk? = null
)

class AdminViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = AdminRepository(application)
    private val _uiState = MutableStateFlow(AdminUiState())
    val uiState: StateFlow<AdminUiState> = _uiState.asStateFlow()

    private var observeAgentsJob: Job? = null
    private var observeAgentUsersJob: Job? = null
    private var observeCredsJob: Job? = null
    private var observeNoticesJob: Job? = null
    private var observeSettingsJob: Job? = null
    private var observeUpdateJob: Job? = null
    private var observeUserUpdatesJob: Job? = null
    private var observedUid: String? = null
    private var lastObservedAgentKeys: List<Pair<String, String>> = emptyList()

    fun startObservingAgents(adminUid: String) {
        if (observedUid == adminUid && observeCredsJob?.isActive == true) return
        observedUid = adminUid
        observeAgentsJob?.cancel()
        observeAgentUsersJob?.cancel()
        observeCredsJob?.cancel()
        observeNoticesJob?.cancel()
        observeSettingsJob?.cancel()
        observeUpdateJob?.cancel()
        observeUserUpdatesJob?.cancel()
        lastObservedAgentKeys = emptyList()

        _uiState.update {
            it.copy(
                lockStage = AdminLockStage.LOADING,
                isLoadingList = true,
                authError = null
            )
        }

        observeCredsJob = viewModelScope.launch {
            repo.observeAdminCredentials(adminUid).collect { result ->
                result.fold(
                    onSuccess = { creds ->
                        _uiState.update { cur ->
                            val nextStage = when {
                                creds == null -> AdminLockStage.SETUP_REQUIRED
                                cur.lockStage == AdminLockStage.UNLOCKED -> AdminLockStage.UNLOCKED
                                else -> AdminLockStage.LOCKED
                            }
                            cur.copy(
                                storedCredentials = creds,
                                lockStage = nextStage,
                                authError = null
                            )
                        }
                    },
                    onFailure = { err ->
                        _uiState.update {
                            it.copy(
                                lockStage = AdminLockStage.LOCKED,
                                authError = err.localizedMessage ?: "অ্যাডমিন ক্রেডেনশিয়াল যাচাই করা যায়নি।"
                            )
                        }
                    }
                )
            }
        }

        observeAgentsJob = viewModelScope.launch {
            repo.observeAgents(adminUid).collect { result ->
                result.fold(
                    onSuccess = { list ->
                        _uiState.update {
                            it.copy(
                                agents = list,
                                isLoadingList = false
                            )
                        }
                        val nextKeys = list.map { it.id to it.agentName }
                        if (nextKeys != lastObservedAgentKeys) {
                            lastObservedAgentKeys = nextKeys
                            observeAgentUsersJob?.cancel()
                            if (list.isEmpty()) {
                                _uiState.update { it.copy(agentUsers = emptyList(), isLoadingUsers = false) }
                            } else {
                                _uiState.update { it.copy(isLoadingUsers = true) }
                                observeAgentUsersJob = viewModelScope.launch {
                                    repo.observeUsersForAgents(list).collect { userRes ->
                                        userRes.fold(
                                            onSuccess = { users ->
                                                _uiState.update { it.copy(agentUsers = users, isLoadingUsers = false) }
                                            },
                                            onFailure = {
                                                _uiState.update { it.copy(isLoadingUsers = false) }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    },
                    onFailure = { err ->
                        _uiState.update {
                            it.copy(
                                isLoadingList = false,
                                statusBanner = err.localizedMessage ?: "Firestore ডেটা লোড করতে সমস্যা হয়েছে।",
                                isErrorBanner = true
                            )
                        }
                    }
                )
            }
        }

        observeNoticesJob = viewModelScope.launch {
            repo.observeBroadcastNotices(adminUid).collect { result ->
                result.onSuccess { list ->
                    _uiState.update { it.copy(notices = list) }
                }
            }
        }

        observeSettingsJob = viewModelScope.launch {
            repo.observeChannelSettings(adminUid).collect { result ->
                result.onSuccess { doc ->
                    _uiState.update { it.copy(channelSettings = doc) }
                }
            }
        }

        observeUpdateJob = viewModelScope.launch {
            repo.observeAppUpdate(adminUid).collect { result ->
                result.onSuccess { doc ->
                    _uiState.update { it.copy(appUpdate = doc) }
                }
            }
        }

        observeUserUpdatesJob = viewModelScope.launch {
            repo.observeUserAppUpdates(adminUid).collect { result ->
                result.onSuccess { mapped ->
                    _uiState.update { it.copy(userAppUpdates = mapped) }
                }
            }
        }
    }

    fun stopObserving() {
        observeAgentsJob?.cancel()
        observeAgentUsersJob?.cancel()
        observeCredsJob?.cancel()
        observeNoticesJob?.cancel()
        observeSettingsJob?.cancel()
        observeUpdateJob?.cancel()
        observeUserUpdatesJob?.cancel()
        observeAgentsJob = null
        observeAgentUsersJob = null
        observeCredsJob = null
        observeNoticesJob = null
        observeSettingsJob = null
        observeUpdateJob = null
        observeUserUpdatesJob = null
        observedUid = null
        lastObservedAgentKeys = emptyList()
        _uiState.value = AdminUiState(lockStage = AdminLockStage.LOADING, isLoadingList = false)
    }

    fun claimAdminCredentials(adminUid: String, username: String, password: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(authActionWorking = true, authError = null) }
            val result = repo.claimAdminCredentials(adminUid, username, password)
            result.fold(
                onSuccess = { doc ->
                    _uiState.update {
                        it.copy(
                            authActionWorking = false,
                            storedCredentials = doc,
                            lockStage = AdminLockStage.UNLOCKED,
                            authError = null
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            authActionWorking = false,
                            authError = err.localizedMessage ?: "ক্রেডেনশিয়াল সেভ করা যায়নি।"
                        )
                    }
                }
            )
        }
    }

    fun verifyAdminLogin(username: String, password: String) {
        val doc = _uiState.value.storedCredentials ?: run {
            _uiState.update { it.copy(authError = "কোনো সেভ করা অ্যাডমিন অ্যাকাউন্ট পাওয়া যায়নি।") }
            return
        }
        val cleanUser = username.trim()
        if (cleanUser.isEmpty() || password.isEmpty()) {
            _uiState.update { it.copy(authError = "ইউজারনেম এবং পাসওয়ার্ড উভয়ই দিন।") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(authActionWorking = true, authError = null) }
            val valid = withContext(Dispatchers.Default) {
                cleanUser == doc.username &&
                    PasswordHasher.verifyPassword(password, doc.passwordSalt, doc.passwordHash)
            }
            if (valid) {
                _uiState.update {
                    it.copy(
                        authActionWorking = false,
                        lockStage = AdminLockStage.UNLOCKED,
                        authError = null
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        authActionWorking = false,
                        authError = "ভুল ইউজারনেম অথবা পাসওয়ার্ড।"
                    )
                }
            }
        }
    }

    fun lockPanel() {
        _uiState.update { cur ->
            val next = if (cur.storedCredentials != null) AdminLockStage.LOCKED else AdminLockStage.SETUP_REQUIRED
            cur.copy(lockStage = next, authError = null)
        }
    }

    fun changeAdminCredentials(
        adminUid: String,
        currentPassword: String,
        newUsername: String,
        newPassword: String,
        onComplete: (Boolean, String?) -> Unit
    ) {
        val currentDoc = _uiState.value.storedCredentials
        if (currentDoc == null) {
            onComplete(false, "বর্তমান ক্রেডেনশিয়াল লোড হয়নি।")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isWorking = true) }
            val currentOk = withContext(Dispatchers.Default) {
                PasswordHasher.verifyPassword(
                    currentPassword,
                    currentDoc.passwordSalt,
                    currentDoc.passwordHash
                )
            }
            if (!currentOk) {
                _uiState.update { it.copy(isWorking = false) }
                onComplete(false, "বর্তমান পাসওয়ার্ড সঠিক নয়।")
                return@launch
            }
            val result = repo.updateAdminCredentials(adminUid, newUsername, newPassword)
            result.fold(
                onSuccess = { updated ->
                    _uiState.update {
                        it.copy(
                            isWorking = false,
                            storedCredentials = updated,
                            statusBanner = "অ্যাডমিন ইউজারনেম ও পাসওয়ার্ড আপডেট হয়েছে।",
                            isErrorBanner = false
                        )
                    }
                    onComplete(true, null)
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isWorking = false) }
                    onComplete(false, err.localizedMessage ?: "আপডেট করা যায়নি।")
                }
            )
        }
    }

    fun clearAuthError() {
        _uiState.update { it.copy(authError = null) }
    }

    fun clearBanner() {
        _uiState.update { it.copy(statusBanner = null, isErrorBanner = false) }
    }

    fun dismissBuiltApkSheet() {
        _uiState.update { it.copy(lastBuiltApk = null) }
    }

    fun createAndDownloadAgentApk(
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
        arzenActive: Boolean = true,
        onComplete: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isWorking = true, statusBanner = null, isErrorBanner = false) }
            val created = repo.createAgent(
                adminUid = adminUid,
                agentName = agentName,
                stexApiKey = stexApiKey,
                mkApiKey = mkApiKey,
                slApiKey = slApiKey,
                arzenApiKey = arzenApiKey,
                channelMode = channelMode,
                channelUrl = channelUrl,
                username = username,
                password = password,
                withdrawEnabled = withdrawEnabled,
                stexActive = stexActive,
                mkActive = mkActive,
                slActive = slActive,
                arzenActive = arzenActive
            )
            created.fold(
                onSuccess = { agentDoc ->
                    val buildResult = AgentApkBuilder.buildAndExportAgentApk(getApplication(), agentDoc)
                    buildResult.fold(
                        onSuccess = { built ->
                            _uiState.update {
                                it.copy(
                                    isWorking = false,
                                    lastBuiltApk = built,
                                    statusBanner = "\"${agentDoc.agentName}\" এর জন্য লকড APK তৈরি হয়েছে (${built.downloadsDisplayPath})।",
                                    isErrorBanner = false
                                )
                            }
                            onComplete(true)
                        },
                        onFailure = { buildErr ->
                            _uiState.update {
                                it.copy(
                                    isWorking = false,
                                    statusBanner = "এজেন্ট সেভ হয়েছে, কিন্তু APK তৈরিতে সমস্যা: ${buildErr.localizedMessage}",
                                    isErrorBanner = true
                                )
                            }
                            onComplete(true)
                        }
                    )
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isWorking = false,
                            statusBanner = err.localizedMessage ?: "এজেন্ট সেভ করা যায়নি।",
                            isErrorBanner = true
                        )
                    }
                    onComplete(false)
                }
            )
        }
    }

    fun updateAgentAndDownload(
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
        arzenActive: Boolean = true,
        onComplete: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isWorking = true, statusBanner = null, isErrorBanner = false) }
            val updated = repo.updateAgent(
                adminUid = adminUid,
                agentId = agentId,
                agentName = agentName,
                stexApiKey = stexApiKey,
                mkApiKey = mkApiKey,
                slApiKey = slApiKey,
                arzenApiKey = arzenApiKey,
                channelMode = channelMode,
                channelUrl = channelUrl,
                username = username,
                password = password,
                withdrawEnabled = withdrawEnabled,
                stexActive = stexActive,
                mkActive = mkActive,
                slActive = slActive,
                arzenActive = arzenActive
            )
            updated.fold(
                onSuccess = { agentDoc ->
                    val buildResult = AgentApkBuilder.buildAndExportAgentApk(getApplication(), agentDoc)
                    buildResult.fold(
                        onSuccess = { built ->
                            _uiState.update {
                                it.copy(
                                    isWorking = false,
                                    lastBuiltApk = built,
                                    statusBanner = "\"${agentDoc.agentName}\" আপডেট ও নতুন APK ডাউনলোড সম্পন্ন।",
                                    isErrorBanner = false
                                )
                            }
                            onComplete(true)
                        },
                        onFailure = { buildErr ->
                            _uiState.update {
                                it.copy(
                                    isWorking = false,
                                    statusBanner = "আপডেট হয়েছে, তবে APK তৈরিতে সমস্যা: ${buildErr.localizedMessage}",
                                    isErrorBanner = true
                                )
                            }
                            onComplete(true)
                        }
                    )
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isWorking = false,
                            statusBanner = err.localizedMessage ?: "আপডেট করা যায়নি।",
                            isErrorBanner = true
                        )
                    }
                    onComplete(false)
                }
            )
        }
    }

    fun downloadApkForAgent(agent: AdminAgentDoc) {
        viewModelScope.launch {
            _uiState.update { it.copy(buildingAgentId = agent.id, statusBanner = null, isErrorBanner = false) }
            val result = AgentApkBuilder.buildAndExportAgentApk(getApplication(), agent)
            result.fold(
                onSuccess = { built ->
                    _uiState.update {
                        it.copy(
                            buildingAgentId = null,
                            lastBuiltApk = built,
                            statusBanner = "\"${agent.agentName}\" APK ডাউনলোড হয়েছে: ${built.downloadsDisplayPath}",
                            isErrorBanner = false
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            buildingAgentId = null,
                            statusBanner = "APK তৈরি ব্যর্থ: ${err.localizedMessage}",
                            isErrorBanner = true
                        )
                    }
                }
            )
        }
    }

    fun updateAgentBlockStates(
        adminUid: String,
        agent: AdminAgentDoc,
        blockWorkerApp: Boolean,
        blockAgentPortal: Boolean
    ) {
        viewModelScope.launch {
            val result = repo.setAgentBlockStates(
                adminUid = adminUid,
                agentId = agent.id,
                blockWorkerApp = blockWorkerApp,
                blockAgentPortal = blockAgentPortal
            )
            result.fold(
                onSuccess = {
                    val msg = when {
                        blockWorkerApp && blockAgentPortal ->
                            "\"${agent.agentName}\" এর Worker APK ও RC AJENT পোর্টাল উভয়ই ব্লক করা হয়েছে।"
                        blockAgentPortal ->
                            "\"${agent.agentName}\" এর শুধুমাত্র RC AJENT পোর্টাল ব্লক করা হয়েছে (Worker অ্যাপ চালু আছে)।"
                        blockWorkerApp ->
                            "\"${agent.agentName}\" এর শুধুমাত্র Worker APK ও API ব্লক করা হয়েছে (RC AJENT চালু আছে)।"
                        else ->
                            "\"${agent.agentName}\" এর সব অ্যাক্সেস পুনরায় অ্যাক্টিভ করা হয়েছে।"
                    }
                    _uiState.update { it.copy(statusBanner = msg, isErrorBanner = false) }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            statusBanner = err.localizedMessage ?: "স্ট্যাটাস পরিবর্তন করা যায়নি।",
                            isErrorBanner = true
                        )
                    }
                }
            )
        }
    }

    fun removeAgent(adminUid: String, agent: AdminAgentDoc) {
        viewModelScope.launch {
            val result = repo.deleteAgent(adminUid, agent.id)
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            statusBanner = "\"${agent.agentName}\" স্থায়ীভাবে রিমুভ ও ব্লক করা হয়েছে।",
                            isErrorBanner = false
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            statusBanner = err.localizedMessage ?: "এজেন্ট রিমুভ করা যায়নি।",
                            isErrorBanner = true
                        )
                    }
                }
            )
        }
    }

    fun sendBroadcastNotice(
        adminUid: String,
        title: String,
        message: String,
        onComplete: (Boolean, String?) -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isWorking = true) }
            val result = repo.sendBroadcastNotice(adminUid, title, message)
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isWorking = false,
                            statusBanner = "সব ইউজার অ্যাপে লাইভ নোটিশ পাঠানো হয়েছে!",
                            isErrorBanner = false
                        )
                    }
                    onComplete(true, null)
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isWorking = false) }
                    onComplete(false, err.localizedMessage ?: "নোটিশ পাঠানো যায়নি।")
                }
            )
        }
    }

    fun deleteBroadcastNotice(noticeId: String) {
        viewModelScope.launch {
            val result = repo.deleteBroadcastNotice(noticeId)
            result.onFailure { err ->
                _uiState.update {
                    it.copy(
                        statusBanner = err.localizedMessage ?: "নোটিশ ডিলিট করা যায়নি।",
                        isErrorBanner = true
                    )
                }
            }
        }
    }

    fun saveGlobalChannelSettings(
        adminUid: String,
        enabled: Boolean,
        url: String,
        onComplete: (Boolean, String?) -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isWorking = true) }
            val result = repo.saveChannelSettings(adminUid, enabled, url)
            result.fold(
                onSuccess = {
                    val msg = if (enabled) {
                        "সব অ্যাপের চ্যানেল লিংক আপডেট হয়েছে।"
                    } else {
                        "সব অ্যাপ থেকে চ্যানেল লিংক হাইড করা হয়েছে।"
                    }
                    _uiState.update {
                        it.copy(
                            isWorking = false,
                            statusBanner = msg,
                            isErrorBanner = false
                        )
                    }
                    onComplete(true, null)
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isWorking = false) }
                    onComplete(false, err.localizedMessage ?: "সেটিংস সেভ করা যায়নি।")
                }
            )
        }
    }

    fun updateAgentPanelStates(
        adminUid: String,
        agent: AdminAgentDoc,
        stexActive: Boolean,
        mkActive: Boolean,
        slActive: Boolean,
        arzenActive: Boolean
    ) {
        viewModelScope.launch {
            val result = repo.setAgentPanelStates(
                adminUid = adminUid,
                agent = agent,
                stexActive = stexActive,
                mkActive = mkActive,
                slActive = slActive,
                arzenActive = arzenActive
            )
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            statusBanner = "\"${agent.agentName}\" এর প্যানেল সেটিংস আপডেট হয়েছে।",
                            isErrorBanner = false
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            statusBanner = err.localizedMessage ?: "প্যানেল স্ট্যাটাস পরিবর্তন করা যায়নি।",
                            isErrorBanner = true
                        )
                    }
                }
            )
        }
    }

    fun buildUniversalUpdateApk(
        adminUid: String,
        versionName: String,
        onComplete: (Boolean, String?) -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBuildingUpdateApk = true) }
            val result = AgentApkBuilder.buildUniversalUpdateApk(
                context = getApplication(),
                adminUid = adminUid,
                versionName = versionName
            )
            result.fold(
                onSuccess = { built ->
                    _uiState.update {
                        it.copy(
                            isBuildingUpdateApk = false,
                            lastBuiltApk = built,
                            statusBanner = "Update APK তৈরি হয়েছে: ${built.downloadsDisplayPath}",
                            isErrorBanner = false
                        )
                    }
                    onComplete(true, built.downloadsDisplayPath)
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isBuildingUpdateApk = false,
                            statusBanner = "Update APK তৈরি ব্যর্থ: ${err.localizedMessage}",
                            isErrorBanner = true
                        )
                    }
                    onComplete(false, err.localizedMessage ?: "APK তৈরি ব্যর্থ হয়েছে।")
                }
            )
        }
    }

    fun publishAppUpdate(
        adminUid: String,
        versionCode: Int,
        versionName: String,
        apkUrl: String,
        notes: String,
        mandatory: Boolean,
        onComplete: (Boolean, String?) -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isWorking = true) }
            val result = repo.publishAppUpdate(
                adminUid = adminUid,
                versionCode = versionCode,
                versionName = versionName,
                apkUrl = apkUrl,
                notes = notes,
                mandatory = mandatory
            )
            result.fold(
                onSuccess = { doc ->
                    _uiState.update {
                        it.copy(
                            isWorking = false,
                            appUpdate = doc,
                            statusBanner = "নতুন আপডেট (v${doc.versionName}) সব ইউজারদের জন্য পাবলিশ হয়েছে!",
                            isErrorBanner = false
                        )
                    }
                    onComplete(true, null)
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isWorking = false) }
                    onComplete(false, err.localizedMessage ?: "আপডেট পাবলিশ করা যায়নি।")
                }
            )
        }
    }

    fun clearAppUpdate(
        adminUid: String,
        onComplete: (Boolean, String?) -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isWorking = true) }
            val result = repo.clearAppUpdate(adminUid)
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isWorking = false,
                            appUpdate = null,
                            statusBanner = "পাবলিশ করা আপডেট নোটিশ বন্ধ করা হয়েছে।",
                            isErrorBanner = false
                        )
                    }
                    onComplete(true, null)
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isWorking = false) }
                    onComplete(false, err.localizedMessage ?: "আপডেট বন্ধ করা যায়নি।")
                }
            )
        }
    }

    fun setUserSearchQuery(query: String) {
        _uiState.update { it.copy(userSearchQuery = query) }
    }

    fun setSelectedUserAgentFilter(agentId: String?) {
        _uiState.update { it.copy(selectedUserAgentFilter = agentId?.takeIf { id -> id.isNotBlank() }) }
    }

    fun toggleAgentUserBlocked(user: AdminAgentUserDoc, blocked: Boolean) {
        viewModelScope.launch {
            val result = repo.setAgentUserBlocked(user.agentId, user.userUid, blocked)
            result.fold(
                onSuccess = {
                    val label = if (blocked) "ব্লক" else "আনব্লক"
                    _uiState.update {
                        it.copy(
                            statusBanner = "\"${user.userName}\" (${user.agentName}) কে $label করা হয়েছে।",
                            isErrorBanner = false
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            statusBanner = err.localizedMessage ?: "ইউজারের স্ট্যাটাস পরিবর্তন করা যায়নি।",
                            isErrorBanner = true
                        )
                    }
                }
            )
        }
    }

    fun publishUserAppUpdate(
        adminUid: String,
        targetUser: AdminAgentUserDoc,
        versionCode: Int,
        versionName: String,
        apkUrl: String,
        notes: String,
        mandatory: Boolean,
        onComplete: (Boolean, String?) -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isWorking = true) }
            val result = repo.publishUserAppUpdate(
                adminUid = adminUid,
                userUid = targetUser.userUid,
                versionCode = versionCode,
                versionName = versionName,
                apkUrl = apkUrl,
                notes = notes,
                mandatory = mandatory
            )
            result.fold(
                onSuccess = { doc ->
                    _uiState.update { cur ->
                        cur.copy(
                            isWorking = false,
                            userAppUpdates = cur.userAppUpdates + (targetUser.userUid to doc),
                            statusBanner = "\"${targetUser.userName}\" এর জন্য আপডেট (v${doc.versionName}) পাবলিশ হয়েছে!",
                            isErrorBanner = false
                        )
                    }
                    onComplete(true, null)
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isWorking = false) }
                    onComplete(false, err.localizedMessage ?: "ইউজারের আপডেট পাবলিশ করা যায়নি।")
                }
            )
        }
    }

    fun clearUserAppUpdate(
        adminUid: String,
        targetUser: AdminAgentUserDoc,
        onComplete: (Boolean, String?) -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isWorking = true) }
            val result = repo.clearUserAppUpdate(adminUid, targetUser.userUid)
            result.fold(
                onSuccess = {
                    _uiState.update { cur ->
                        cur.copy(
                            isWorking = false,
                            userAppUpdates = cur.userAppUpdates - targetUser.userUid,
                            statusBanner = "\"${targetUser.userName}\" এর নির্দিষ্ট আপডেট বন্ধ করা হয়েছে।",
                            isErrorBanner = false
                        )
                    }
                    onComplete(true, null)
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isWorking = false) }
                    onComplete(false, err.localizedMessage ?: "ইউজারের আপডেট বন্ধ করা যায়নি।")
                }
            )
        }
    }
}
