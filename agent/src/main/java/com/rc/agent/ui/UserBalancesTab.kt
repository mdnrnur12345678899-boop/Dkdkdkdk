package com.rc.agent.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rc.agent.data.UserBalanceDoc
import com.rc.agent.ui.theme.AgentAmber
import com.rc.agent.ui.theme.AgentCyan
import com.rc.agent.ui.theme.AgentEmerald
import com.rc.agent.ui.theme.AgentRed
import com.rc.agent.ui.theme.AgentSurfaceDark
import com.rc.agent.ui.theme.AgentSurfaceElevated
import com.rc.agent.ui.theme.AgentTextMuted

@Composable
fun UserBalancesTab(
    users: List<UserBalanceDoc>,
    usersError: String?,
    onRefreshUsers: () -> Unit,
    onAdjustBalance: (userUid: String, delta: Double) -> Unit,
    onSetCustomRate: (userUid: String, rate: Double?) -> Unit,
    onToggleUserBlocked: (userUid: String, blocked: Boolean) -> Unit
) {
    var adjustTargetUser by remember { mutableStateOf<UserBalanceDoc?>(null) }
    var rateTargetUser by remember { mutableStateOf<UserBalanceDoc?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            color = AgentSurfaceDark,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, Color(0xFF1E293B))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Group,
                        contentDescription = null,
                        tint = AgentCyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "মোট ইউজার: ${users.size}",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val totalBal = users.sumOf { it.balance }
                    Text(
                        text = "৳ ${String.format(java.util.Locale.US, "%.2f", totalBal)}",
                        color = AgentAmber,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp
                    )
                    IconButton(
                        onClick = onRefreshUsers,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("refresh_users_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Refresh Users",
                            tint = AgentCyan
                        )
                    }
                }
            }
        }

        if (!usersError.isNullOrBlank()) {
            Surface(
                color = AgentRed.copy(alpha = 0.14f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, AgentRed.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = usersError,
                        color = Color(0xFFFCA5A5),
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onRefreshUsers) {
                        Text("আবার চেষ্টা", color = AgentAmber, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (users.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 48.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AccountBalanceWallet,
                        contentDescription = null,
                        tint = AgentTextMuted,
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = "এখনো কোনো ইউজার অ্যাকাউন্ট তৈরি হয়নি",
                        color = AgentTextMuted,
                        fontSize = 14.sp
                    )
                    Text(
                        text = "আপনার দেওয়া মূল অ্যাপের মেনু > Wallet & Withdraw থেকে ইউজার Sign Up করলে এখানে সাথে সাথে দেখা যাবে।",
                        color = AgentTextMuted,
                        fontSize = 12.sp
                    )
                    OutlinedButton(
                        onClick = onRefreshUsers,
                        border = BorderStroke(1.dp, AgentCyan.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            tint = AgentCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("রিফ্রেশ করুন", color = AgentCyan, fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(users, key = { it.userUid }) { user ->
                    UserCard(
                        user = user,
                        onAdjustClick = { adjustTargetUser = user },
                        onRateClick = { rateTargetUser = user },
                        onToggleBlock = { onToggleUserBlocked(user.userUid, !user.isBlocked) }
                    )
                }
            }
        }
    }

    adjustTargetUser?.let { target ->
        AdjustBalanceDialog(
            user = target,
            onDismiss = { adjustTargetUser = null },
            onConfirm = { delta ->
                onAdjustBalance(target.userUid, delta)
                adjustTargetUser = null
            }
        )
    }

    rateTargetUser?.let { target ->
        SetCustomRateDialog(
            user = target,
            onDismiss = { rateTargetUser = null },
            onConfirm = { rate ->
                onSetCustomRate(target.userUid, rate)
                rateTargetUser = null
            }
        )
    }
}

@Composable
private fun UserCard(
    user: UserBalanceDoc,
    onAdjustClick: () -> Unit,
    onRateClick: () -> Unit,
    onToggleBlock: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("user_card_${user.userUid}"),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            1.dp,
            if (user.isBlocked) AgentRed.copy(alpha = 0.55f) else Color(0xFF1E293B)
        ),
        colors = CardDefaults.cardColors(containerColor = AgentSurfaceDark)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = user.userName.ifBlank { "User ${user.userUid.take(6)}" },
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        if (user.isBlocked) {
                            Surface(
                                color = AgentRed.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, AgentRed.copy(alpha = 0.5f))
                            ) {
                                Text(
                                    text = "BLOCKED",
                                    color = AgentRed,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "UID: ${user.userUid}",
                        color = AgentTextMuted,
                        fontSize = 11.sp
                    )
                }

                Surface(
                    color = AgentAmber.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "ব্যালেন্স: ৳ ${String.format(java.util.Locale.US, "%.2f", user.balance)}",
                        color = AgentAmber,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "মোট আয়: ৳ ${String.format(java.util.Locale.US, "%.2f", user.totalEarned)}",
                    color = AgentTextMuted,
                    fontSize = 11.5.sp
                )
                Text(
                    text = "মোট OTP: ${user.totalOtps}",
                    color = AgentEmerald,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                user.customRate?.let { vipRate ->
                    Text(
                        text = "VIP রেট: ৳ $vipRate",
                        color = AgentCyan,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onAdjustClick,
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, AgentCyan.copy(alpha = 0.6f))
                ) {
                    Icon(
                        imageVector = Icons.Filled.AccountBalanceWallet,
                        contentDescription = null,
                        tint = AgentCyan,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("ব্যালেন্স", color = AgentCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = onRateClick,
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, AgentAmber.copy(alpha = 0.6f))
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = null,
                        tint = AgentAmber,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("রেট", color = AgentAmber, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = onToggleBlock,
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .testTag("toggle_user_block_${user.userUid}"),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(
                        1.dp,
                        if (user.isBlocked) AgentEmerald.copy(alpha = 0.65f) else AgentRed.copy(alpha = 0.65f)
                    )
                ) {
                    Icon(
                        imageVector = if (user.isBlocked) Icons.Filled.LockOpen else Icons.Filled.Block,
                        contentDescription = if (user.isBlocked) "Unblock User" else "Block User",
                        tint = if (user.isBlocked) AgentEmerald else AgentRed,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (user.isBlocked) "আনব্লক" else "ব্লক",
                        color = if (user.isBlocked) AgentEmerald else AgentRed,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun AdjustBalanceDialog(
    user: UserBalanceDoc,
    onDismiss: () -> Unit,
    onConfirm: (delta: Double) -> Unit
) {
    var amountText by remember { mutableStateOf("") }
    var isAdding by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AgentSurfaceDark,
        title = {
            Text("ব্যালেন্স সমন্বয় করুন", color = Color.White, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "ইউজার: ${user.userName.ifBlank { user.userUid.take(6) }} (বর্তমান: ৳ ${user.balance})",
                    color = AgentTextMuted,
                    fontSize = 12.sp
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { isAdding = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isAdding) AgentEmerald else AgentSurfaceElevated
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, tint = if (isAdding) Color(0xFF042F2E) else Color.White)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("যোগ (Add)", color = if (isAdding) Color(0xFF042F2E) else Color.White)
                    }

                    Button(
                        onClick = { isAdding = false },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (!isAdding) AgentRed else AgentSurfaceElevated
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Remove, contentDescription = null, tint = Color.White)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("বিয়োগ (Deduct)", color = Color.White)
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("টাকার পরিমাণ (৳)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = amountText.toDoubleOrNull()
                    if (amount != null && amount > 0) {
                        val delta = if (isAdding) amount else -amount
                        onConfirm(delta)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = AgentEmerald)
            ) {
                Text("নিশ্চিত করুন", color = Color(0xFF042F2E), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("বাতিল", color = AgentTextMuted)
            }
        }
    )
}

@Composable
private fun SetCustomRateDialog(
    user: UserBalanceDoc,
    onDismiss: () -> Unit,
    onConfirm: (rate: Double?) -> Unit
) {
    var rateText by remember { mutableStateOf(user.customRate?.toString() ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AgentSurfaceDark,
        title = {
            Text("VIP কাস্টম রেট সেট", color = Color.White, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "এই ইউজারের জন্য বিশেষ OTP রেট নির্ধারণ করুন। ফাঁকা রাখলে সাধারণ গ্লোবাল রেট প্রযোজ্য হবে।",
                    color = AgentTextMuted,
                    fontSize = 12.sp
                )
                OutlinedTextField(
                    value = rateText,
                    onValueChange = { rateText = it },
                    label = { Text("কাস্টম রেট (৳ / OTP)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val r = rateText.toDoubleOrNull()
                    onConfirm(r)
                },
                colors = ButtonDefaults.buttonColors(containerColor = AgentAmber)
            ) {
                Text("সেভ করুন", color = Color(0xFF451A03), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("বাতিল", color = AgentTextMuted)
            }
        }
    )
}
