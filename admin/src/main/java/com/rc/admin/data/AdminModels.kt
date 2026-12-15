package com.rc.admin.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class AdminAgentDoc(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val agentName: String = "",
    val stexApiKey: String = "",
    val mkApiKey: String = "",
    val slApiKey: String = "",
    val arzenApiKey: String = "",
    val status: String = STATUS_ACTIVE,
    val portalStatus: String = STATUS_ACTIVE,
    val channelMode: String = CHANNEL_MODE_GLOBAL,
    val channelUrl: String = "",
    val username: String = "",
    val passwordSalt: String = "",
    val passwordHash: String = "",
    val withdrawEnabled: Boolean = true,
    val stexActive: Boolean = true,
    val mkActive: Boolean = true,
    val slActive: Boolean = true,
    val arzenActive: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val isActive: Boolean
        get() = status.equals(STATUS_ACTIVE, ignoreCase = true)

    val isPortalActive: Boolean
        get() = portalStatus.equals(STATUS_ACTIVE, ignoreCase = true)

    fun activePanels(): List<String> = buildList {
        if (stexApiKey.isNotBlank() && stexActive) add("STEX")
        if (mkApiKey.isNotBlank() && mkActive) add("MK Network")
        if (slApiKey.isNotBlank() && slActive) add("SL Virtual")
        if (arzenApiKey.isNotBlank() && arzenActive) add("ArzenSms")
    }

    fun channelSummaryLabel(): String = when (channelMode.trim().uppercase()) {
        CHANNEL_MODE_NONE -> "🚫 Link Hidden"
        CHANNEL_MODE_CUSTOM -> if (channelUrl.isNotBlank()) "🔗 Custom Link" else "🔗 Custom"
        else -> "🌐 Global Link"
    }

    companion object {
        const val STATUS_ACTIVE = "ACTIVE"
        const val STATUS_BLOCKED = "BLOCKED"
        const val CHANNEL_MODE_GLOBAL = "GLOBAL"
        const val CHANNEL_MODE_CUSTOM = "CUSTOM"
        const val CHANNEL_MODE_NONE = "NONE"
    }
}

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
)

@Keep
@IgnoreExtraProperties
data class AppSettingsDoc(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val channelEnabled: Boolean = true,
    val channelUrl: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppUpdateDoc(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val versionCode: Int = 2,
    val versionName: String = "2.0",
    val apkUrl: String = "",
    val notes: String = "",
    val mandatory: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminCredentialsDoc(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val username: String = "",
    val passwordSalt: String = "",
    val passwordHash: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminAgentUserDoc(
    val userUid: String = "",
    val userName: String = "",
    val agentId: String = "",
    val agentName: String = "",
    val balance: Double = 0.0,
    val totalEarned: Double = 0.0,
    val totalWithdrawn: Double = 0.0,
    val totalOtps: Long = 0L,
    val customRate: Double? = null,
    val isBlocked: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

fun filterAndSortAdminUsers(
    users: List<AdminAgentUserDoc>,
    query: String,
    selectedAgentId: String?
): List<AdminAgentUserDoc> {
    val cleanQuery = query.trim().lowercase()
    val cleanAgentFilter = selectedAgentId?.trim()?.takeIf { it.isNotEmpty() }
    return users.filter { user ->
        val matchesAgent = cleanAgentFilter == null || user.agentId == cleanAgentFilter
        val matchesQuery = cleanQuery.isEmpty() ||
            user.userName.lowercase().contains(cleanQuery) ||
            user.userUid.lowercase().contains(cleanQuery) ||
            user.agentName.lowercase().contains(cleanQuery) ||
            user.agentId.lowercase().contains(cleanQuery)
        matchesAgent && matchesQuery
    }.sortedWith(
        compareByDescending<AdminAgentUserDoc> { it.totalOtps }
            .thenByDescending { it.updatedAt?.seconds ?: 0L }
            .thenBy { it.userName.lowercase() }
    )
}

