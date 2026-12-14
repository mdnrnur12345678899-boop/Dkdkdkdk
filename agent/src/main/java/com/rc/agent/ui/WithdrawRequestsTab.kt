package com.rc.agent.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rc.agent.data.WithdrawRequestDoc
import com.rc.agent.ui.theme.AgentAmber
import com.rc.agent.ui.theme.AgentCyan
import com.rc.agent.ui.theme.AgentEmerald
import com.rc.agent.ui.theme.AgentRed
import com.rc.agent.ui.theme.AgentSurfaceDark
import com.rc.agent.ui.theme.AgentSurfaceElevated
import com.rc.agent.ui.theme.AgentTextMuted
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WithdrawRequestsTab(
    requests: List<WithdrawRequestDoc>,
    paymentMethods: List<String>,
    minWithdraw: Double,
    onSaveMinWithdraw: (Double) -> Unit,
    onAddPaymentMethod: (String) -> Unit,
    onRemovePaymentMethod: (String) -> Unit,
    onUpdateStatus: (reqId: String, status: String) -> Unit
) {
    val context = LocalContext.current
    var selectedFilter by remember { mutableStateOf("PENDING") }
    var newMethodInput by remember { mutableStateOf("") }
    var minWithdrawInput by remember {
        mutableStateOf(
            if (minWithdraw % 1.0 == 0.0) minWithdraw.toInt().toString()
            else String.format(Locale.US, "%.2f", minWithdraw)
        )
    }
    LaunchedEffect(minWithdraw) {
        minWithdrawInput = if (minWithdraw % 1.0 == 0.0) minWithdraw.toInt().toString()
        else String.format(Locale.US, "%.2f", minWithdraw)
    }

    val filteredList = remember(requests, selectedFilter) {
        when (selectedFilter) {
            "PENDING" -> requests.filter { it.isPending }
            "APPROVED" -> requests.filter { it.isApproved }
            "REJECTED" -> requests.filter { it.isRejected }
            else -> requests
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Minimum Withdraw Limit Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, AgentAmber.copy(alpha = 0.4f)),
            colors = CardDefaults.cardColors(containerColor = AgentSurfaceDark)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "সর্বনিম্ন উইথড্র (Minimum Withdraw)",
                        color = Color.White,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "বর্তমান: ৳ ${String.format(Locale.US, "%.0f", minWithdraw)}",
                        color = AgentAmber,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = minWithdrawInput,
                        onValueChange = { minWithdrawInput = it },
                        placeholder = { Text("যেমন: 50", fontSize = 12.sp) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AgentAmber,
                            unfocusedBorderColor = Color(0xFF334155),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            cursorColor = AgentAmber
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("min_withdraw_input")
                    )
                    Button(
                        onClick = {
                            val parsed = minWithdrawInput.trim().toDoubleOrNull()
                            if (parsed == null || parsed < 1.0) {
                                Toast.makeText(context, "কমপক্ষে ৳ 1 বা সঠিক পরিমাণ লিখুন", Toast.LENGTH_SHORT).show()
                            } else {
                                onSaveMinWithdraw(parsed)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AgentAmber),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("save_min_withdraw_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = "Save Minimum Withdraw",
                            tint = Color(0xFF451A03),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("সেভ", color = Color(0xFF451A03), fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }

        // Payment Methods Manager Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, AgentCyan.copy(alpha = 0.35f)),
            colors = CardDefaults.cardColors(containerColor = AgentSurfaceDark)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "পেমেন্ট মেথড ম্যানেজ (Add / Remove)",
                    color = Color.White,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold
                )
                if (paymentMethods.isEmpty()) {
                    Text(
                        text = "কোনো পেমেন্ট মেথড নেই — নিচে থেকে নতুন মেথড যোগ করুন।",
                        color = AgentTextMuted,
                        fontSize = 11.5.sp
                    )
                } else {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        paymentMethods.forEach { method ->
                            Surface(
                                color = AgentSurfaceElevated,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, AgentCyan.copy(alpha = 0.45f))
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp)
                                ) {
                                    Text(
                                        text = method,
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    IconButton(
                                        onClick = {
                                            onRemovePaymentMethod(method)
                                            Toast.makeText(context, "$method রিমুভ হয়েছে", Toast.LENGTH_SHORT).show()
                                        },
                                        modifier = Modifier
                                            .size(32.dp)
                                            .testTag("remove_payment_method_$method")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "Remove $method",
                                            tint = AgentRed,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newMethodInput,
                        onValueChange = { newMethodInput = it },
                        placeholder = { Text("নতুন মেথড (যেমন: Upay / Binance)", fontSize = 12.sp) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AgentEmerald,
                            unfocusedBorderColor = Color(0xFF334155),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            cursorColor = AgentEmerald
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("new_payment_method_input")
                    )
                    Button(
                        onClick = {
                            val clean = newMethodInput.trim()
                            if (clean.isNotEmpty()) {
                                onAddPaymentMethod(clean)
                                newMethodInput = ""
                                Toast.makeText(context, "$clean যোগ করা হয়েছে", Toast.LENGTH_SHORT).show()
                            }
                        },
                        enabled = newMethodInput.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = AgentEmerald),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("add_payment_method_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = "Add Method",
                            tint = Color(0xFF042F2E),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add", color = Color(0xFF042F2E), fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterTabChip(
                label = "পেন্ডিং (${requests.count { it.isPending }})",
                selected = selectedFilter == "PENDING",
                accent = AgentAmber,
                modifier = Modifier.weight(1f),
                onClick = { selectedFilter = "PENDING" }
            )
            FilterTabChip(
                label = "অনুমোদিত",
                selected = selectedFilter == "APPROVED",
                accent = AgentEmerald,
                modifier = Modifier.weight(1f),
                onClick = { selectedFilter = "APPROVED" }
            )
            FilterTabChip(
                label = "সবগুলো",
                selected = selectedFilter == "ALL",
                accent = AgentCyan,
                modifier = Modifier.weight(1f),
                onClick = { selectedFilter = "ALL" }
            )
        }

        if (filteredList.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 48.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Payments,
                        contentDescription = null,
                        tint = AgentTextMuted,
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = "কোনো উইথড্র রিকোয়েস্ট নেই",
                        color = AgentTextMuted,
                        fontSize = 14.sp
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredList, key = { it.id }) { req ->
                    WithdrawItemCard(
                        request = req,
                        onCopyNumber = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Account Number", req.accountNumber))
                            Toast.makeText(context, "নম্বর কপি হয়েছে: ${req.accountNumber}", Toast.LENGTH_SHORT).show()
                        },
                        onApprove = { onUpdateStatus(req.id, WithdrawRequestDoc.STATUS_APPROVED) },
                        onReject = { onUpdateStatus(req.id, WithdrawRequestDoc.STATUS_REJECTED) }
                    )
                }
            }
        }
    }
}

@Composable
private fun WithdrawItemCard(
    request: WithdrawRequestDoc,
    onCopyNumber: () -> Unit,
    onApprove: () -> Unit,
    onReject: () -> Unit
) {
    val statusColor = when {
        request.isApproved -> AgentEmerald
        request.isRejected -> AgentRed
        else -> AgentAmber
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("withdraw_card_${request.id}"),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f)),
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
                Column {
                    Text(
                        text = "ইউজার: ${request.userName.ifBlank { request.userUid.take(8) }}",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Text(
                        text = "মেথড: ${request.paymentMethod}",
                        color = AgentCyan,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Surface(
                    color = statusColor.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = request.status,
                        color = statusColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "নম্বর: ${request.accountNumber}",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    IconButton(
                        onClick = onCopyNumber,
                        modifier = Modifier.size(26.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = "Copy number",
                            tint = AgentCyan,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Text(
                    text = "৳ ${String.format(java.util.Locale.US, "%.2f", request.amount)}",
                    color = AgentAmber,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            if (request.isPending) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onApprove,
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .testTag("approve_btn_${request.id}"),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AgentEmerald)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = Color(0xFF042F2E),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "একসেপ্ট (Accept)",
                            color = Color(0xFF042F2E),
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }

                    OutlinedButton(
                        onClick = onReject,
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .testTag("reject_btn_${request.id}"),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, AgentRed.copy(alpha = 0.6f))
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = null,
                            tint = AgentRed,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "রিজেক্ট (Reject)",
                            color = AgentRed,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterTabChip(
    label: String,
    selected: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) accent.copy(alpha = 0.2f) else AgentSurfaceElevated.copy(alpha = 0.4f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) accent else Color(0xFF334155)
        ),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier.padding(vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = if (selected) accent else AgentTextMuted,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
            )
        }
    }
}
