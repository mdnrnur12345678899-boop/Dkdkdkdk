package com.rc.admin.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rc.admin.data.AdminAgentDoc
import com.rc.admin.ui.theme.AdminAmber
import com.rc.admin.ui.theme.AdminCyan
import com.rc.admin.ui.theme.AdminEmerald
import com.rc.admin.ui.theme.AdminRed
import com.rc.admin.ui.theme.AdminSurfaceDark
import com.rc.admin.ui.theme.AdminSurfaceElevated
import com.rc.admin.ui.theme.AdminTextMuted

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddOrEditAgentSheet(
    editingAgent: AdminAgentDoc?,
    isWorking: Boolean,
    onDismiss: () -> Unit,
    onSubmitAndDownload: (
        agentName: String,
        stexKey: String,
        mkKey: String,
        slKey: String,
        arzenKey: String,
        channelMode: String,
        channelUrl: String,
        username: String,
        password: String,
        withdrawEnabled: Boolean,
        stexActive: Boolean,
        mkActive: Boolean,
        slActive: Boolean,
        arzenActive: Boolean
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var agentName by remember(editingAgent) { mutableStateOf(editingAgent?.agentName ?: "") }
    var agentUsername by remember(editingAgent) { mutableStateOf(editingAgent?.username ?: "") }
    var agentPassword by remember { mutableStateOf("") }
    var withdrawEnabled by remember(editingAgent) { mutableStateOf(editingAgent?.withdrawEnabled ?: true) }
    var stexKey by remember(editingAgent) { mutableStateOf(editingAgent?.stexApiKey ?: "") }
    var mkKey by remember(editingAgent) { mutableStateOf(editingAgent?.mkApiKey ?: "") }
    var slKey by remember(editingAgent) { mutableStateOf(editingAgent?.slApiKey ?: "") }
    var arzenKey by remember(editingAgent) { mutableStateOf(editingAgent?.arzenApiKey ?: "") }
    var stexActive by remember(editingAgent) { mutableStateOf(editingAgent?.stexActive ?: true) }
    var mkActive by remember(editingAgent) { mutableStateOf(editingAgent?.mkActive ?: true) }
    var slActive by remember(editingAgent) { mutableStateOf(editingAgent?.slActive ?: true) }
    var arzenActive by remember(editingAgent) { mutableStateOf(editingAgent?.arzenActive ?: true) }
    var channelMode by remember(editingAgent) {
        mutableStateOf(
            when (editingAgent?.channelMode?.trim()?.uppercase()) {
                AdminAgentDoc.CHANNEL_MODE_CUSTOM -> AdminAgentDoc.CHANNEL_MODE_CUSTOM
                AdminAgentDoc.CHANNEL_MODE_NONE -> AdminAgentDoc.CHANNEL_MODE_NONE
                else -> AdminAgentDoc.CHANNEL_MODE_GLOBAL
            }
        )
    }
    var customChannelUrl by remember(editingAgent) { mutableStateOf(editingAgent?.channelUrl ?: "") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = AdminEmerald,
        unfocusedBorderColor = Color(0xFF334155),
        focusedLabelColor = AdminEmerald,
        unfocusedLabelColor = AdminTextMuted,
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        cursorColor = AdminEmerald,
        focusedContainerColor = AdminSurfaceElevated.copy(alpha = 0.6f),
        unfocusedContainerColor = AdminSurfaceElevated.copy(alpha = 0.35f)
    )

    ModalBottomSheet(
        onDismissRequest = { if (!isWorking) onDismiss() },
        sheetState = sheetState,
        containerColor = AdminSurfaceDark,
        contentColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = AdminEmerald.copy(alpha = 0.16f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.PersonAdd,
                        contentDescription = null,
                        tint = AdminEmerald,
                        modifier = Modifier
                            .padding(8.dp)
                            .size(22.dp)
                    )
                }
                Column {
                    Text(
                        text = if (editingAgent == null) "Add Ajent" else "Edit Ajent & Rebuild APK",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "নাম, API কী ও চ্যানেল সেটিংস পার্মানেন্ট সিল হয়ে APK তৈরি হবে",
                        color = AdminTextMuted,
                        fontSize = 12.sp
                    )
                }
            }

            Surface(
                color = AdminAmber.copy(alpha = 0.1f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, AdminAmber.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = AdminAmber,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "এজেন্ট অ্যাপের মেনু হেডারে \"Ajent: নাম\" থাকবে এবং ইউজার কোনো API বা APK ফাইল এডিট করতে পারবে না।",
                        color = AdminAmber,
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    )
                }
            }

            OutlinedTextField(
                value = agentName,
                onValueChange = {
                    agentName = it
                    validationError = null
                },
                label = { Text("Ajent Name * (2-40 chars)") },
                placeholder = { Text("e.g. Rahim Vai") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("agent_name_input"),
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors
            )

            Text(
                text = "RC AJENT Login Credentials (এজেন্ট অ্যাপের লগইন তথ্য)",
                color = AdminCyan,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )

            OutlinedTextField(
                value = agentUsername,
                onValueChange = {
                    agentUsername = it
                    validationError = null
                },
                label = { Text("Agent Username (e.g. agent01)") },
                leadingIcon = { Icon(Icons.Filled.AccountCircle, contentDescription = null, tint = AdminCyan) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("agent_username_input"),
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors
            )

            OutlinedTextField(
                value = agentPassword,
                onValueChange = {
                    agentPassword = it
                    validationError = null
                },
                label = {
                    Text(if (editingAgent == null) "Agent Password * (min 6 chars)" else "New Password (পরিবর্তন না করলে ফাঁকা রাখুন)")
                },
                leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null, tint = AdminCyan) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("agent_password_input"),
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors
            )

            Surface(
                color = AdminSurfaceElevated.copy(alpha = 0.5f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, Color(0xFF334155))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "User Withdraw Feature",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        Text(
                            text = if (withdrawEnabled) "সক্রিয়: ইউজার ব্যালেন্স দেখবে ও উইথড্র চাইতে পারবে" else "নিষ্ক্রিয়: উইথড্র বাটন ও মেনু বন্ধ থাকবে",
                            color = AdminTextMuted,
                            fontSize = 11.sp
                        )
                    }
                    Switch(
                        checked = withdrawEnabled,
                        onCheckedChange = { withdrawEnabled = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = AdminEmerald,
                            checkedTrackColor = AdminEmerald.copy(alpha = 0.35f),
                            uncheckedThumbColor = AdminTextMuted,
                            uncheckedTrackColor = Color(0xFF1E293B)
                        ),
                        modifier = Modifier.testTag("agent_withdraw_toggle")
                    )
                }
            }

            Text(
                text = "Panel API Keys & Panel ON/OFF (প্যানেল অনুযায়ী কী ও চালু/বন্ধ)",
                color = AdminTextMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )

            OutlinedTextField(
                value = stexKey,
                onValueChange = {
                    stexKey = it
                    validationError = null
                },
                label = { Text("STEX API Key") },
                leadingIcon = { Icon(Icons.Filled.Key, contentDescription = null, tint = AdminTextMuted) },
                trailingIcon = {
                    Switch(
                        checked = stexActive && stexKey.isNotBlank(),
                        onCheckedChange = { stexActive = it },
                        enabled = stexKey.isNotBlank(),
                        modifier = Modifier.testTag("sheet_stex_active_switch")
                    )
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("stex_api_input"),
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors
            )

            OutlinedTextField(
                value = mkKey,
                onValueChange = {
                    mkKey = it
                    validationError = null
                },
                label = { Text("MK Network API Key") },
                leadingIcon = { Icon(Icons.Filled.Key, contentDescription = null, tint = AdminTextMuted) },
                trailingIcon = {
                    Switch(
                        checked = mkActive && mkKey.isNotBlank(),
                        onCheckedChange = { mkActive = it },
                        enabled = mkKey.isNotBlank(),
                        modifier = Modifier.testTag("sheet_mk_active_switch")
                    )
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("mk_api_input"),
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors
            )

            OutlinedTextField(
                value = slKey,
                onValueChange = {
                    slKey = it
                    validationError = null
                },
                label = { Text("SL Virtual API Key") },
                leadingIcon = { Icon(Icons.Filled.Key, contentDescription = null, tint = AdminTextMuted) },
                trailingIcon = {
                    Switch(
                        checked = slActive && slKey.isNotBlank(),
                        onCheckedChange = { slActive = it },
                        enabled = slKey.isNotBlank(),
                        modifier = Modifier.testTag("sheet_sl_active_switch")
                    )
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sl_api_input"),
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors
            )

            OutlinedTextField(
                value = arzenKey,
                onValueChange = {
                    arzenKey = it
                    validationError = null
                },
                label = { Text("ArzenSms API Key") },
                leadingIcon = { Icon(Icons.Filled.Key, contentDescription = null, tint = AdminTextMuted) },
                trailingIcon = {
                    Switch(
                        checked = arzenActive && arzenKey.isNotBlank(),
                        onCheckedChange = { arzenActive = it },
                        enabled = arzenKey.isNotBlank(),
                        modifier = Modifier.testTag("sheet_arzen_active_switch")
                    )
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("arzen_api_input"),
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors
            )

            Text(
                text = "Channel / Telegram Link (এই এজেন্টের জন্য)",
                color = AdminTextMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ChannelModeChip(
                    label = "Global",
                    selected = channelMode == AdminAgentDoc.CHANNEL_MODE_GLOBAL,
                    accent = AdminCyan,
                    testTag = "agent_channel_mode_global",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        channelMode = AdminAgentDoc.CHANNEL_MODE_GLOBAL
                        validationError = null
                    }
                )
                ChannelModeChip(
                    label = "Custom",
                    selected = channelMode == AdminAgentDoc.CHANNEL_MODE_CUSTOM,
                    accent = AdminEmerald,
                    testTag = "agent_channel_mode_custom",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        channelMode = AdminAgentDoc.CHANNEL_MODE_CUSTOM
                        validationError = null
                    }
                )
                ChannelModeChip(
                    label = "Remove",
                    selected = channelMode == AdminAgentDoc.CHANNEL_MODE_NONE,
                    accent = AdminRed,
                    testTag = "agent_channel_mode_none",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        channelMode = AdminAgentDoc.CHANNEL_MODE_NONE
                        validationError = null
                    }
                )
            }

            if (channelMode == AdminAgentDoc.CHANNEL_MODE_CUSTOM) {
                OutlinedTextField(
                    value = customChannelUrl,
                    onValueChange = {
                        customChannelUrl = it
                        validationError = null
                    },
                    label = { Text("Custom Channel URL *") },
                    placeholder = { Text("https://t.me/your_channel") },
                    leadingIcon = { Icon(Icons.Filled.Link, contentDescription = null, tint = AdminEmerald) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("agent_channel_url_input"),
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors
                )
            }

            if (!validationError.isNullOrBlank()) {
                Text(
                    text = validationError!!,
                    color = Color(0xFFFCA5A5),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    enabled = !isWorking,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("cancel_agent_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("বাতিল", color = AdminTextMuted)
                }

                Button(
                    onClick = {
                        val trimmedName = agentName.trim()
                        if (trimmedName.length !in 2..40) {
                            validationError = "এজেন্টের নাম কমপক্ষে ২ অক্ষর এবং সর্বোচ্চ ৪০ অক্ষরের হতে হবে।"
                            return@Button
                        }
                        if (stexKey.isBlank() && mkKey.isBlank() && slKey.isBlank() && arzenKey.isBlank()) {
                            validationError = "কমপক্ষে যেকোনো একটি প্যানেলের API Key প্রদান করুন।"
                            return@Button
                        }
                        val trimmedUrl = customChannelUrl.trim()
                        if (channelMode == AdminAgentDoc.CHANNEL_MODE_CUSTOM &&
                            !trimmedUrl.startsWith("https://", ignoreCase = true) &&
                            !trimmedUrl.startsWith("http://", ignoreCase = true)
                        ) {
                            validationError = "কাস্টম চ্যানেল লিংক অবশ্যই https:// বা http:// দিয়ে শুরু হতে হবে।"
                            return@Button
                        }
                        val cleanUser = agentUsername.trim()
                        if (cleanUser.isNotEmpty() && cleanUser.length !in 2..40) {
                            validationError = "এজেন্ট ইউজারনেম ২ থেকে ৪০ অক্ষরের হতে হবে।"
                            return@Button
                        }
                        if (editingAgent == null && cleanUser.isNotEmpty() && agentPassword.length < 6) {
                            validationError = "এজেন্ট পাসওয়ার্ড কমপক্ষে ৬ অক্ষরের হতে হবে।"
                            return@Button
                        }
                        onSubmitAndDownload(
                            trimmedName,
                            stexKey.trim(),
                            mkKey.trim(),
                            slKey.trim(),
                            arzenKey.trim(),
                            channelMode,
                            if (channelMode == AdminAgentDoc.CHANNEL_MODE_CUSTOM) trimmedUrl else "",
                            cleanUser,
                            agentPassword,
                            withdrawEnabled,
                            stexActive && stexKey.isNotBlank(),
                            mkActive && mkKey.isNotBlank(),
                            slActive && slKey.isNotBlank(),
                            arzenActive && arzenKey.isNotBlank()
                        )
                    },
                    enabled = !isWorking,
                    modifier = Modifier
                        .weight(1.6f)
                        .height(48.dp)
                        .testTag("download_agent_apk_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AdminEmerald)
                ) {
                    if (isWorking) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Color(0xFF042F2E),
                            strokeWidth = 2.5.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = "Download Locked APK",
                            tint = Color(0xFF042F2E),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Download APK",
                            color = Color(0xFF042F2E),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChannelModeChip(
    label: String,
    selected: Boolean,
    accent: Color,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) accent.copy(alpha = 0.22f) else AdminSurfaceElevated.copy(alpha = 0.4f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            width = if (selected) 1.4.dp else 1.dp,
            color = if (selected) accent else Color(0xFF334155)
        ),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = label,
                color = if (selected) accent else AdminTextMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
