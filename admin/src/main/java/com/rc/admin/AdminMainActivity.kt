package com.rc.admin

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.rc.admin.data.AdminAuthGateScreen
import com.rc.admin.data.authStateFlow
import com.rc.admin.data.signOutAdmin
import com.rc.admin.ui.AdminCredentialsScreen
import com.rc.admin.ui.AdminDashboardScreen
import com.rc.admin.ui.theme.AdminTheme
import com.rc.admin.viewmodel.AdminLockStage
import com.rc.admin.viewmodel.AdminViewModel

class AdminMainActivity : ComponentActivity() {

    private val viewModel: AdminViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            AdminTheme {
                val context = LocalContext.current
                val scope = rememberCoroutineScope()
                val credentialManager = remember(context) { CredentialManager.create(context) }
                val authUser by remember { Firebase.auth.authStateFlow() }
                    .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)
                var directAuthUser by remember { mutableStateOf(Firebase.auth.currentUser) }
                LaunchedEffect(authUser) {
                    directAuthUser = authUser
                }

                val activeUser = authUser ?: directAuthUser
                if (activeUser == null) {
                    DisposableEffect(Unit) {
                        viewModel.stopObserving()
                        onDispose {}
                    }
                    AdminAuthGateScreen(onAuthSuccess = {
                        directAuthUser = Firebase.auth.currentUser
                    })
                } else {
                    val uid = activeUser.uid
                    key(uid) {
                        val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                        LaunchedEffect(uid) {
                            viewModel.startObservingAgents(uid)
                        }

                        when (uiState.lockStage) {
                            AdminLockStage.LOADING,
                            AdminLockStage.SETUP_REQUIRED,
                            AdminLockStage.LOCKED -> {
                                val isSetup = uiState.lockStage == AdminLockStage.SETUP_REQUIRED
                                AdminCredentialsScreen(
                                    isSetupMode = isSetup,
                                    isLoadingStage = uiState.lockStage == AdminLockStage.LOADING,
                                    adminEmail = activeUser.email ?: activeUser.displayName ?: uid,
                                    isWorking = uiState.authActionWorking,
                                    errorMessage = uiState.authError,
                                    onClearError = { viewModel.clearAuthError() },
                                    onSubmitCredentials = { username, password ->
                                        if (isSetup) {
                                            viewModel.claimAdminCredentials(uid, username, password)
                                        } else {
                                            viewModel.verifyAdminLogin(username, password)
                                        }
                                    },
                                    onSignOutGoogle = {
                                        viewModel.stopObserving()
                                        signOutAdmin(credentialManager, scope) {
                                            directAuthUser = null
                                        }
                                    }
                                )
                            }

                            AdminLockStage.UNLOCKED -> {
                                AdminDashboardScreen(
                                    adminEmail = activeUser.email ?: activeUser.displayName ?: uid,
                                    adminUsername = uiState.storedCredentials?.username ?: "",
                                    uiState = uiState,
                                    onLockPanel = { viewModel.lockPanel() },
                                    onChangeCredentials = { curPwd, newUser, newPwd, done ->
                                        viewModel.changeAdminCredentials(
                                            adminUid = uid,
                                            currentPassword = curPwd,
                                            newUsername = newUser,
                                            newPassword = newPwd,
                                            onComplete = done
                                        )
                                    },
                                    onSignOut = {
                                        viewModel.stopObserving()
                                        signOutAdmin(credentialManager, scope) {
                                            directAuthUser = null
                                        }
                                    },
                                    onCreateAgent = { name, stex, mk, sl, arzen, chMode, chUrl, username, password, withdrawEnabled, stexActive, mkActive, slActive, arzenActive, done ->
                                        viewModel.createAndDownloadAgentApk(
                                            adminUid = uid,
                                            agentName = name,
                                            stexApiKey = stex,
                                            mkApiKey = mk,
                                            slApiKey = sl,
                                            arzenApiKey = arzen,
                                            channelMode = chMode,
                                            channelUrl = chUrl,
                                            username = username,
                                            password = password,
                                            withdrawEnabled = withdrawEnabled,
                                            stexActive = stexActive,
                                            mkActive = mkActive,
                                            slActive = slActive,
                                            arzenActive = arzenActive,
                                            onComplete = done
                                        )
                                    },
                                    onUpdateAgent = { agentId, name, stex, mk, sl, arzen, chMode, chUrl, username, password, withdrawEnabled, stexActive, mkActive, slActive, arzenActive, done ->
                                        viewModel.updateAgentAndDownload(
                                            adminUid = uid,
                                            agentId = agentId,
                                            agentName = name,
                                            stexApiKey = stex,
                                            mkApiKey = mk,
                                            slApiKey = sl,
                                            arzenApiKey = arzen,
                                            channelMode = chMode,
                                            channelUrl = chUrl,
                                            username = username,
                                            password = password,
                                            withdrawEnabled = withdrawEnabled,
                                            stexActive = stexActive,
                                            mkActive = mkActive,
                                            slActive = slActive,
                                            arzenActive = arzenActive,
                                            onComplete = done
                                        )
                                    },
                                    onToggleAgentPanel = { agent, panelKey, newActive ->
                                        viewModel.updateAgentPanelStates(
                                            adminUid = uid,
                                            agent = agent,
                                            stexActive = if (panelKey == "stex") newActive else agent.stexActive,
                                            mkActive = if (panelKey == "mk") newActive else agent.mkActive,
                                            slActive = if (panelKey == "sl") newActive else agent.slActive,
                                            arzenActive = if (panelKey == "arzen") newActive else agent.arzenActive
                                        )
                                    },
                                    onBuildUniversalUpdateApk = { verName, done ->
                                        viewModel.buildUniversalUpdateApk(uid, verName, done)
                                    },
                                    onPublishAppUpdate = { vCode, vName, apkUrl, notes, mandatory, done ->
                                        viewModel.publishAppUpdate(uid, vCode, vName, apkUrl, notes, mandatory, done)
                                    },
                                    onClearAppUpdate = { done ->
                                        viewModel.clearAppUpdate(uid, done)
                                    },
                                    onDownloadAgentApk = { agent ->
                                        viewModel.downloadApkForAgent(agent)
                                    },
                                    onUpdateBlockStates = { agent, blockWorker, blockPortal ->
                                        viewModel.updateAgentBlockStates(
                                            adminUid = uid,
                                            agent = agent,
                                            blockWorkerApp = blockWorker,
                                            blockAgentPortal = blockPortal
                                        )
                                    },
                                    onRemoveAgent = { agent ->
                                        viewModel.removeAgent(uid, agent)
                                    },
                                    onSendBroadcastNotice = { title, message, done ->
                                        viewModel.sendBroadcastNotice(uid, title, message, done)
                                    },
                                    onDeleteBroadcastNotice = { noticeId ->
                                        viewModel.deleteBroadcastNotice(noticeId)
                                    },
                                    onSaveGlobalChannel = { enabled, url, done ->
                                        viewModel.saveGlobalChannelSettings(uid, enabled, url, done)
                                    },
                                    onClearBanner = { viewModel.clearBanner() },
                                    onDismissBuiltApk = { viewModel.dismissBuiltApkSheet() },
                                    onUserSearchQueryChange = { query -> viewModel.setUserSearchQuery(query) },
                                    onSelectUserAgentFilter = { agentId -> viewModel.setSelectedUserAgentFilter(agentId) },
                                    onToggleUserBlock = { user, blocked -> viewModel.toggleAgentUserBlocked(user, blocked) },
                                    onPublishUserUpdate = { user, vCode, vName, apkUrl, notes, mandatory, done -> viewModel.publishUserAppUpdate(uid, user, vCode, vName, apkUrl, notes, mandatory, done) },
                                    onClearUserUpdate = { user, done -> viewModel.clearUserAppUpdate(uid, user, done) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
