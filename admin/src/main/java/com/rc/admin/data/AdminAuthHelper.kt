package com.rc.admin.data

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.OAuthProvider
import com.google.firebase.auth.auth
import com.rc.admin.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID

private tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

sealed class OAuthBridgeState {
    data object Idle : OAuthBridgeState()
    data object WaitingBrowser : OAuthBridgeState()
    data object Exchanging : OAuthBridgeState()
    data object Succeeded : OAuthBridgeState()
    data class Error(val message: String) : OAuthBridgeState()
}

object AdminOAuthBridge {
    private const val PREFS_NAME = "admin_oauth_pending"
    private const val KEY_SESSION_ID = "session_id"
    private const val KEY_EVENT_ID = "event_id"
    private const val KEY_CREATED_AT = "created_at_ms"

    // SHA-1 registered on the Firebase Auth Android client for com.rc.tools.admin
    private const val REGISTERED_FIREBASE_SHA1 = "5264e5081ac1a99a0faee467b42676ebb134f596"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var exchangeJob: Job? = null
    private var cancelWaitJob: Job? = null

    private val _state = MutableStateFlow<OAuthBridgeState>(OAuthBridgeState.Idle)
    val state: StateFlow<OAuthBridgeState> = _state.asStateFlow()

    fun resetToIdle() {
        cancelWaitJob?.cancel()
        _state.value = OAuthBridgeState.Idle
    }

    fun launchBrowserSignIn(context: Context) {
        cancelWaitJob?.cancel()
        val appContext = context.applicationContext
        val apiKey = appContext.getString(R.string.google_api_key).trim()
        val projectId = appContext.getString(R.string.project_id).trim()
        val appName = appContext.getString(R.string.app_name).trim()
        val authDomain = "$projectId.firebaseapp.com"

        val sessionId = UUID.randomUUID().toString().replace("-", "")
        val eventId = UUID.randomUUID().toString().replace("-", "")

        appContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SESSION_ID, sessionId)
            .putString(KEY_EVENT_ID, eventId)
            .putLong(KEY_CREATED_AT, System.currentTimeMillis())
            .commit()

        val authUri = Uri.Builder()
            .scheme("https")
            .authority(authDomain)
            .appendEncodedPath("__/auth/handler")
            .appendQueryParameter("apiKey", apiKey)
            .appendQueryParameter("appName", "[DEFAULT]")
            .appendQueryParameter("authType", "signInWithRedirect")
            .appendQueryParameter("eid", "p")
            .appendQueryParameter("v", "X25.0.0")
            .appendQueryParameter("providerId", "google.com")
            .appendQueryParameter("apn", appContext.packageName)
            .appendQueryParameter("sha1Cert", REGISTERED_FIREBASE_SHA1)
            .appendQueryParameter("publicKey", "1")
            .appendQueryParameter("sessionId", sessionId)
            .appendQueryParameter("eventId", eventId)
            .appendQueryParameter("appDisplayName", appName)
            .appendQueryParameter("customParameters", "{\"prompt\":\"select_account\"}")
            .build()

        _state.value = OAuthBridgeState.WaitingBrowser

        val browserIntent = Intent(Intent.ACTION_VIEW, authUri).apply {
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        try {
            context.startActivity(browserIntent)
        } catch (e: Exception) {
            clearSessionPrefs(appContext)
            _state.value = OAuthBridgeState.Idle
            throw e
        }
    }

    fun onHostResumed() {
        if (_state.value != OAuthBridgeState.WaitingBrowser) return
        cancelWaitJob?.cancel()
        cancelWaitJob = scope.launch {
            delay(800L)
            if (_state.value == OAuthBridgeState.WaitingBrowser) {
                _state.value = OAuthBridgeState.Idle
            }
        }
    }

    fun handleCallbackIntent(context: Context, intent: Intent?) {
        cancelWaitJob?.cancel()
        val appContext = context.applicationContext
        val link = intent?.getStringExtra("link")?.takeIf { it.isNotBlank() }
            ?: intent?.data?.getQueryParameter("link")?.takeIf { it.isNotBlank() }
        val firebaseError = intent?.getStringExtra("firebaseError")?.takeIf { it.isNotBlank() }
            ?: intent?.data?.getQueryParameter("firebaseError")?.takeIf { it.isNotBlank() }

        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val sessionId = prefs.getString(KEY_SESSION_ID, "").orEmpty()
        clearSessionPrefs(appContext)

        if (!firebaseError.isNullOrBlank()) {
            _state.value = OAuthBridgeState.Error(parseFirebaseError(firebaseError))
            return
        }
        if (link.isNullOrBlank()) {
            _state.value = OAuthBridgeState.Error("Google Sign-In অসম্পূর্ণ ছিল বা বাতিল হয়েছে।")
            return
        }

        _state.value = OAuthBridgeState.Exchanging
        exchangeJob?.cancel()
        exchangeJob = scope.launch {
            try {
                completeCallbackSignIn(appContext, link, sessionId)
                _state.value = OAuthBridgeState.Succeeded
            } catch (c: CancellationException) {
                throw c
            } catch (e: Exception) {
                Log.e("AdminAuth", "Browser OAuth exchange failed", e)
                _state.value = OAuthBridgeState.Error(
                    e.localizedMessage ?: "Google Sign-In সম্পন্ন হয়নি। আবার চেষ্টা করুন।"
                )
            }
        }
    }

    private fun clearSessionPrefs(context: Context) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_SESSION_ID)
            .remove(KEY_EVENT_ID)
            .remove(KEY_CREATED_AT)
            .commit()
    }

    private suspend fun completeCallbackSignIn(
        appContext: Context,
        link: String,
        sessionId: String
    ) {
        val apiKey = appContext.getString(R.string.google_api_key).trim()
        val idpTokens = withContext(Dispatchers.IO) {
            exchangeRequestUriForGoogleTokens(
                apiKey = apiKey,
                packageName = appContext.packageName,
                requestUri = link,
                sessionId = sessionId
            )
        }

        val credential = when {
            idpTokens.first.isNotBlank() -> GoogleAuthProvider.getCredential(idpTokens.first, null)
            idpTokens.second.isNotBlank() ->
                OAuthProvider.newCredentialBuilder("google.com")
                    .setAccessToken(idpTokens.second)
                    .build()
            else -> throw IllegalStateException("Google OAuth টোকেন পাওয়া যায়নি। আবার চেষ্টা করুন।")
        }

        Firebase.auth.signInWithCredential(credential).await()
        if (Firebase.auth.currentUser == null) {
            throw IllegalStateException("Firebase Auth সেশন তৈরি হয়নি। আবার চেষ্টা করুন।")
        }
    }

    private fun parseFirebaseError(raw: String): String {
        return try {
            val json = JSONObject(raw)
            json.optString("message").takeIf { it.isNotBlank() } ?: raw
        } catch (_: Exception) {
            raw
        }
    }

    private fun exchangeRequestUriForGoogleTokens(
        apiKey: String,
        packageName: String,
        requestUri: String,
        sessionId: String
    ): Pair<String, String> {
        val endpoint = "https://identitytoolkit.googleapis.com/v1/accounts:signInWithIdp?key=" +
            URLEncoder.encode(apiKey, "UTF-8")
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 20000
            readTimeout = 20000
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("X-Android-Package", packageName)
        }

        try {
            val body = JSONObject().apply {
                put("requestUri", requestUri)
                if (sessionId.isNotBlank()) {
                    put("sessionId", sessionId)
                }
                put("returnSecureToken", true)
                put("returnIdpCredential", true)
            }.toString()

            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(body)
                writer.flush()
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.let {
                BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { r -> r.readText() }
            }.orEmpty()

            if (code !in 200..299) {
                val errMsg = try {
                    JSONObject(text).optJSONObject("error")?.optString("message")
                } catch (_: Exception) {
                    null
                }
                throw IllegalStateException(
                    errMsg?.takeIf { it.isNotBlank() } ?: "Google token exchange ব্যর্থ হয়েছে ($code)"
                )
            }

            val respJson = JSONObject(text)
            val oauthIdToken = respJson.optString("oauthIdToken")
            val oauthAccessToken = respJson.optString("oauthAccessToken")
            return oauthIdToken to oauthAccessToken
        } finally {
            conn.disconnect()
        }
    }
}

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

fun attemptAdminAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    if (AdminOAuthBridge.state.value != OAuthBridgeState.Idle) {
        onUnauthenticated()
        return
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

fun startBrowserGoogleSignIn(
    context: Context,
    onAuthError: (String) -> Unit
) {
    try {
        AdminOAuthBridge.launchBrowserSignIn(context)
    } catch (e: Exception) {
        Log.e("AdminAuth", "Browser Google Sign-In launch failed", e)
        AdminOAuthBridge.resetToIdle()
        onAuthError(e.localizedMessage ?: "ব্রাউজার চালু করা যায়নি। Chrome বা যেকোনো ব্রাউজার ইনস্টল আছে কিনা দেখুন।")
    }
}

fun onAdminGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: (String) -> Unit = {}
) {
    val activity = context.findActivity() ?: run {
        onAuthError("Unable to launch Google Sign-In without an Activity context")
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        startBrowserGoogleSignIn(context, onAuthError)
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                startBrowserGoogleSignIn(context, onAuthError)
            }
        } catch (c: CancellationException) {
            throw c
        } catch (e: Exception) {
            val msg = e.message.orEmpty()
            val isReauthFailure = msg.contains("Account reauth failed", ignoreCase = true) ||
                msg.contains("reauth", ignoreCase = true) ||
                msg.contains("16", ignoreCase = true)
            val isGenuineUserCancel = e is GetCredentialCancellationException &&
                !isReauthFailure &&
                (msg.contains("User cancelled", ignoreCase = true) ||
                 msg.contains("canceled by user", ignoreCase = true))

            if (isGenuineUserCancel) {
                Log.w("AdminAuth", "Google Sign-In cancelled by user")
                onAuthCancelled("Google Sign-In বাতিল করা হয়েছে।")
                return@launch
            }

            Log.w("AdminAuth", "CredentialManager failed ($e), launching resilient Browser Google Sign-In")
            startBrowserGoogleSignIn(context, onAuthError)
        }
    }
}

fun signOutAdmin(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                AdminOAuthBridge.resetToIdle()
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("AdminAuth", "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}

@Composable
fun AdminAuthGateScreen(onAuthSuccess: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val latestOnAuthSuccess by rememberUpdatedState(onAuthSuccess)

    var isLocalLoading by remember { mutableStateOf(false) }
    var isAutoChecking by remember { mutableStateOf(true) }
    var localErrorMessage by remember { mutableStateOf<String?>(null) }
    val bridgeState by AdminOAuthBridge.state.collectAsStateWithLifecycle()

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                AdminOAuthBridge.onHostResumed()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(bridgeState) {
        when (val st = bridgeState) {
            is OAuthBridgeState.WaitingBrowser,
            is OAuthBridgeState.Exchanging -> {
                isAutoChecking = false
                isLocalLoading = true
                localErrorMessage = null
            }
            is OAuthBridgeState.Succeeded -> {
                isAutoChecking = false
                isLocalLoading = false
                AdminOAuthBridge.resetToIdle()
                latestOnAuthSuccess()
            }
            is OAuthBridgeState.Error -> {
                isAutoChecking = false
                isLocalLoading = false
                localErrorMessage = st.message
                AdminOAuthBridge.resetToIdle()
            }
            is OAuthBridgeState.Idle -> {
                if (AdminOAuthBridge.state.value == OAuthBridgeState.Idle &&
                    Firebase.auth.currentUser == null
                ) {
                    isLocalLoading = false
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        attemptAdminAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isAutoChecking = false
                latestOnAuthSuccess()
            },
            onUnauthenticated = {
                isAutoChecking = false
            },
            scope = scope
        )
    }

    val isBusy = isLocalLoading || isAutoChecking ||
        bridgeState is OAuthBridgeState.WaitingBrowser ||
        bridgeState is OAuthBridgeState.Exchanging

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF070C18), Color(0xFF0F172A), Color(0xFF064E3B))
                )
            )
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp),
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.4f)),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF111827))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF10B981).copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.AdminPanelSettings,
                        contentDescription = "Admin Login",
                        tint = Color(0xFF10B981),
                        modifier = Modifier.size(34.dp)
                    )
                }

                Text(
                    text = "RC Admin Panel",
                    color = Color.White,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.ExtraBold
                )

                Text(
                    text = "মাল্টি-এজেন্ট APK তৈরি, পার্মানেন্ট API লক এবং লাইভ ব্লক/রিমুভ কন্ট্রোল করতে আপনার অ্যাডমিন Google অ্যাকাউন্ট দিয়ে সাইন ইন করুন।",
                    color = Color(0xFFCBD5E1),
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 19.sp
                )

                if (!localErrorMessage.isNullOrBlank()) {
                    Surface(
                        color = Color(0xFF7F1D1D).copy(alpha = 0.45f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = localErrorMessage!!,
                            color = Color(0xFFFCA5A5),
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = {
                        localErrorMessage = null
                        isLocalLoading = true
                        onAdminGoogleSignInClicked(
                            context = context,
                            credentialManager = credentialManager,
                            onAuthSuccess = {
                                isLocalLoading = false
                                latestOnAuthSuccess()
                            },
                            onAuthError = { msg ->
                                isLocalLoading = false
                                localErrorMessage = msg
                            },
                            scope = scope,
                            onAuthCancelled = { msg ->
                                isLocalLoading = false
                                localErrorMessage = msg
                            }
                        )
                    },
                    enabled = !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("admin_google_sign_in_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981))
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Person,
                            contentDescription = null,
                            tint = Color(0xFF042F2E),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Sign in as Admin",
                            color = Color(0xFF042F2E),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        localErrorMessage = null
                        isLocalLoading = true
                        startBrowserGoogleSignIn(
                            context = context,
                            onAuthError = { msg ->
                                isLocalLoading = false
                                localErrorMessage = msg
                            }
                        )
                    },
                    enabled = !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("admin_browser_google_sign_in_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Color(0xFF334155))
                ) {
                    Text(
                        text = "Browser Google Login (বিকল্প)",
                        color = Color(0xFFE2E8F0),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
