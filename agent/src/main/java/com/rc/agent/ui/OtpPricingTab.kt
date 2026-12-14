package com.rc.agent.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PriceCheck
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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
import com.rc.agent.data.OtpRatesDoc
import com.rc.agent.ui.theme.AgentAmber
import com.rc.agent.ui.theme.AgentCyan
import com.rc.agent.ui.theme.AgentEmerald
import com.rc.agent.ui.theme.AgentRed
import com.rc.agent.ui.theme.AgentSurfaceDark
import com.rc.agent.ui.theme.AgentSurfaceElevated
import com.rc.agent.ui.theme.AgentTextMuted

@Composable
fun OtpPricingTab(
    ratesDoc: OtpRatesDoc,
    isSaving: Boolean,
    onSaveRates: (globalRate: Double, rangeRates: Map<String, Double>) -> Unit
) {
    var globalRateStr by remember(ratesDoc.globalRate) {
        mutableStateOf(String.format(java.util.Locale.US, "%.2f", ratesDoc.globalRate))
    }
    val customRanges = remember(ratesDoc.rangeRates) {
        mutableStateMapOf<String, Double>().apply { putAll(ratesDoc.rangeRates) }
    }

    var newPrefix by remember { mutableStateOf("") }
    var newPrefixRate by remember { mutableStateOf("") }
    var validationMessage by remember { mutableStateOf<String?>(null) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = AgentEmerald,
        unfocusedBorderColor = Color(0xFF334155),
        focusedLabelColor = AgentEmerald,
        unfocusedLabelColor = AgentTextMuted,
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        cursorColor = AgentEmerald,
        focusedContainerColor = AgentSurfaceElevated.copy(alpha = 0.5f),
        unfocusedContainerColor = AgentSurfaceElevated.copy(alpha = 0.3f)
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, AgentEmerald.copy(alpha = 0.35f)),
            colors = CardDefaults.cardColors(containerColor = AgentSurfaceDark)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.PriceCheck,
                        contentDescription = null,
                        tint = AgentEmerald,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "গ্লোবাল OTP প্রাইস (Global Rate)",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Text(
                    text = "সব রেঞ্জের সাধারণ OTP রেট। ইউজার প্রতিটি ভ্যালিড OTP-র জন্য এই পরিমাণ টাকা/পয়েন্ট পাবে।",
                    color = AgentTextMuted,
                    fontSize = 11.5.sp
                )

                OutlinedTextField(
                    value = globalRateStr,
                    onValueChange = {
                        globalRateStr = it
                        validationMessage = null
                    },
                    label = { Text("গ্লোবাল রেট (৳ / OTP)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("agent_global_rate_input"),
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors
                )
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, Color(0xFF1E293B)),
            colors = CardDefaults.cardColors(containerColor = AgentSurfaceDark)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "নির্দিষ্ট রেঞ্জ অনুযায়ী স্পেশাল রেট",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "যেমন: 017 বা 019 নাম্বারের জন্য আলাদা রেট সেট করতে পারেন।",
                    color = AgentTextMuted,
                    fontSize = 11.5.sp
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newPrefix,
                        onValueChange = { newPrefix = it },
                        label = { Text("Prefix (যেমন 017)") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("new_prefix_input"),
                        shape = RoundedCornerShape(10.dp),
                        singleLine = true,
                        colors = fieldColors
                    )
                    OutlinedTextField(
                        value = newPrefixRate,
                        onValueChange = { newPrefixRate = it },
                        label = { Text("রেট (৳)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("new_prefix_rate_input"),
                        shape = RoundedCornerShape(10.dp),
                        singleLine = true,
                        colors = fieldColors
                    )
                    IconButton(
                        onClick = {
                            val cleanPre = newPrefix.trim()
                            val cleanRate = newPrefixRate.toDoubleOrNull()
                            if (cleanPre.isNotEmpty() && cleanRate != null && cleanRate > 0) {
                                customRanges[cleanPre] = cleanRate
                                newPrefix = ""
                                newPrefixRate = ""
                                validationMessage = null
                            } else {
                                validationMessage = "সঠিক প্রিফিক্স এবং রেট দিন।"
                            }
                        },
                        modifier = Modifier.testTag("add_prefix_rate_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = "Add Range Rate",
                            tint = AgentCyan
                        )
                    }
                }

                if (customRanges.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        customRanges.forEach { (prefix, rate) ->
                            Surface(
                                color = AgentSurfaceElevated,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "রেঞ্জ: $prefix ➔ ৳ ${String.format(java.util.Locale.US, "%.2f", rate)}",
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp
                                    )
                                    IconButton(
                                        onClick = { customRanges.remove(prefix) },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Delete,
                                            contentDescription = "Remove Range",
                                            tint = AgentRed,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (!validationMessage.isNullOrBlank()) {
            Text(
                text = validationMessage!!,
                color = AgentRed,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }

        Button(
            onClick = {
                val gVal = globalRateStr.toDoubleOrNull()
                if (gVal == null || gVal <= 0) {
                    validationMessage = "সঠিক গ্লোবাল রেট প্রদান করুন।"
                    return@Button
                }
                onSaveRates(gVal, customRanges.toMap())
            },
            enabled = !isSaving,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("save_otp_rates_button"),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AgentEmerald)
        ) {
            if (isSaving) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = Color(0xFF042F2E),
                    strokeWidth = 2.dp
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.Save,
                    contentDescription = null,
                    tint = Color(0xFF042F2E),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "রেট সেভ করুন",
                    color = Color(0xFF042F2E),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp
                )
            }
        }
    }
}
