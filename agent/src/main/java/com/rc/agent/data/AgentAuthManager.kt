package com.rc.agent.data

import android.content.Context
import android.content.SharedPreferences

class AgentAuthManager(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(V.prefAuth, Context.MODE_PRIVATE)

    fun getStoredSession(): AgentSession? {
        val agentId = prefs.getString(V.keyAgentId, null) ?: return null
        return AgentSession(
            agentId = agentId,
            agentName = prefs.getString(V.keyAgentName, "") ?: "",
            username = prefs.getString(V.keyUsername, "") ?: "",
            adminUid = prefs.getString(V.keyAdminUid, "") ?: "",
            status = prefs.getString(V.keyStatus, V.statusActive) ?: V.statusActive,
            portalStatus = prefs.getString(V.keyPortalStatus, V.statusActive) ?: V.statusActive,
            withdrawEnabled = prefs.getBoolean(V.keyWithdrawEnabled, true),
            minWithdraw = prefs.getFloat(V.keyMinWithdraw, 50.0f).toDouble(),
            stexActive = prefs.getBoolean(V.keyStexActive, false),
            mkActive = prefs.getBoolean(V.keyMkActive, false),
            slActive = prefs.getBoolean(V.keySlActive, false),
            arzenActive = prefs.getBoolean(V.keyArzenActive, false),
            channelUrl = prefs.getString(V.keyChannelUrl, "") ?: ""
        )
    }

    fun saveSession(session: AgentSession) {
        prefs.edit()
            .putString(V.keyAgentId, session.agentId)
            .putString(V.keyAgentName, session.agentName)
            .putString(V.keyUsername, session.username)
            .putString(V.keyAdminUid, session.adminUid)
            .putString(V.keyStatus, session.status)
            .putString(V.keyPortalStatus, session.portalStatus)
            .putBoolean(V.keyWithdrawEnabled, session.withdrawEnabled)
            .putFloat(V.keyMinWithdraw, session.minWithdraw.toFloat())
            .putBoolean(V.keyStexActive, session.stexActive)
            .putBoolean(V.keyMkActive, session.mkActive)
            .putBoolean(V.keySlActive, session.slActive)
            .putBoolean(V.keyArzenActive, session.arzenActive)
            .putString(V.keyChannelUrl, session.channelUrl)
            .apply()
    }

    fun clearSession() {
        prefs.edit().clear().apply()
    }
}
