package com.rc.agent.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
data class AgentSession(
    val agentId: String = "",
    val agentName: String = "",
    val username: String = "",
    val adminUid: String = "",
    val status: String = "ACTIVE",
    val portalStatus: String = "ACTIVE",
    val withdrawEnabled: Boolean = true,
    val minWithdraw: Double = 50.0,
    val stexActive: Boolean = false,
    val mkActive: Boolean = false,
    val slActive: Boolean = false,
    val arzenActive: Boolean = false,
    val channelUrl: String = ""
) {
    val isActive: Boolean
        get() = status.equals("ACTIVE", ignoreCase = true)

    val isPortalActive: Boolean
        get() = portalStatus.equals("ACTIVE", ignoreCase = true)

    fun activePanelsList(): List<String> = buildList {
        if (stexActive) add("STEX")
        if (mkActive) add("MK Network")
        if (slActive) add("SL Virtual")
        if (arzenActive) add("ArzenSms")
    }
}

@Keep
@IgnoreExtraProperties
data class OtpRatesDoc(
    @DocumentId val id: String = "current",
    val globalRate: Double = 5.0,
    val rangeRates: Map<String, Double> = emptyMap(),
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WithdrawRequestDoc(
    @DocumentId val id: String = "",
    val agentId: String = "",
    val userUid: String = "",
    val userName: String = "",
    val paymentMethod: String = "Bkash",
    val accountNumber: String = "",
    val amount: Double = 0.0,
    val status: String = STATUS_PENDING,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val isPending: Boolean get() = status.equals(STATUS_PENDING, ignoreCase = true)
    val isApproved: Boolean get() = status.equals(STATUS_APPROVED, ignoreCase = true)
    val isRejected: Boolean get() = status.equals(STATUS_REJECTED, ignoreCase = true)

    companion object {
        const val STATUS_PENDING = "PENDING"
        const val STATUS_APPROVED = "APPROVED"
        const val STATUS_REJECTED = "REJECTED"
    }
}

@Keep
@IgnoreExtraProperties
data class UserBalanceDoc(
    @DocumentId val userUid: String = "",
    val userName: String = "",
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
data class DailyOtpStatsDoc(
    @DocumentId val dateKey: String = "",
    val stexCount: Long = 0L,
    val mkCount: Long = 0L,
    val slCount: Long = 0L,
    val arzenCount: Long = 0L,
    val totalCount: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AgentNoticeDoc(
    @DocumentId val id: String = "",
    val agentId: String = "",
    val noticeSeqId: Long = 0L,
    val title: String = "",
    val message: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
