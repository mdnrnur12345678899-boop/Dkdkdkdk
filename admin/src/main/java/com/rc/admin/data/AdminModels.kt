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
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val isActive: Boolean
        get() = status.equals(STATUS_ACTIVE, ignoreCase = true)

    val isPortalActive: Boolean
        get() = portalStatus.equals(STATUS_ACTIVE, ignoreCase = true)

    fun activePanels(): List<String> = buildList {
        if (stexApiKey.isNotBlank()) add("STEX")
        if (mkApiKey.isNotBlank()) add("MK Network")
        if (slApiKey.isNotBlank()) add("SL Virtual")
        if (arzenApiKey.isNotBlank()) add("ArzenSms")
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
data class AdminCredentialsDoc(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val username: String = "",
    val passwordSalt: String = "",
    val passwordHash: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
