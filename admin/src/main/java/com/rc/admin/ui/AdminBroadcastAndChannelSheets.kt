package com.rc.admin.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Link
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rc.admin.data.AppSettingsDoc
import com.rc.admin.data.BroadcastNoticeDoc
import com.rc.admin.ui.theme.AdminAmber
import com.rc.admin.ui.theme.AdminCyan
import com.rc.admin.ui.theme.AdminEmerald
import com.rc.admin.ui.theme.AdminRed
import com.rc.admin.ui.theme.AdminSurfaceDark
import com.rc.admin.ui.theme.AdminSurfaceElevated
import com.rc.admin.ui.theme.AdminTextMuted
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BroadcastNoticesSheet(
    notices: List<BroadcastNoticeDoc>,
    isWorking: Boolean,
    onDismiss: () -> Unit,
    onSendNotice: (title: String, message: String, onDone: (Boolean, String?) -> Unit) -> Unit,
    onDeleteNotice: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = AdminAmber,
        unfocusedBorderColor = Color(0xFF334155),
        focusedLabelColor = AdminAmber,
        unfocusedLabelColor = AdminTextMuted,
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        cursorColor = AdminAmber,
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
                    color = AdminAmber.copy(alpha = 0.16f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Campaign,
                        contentDescription = null,
                        tint = AdminAmber,
                        modifier = Modifier
                            .padding(8.dp)
                            .size(22.dp)
                    )
                }
                Column {
                    Text(
                        text = "Live Notice Broadcast",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "এখান থেকে সব ইউজার ফোনে সাথে সাথে নোটিফিকেশন ও পপআপ নোটিশ যাবে",
                        color = AdminTextMuted,
                        fontSize = 12.sp
                    )
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    errorText = null
                },
                label = { Text("Notice Title (Optional)") },
                placeholder = { Text("e.g. Server Update / Important") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("broadcast_notice_title_input"),
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors
            )

            OutlinedTextField(
                value = message,
                onValueChange = {
                    message = it
                    errorText = null
                },
                label = { Text("Notice Message *") },
                placeholder = { Text("আপনার বার্তা লিখুন...") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("broadcast_notice_message_input"),
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors
            )

            if (!errorText.isNullOrBlank()) {
                Text(
                    text = errorText!!,
                    color = Color(0xFFFCA5A5),
                    fontSize = 12.sp
                )
            }

            Button(
                onClick = {
                    val cleanMsg = message.trim()
                    if (cleanMsg.isEmpty()) {
                        errorText = "অনুগ্রহ করে নোটিশ বার্তা লিখুন।"
                        return@Button
                    }
                    onSendNotice(title.trim(), cleanMsg) { ok, err ->
                        if (ok) {
                            title = ""
                            message = ""
                        } else {
                            errorText = err ?: "নোটিশ পাঠানো যায়নি।"
                        }
                    }
                },
                enabled = !isWorking,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("send_broadcast_notice_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AdminAmber)
            ) {
                if (isWorking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = Color(0xFF451A03),
                        strokeWidth = 2.5.dp
                    )
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send Notice",
                        tint = Color(0xFF451A03),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Send Live Notice",
                        color = Color(0xFF451A03),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "পাঠানো নোটিশ সমূহ (${notices.size})",
                color = AdminTextMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )

            if (notices.isEmpty()) {
                Surface(
                    color = AdminSurfaceElevated.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Color(0xFF1E293B))
                ) {
                    Text(
                        text = "এখনো কোনো নোটিশ পাঠানো হয়নি।",
                        color = AdminTextMuted,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    notices.forEach { item ->
                        Surface(
                            color = AdminSurfaceElevated.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color(0xFF334155))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (item.title.isNotBlank()) {
                                        Text(
                                            text = item.title,
                                            color = AdminAmber,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        text = item.message,
                                        color = Color(0xFFE2E8F0),
                                        fontSize = 12.5.sp,
                                        lineHeight = 18.sp
                                    )
                                    val tsMs = (item.createdAt?.seconds?.times(1000L))
                                        ?: item.noticeSeqId
                                    if (tsMs > 0L) {
                                        val timeStr = remember(tsMs) {
                                            SimpleDateFormat("hh:mm a, dd MMM", Locale.getDefault()).format(Date(tsMs))
                                        }
                                        Text(
                                            text = timeStr,
                                            color = AdminTextMuted,
                                            fontSize = 10.sp
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onDeleteNotice(item.id) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("delete_notice_${item.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteOutline,
                                        contentDescription = "Delete Notice",
                                        tint = AdminRed
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GlobalChannelSettingsDialog(
    currentSettings: AppSettingsDoc?,
    isWorking: Boolean,
    onDismiss: () -> Unit,
    onSave: (enabled: Boolean, url: String, onDone: (Boolean, String?) -> Unit) -> Unit
) {
    var enabled by remember(currentSettings) {
        mutableStateOf(currentSettings?.channelEnabled ?: true)
    }
    var url by remember(currentSettings) {
        mutableStateOf(currentSettings?.channelUrl ?: "")
    }
    var errorText by remember { mutableStateOf<String?>(null) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = AdminCyan,
        unfocusedBorderColor = Color(0xFF334155),
        focusedLabelColor = AdminCyan,
        unfocusedLabelColor = AdminTextMuted,
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        cursorColor = AdminCyan
    )

    AlertDialog(
        onDismissRequest = { if (!isWorking) onDismiss() },
        containerColor = AdminSurfaceDark,
        icon = {
            Icon(
                imageVector = Icons.Filled.Link,
                contentDescription = null,
                tint = AdminCyan,
                modifier = Modifier.size(30.dp)
            )
        },
        title = {
            Text(
                text = "Channel / Telegram Link",
                color = Color.White,
                fontWeight = FontWeight.ExtraBold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "গ্লোবাল চ্যানেল লিংক আপডেট বা বন্ধ করলে যেসব এজেন্ট \"Global\" মোডে আছে তাদের অ্যাপে সাথে সাথে পরিবর্তন হবে।",
                    color = AdminTextMuted,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
                Surface(
                    color = AdminSurfaceElevated.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Color(0xFF334155))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (enabled) "Channel Link চালু আছে" else "Channel Link হাইড করা",
                            color = if (enabled) AdminEmerald else AdminRed,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = enabled,
                            onCheckedChange = {
                                enabled = it
                                errorText = null
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = AdminEmerald
                            ),
                            modifier = Modifier.testTag("global_channel_enabled_switch")
                        )
                    }
                }
                if (enabled) {
                    OutlinedTextField(
                        value = url,
                        onValueChange = {
                            url = it
                            errorText = null
                        },
                        label = { Text("Channel / Telegram URL") },
                        placeholder = { Text("https://t.me/your_channel") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("global_channel_url_input"),
                        colors = fieldColors
                    )
                }
                if (!errorText.isNullOrBlank()) {
                    Text(
                        text = errorText!!,
                        color = Color(0xFFFCA5A5),
                        fontSize = 12.sp
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanUrl = url.trim()
                    if (enabled &&
                        !cleanUrl.startsWith("https://", ignoreCase = true) &&
                        !cleanUrl.startsWith("http://", ignoreCase = true)
                    ) {
                        errorText = "চ্যানেল লিংক অবশ্যই https:// বা http:// দিয়ে শুরু হতে হবে।"
                        return@Button
                    }
                    onSave(enabled, if (enabled) cleanUrl else "") { ok, err ->
                        if (ok) {
                            onDismiss()
                        } else {
                            errorText = err ?: "সেভ করা যায়নি।"
                        }
                    }
                },
                enabled = !isWorking,
                modifier = Modifier.testTag("save_global_channel_button"),
                colors = ButtonDefaults.buttonColors(containerColor = AdminEmerald)
            ) {
                Text("Save", color = Color(0xFF042F2E), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss, enabled = !isWorking) {
                Text("বাতিল", color = AdminTextMuted)
            }
        }
    )
}
