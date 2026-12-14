package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Female
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Male
import androidx.compose.material.icons.filled.PermDeviceInformation
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.filled.VpnLock
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.NumberApiProvider
import com.example.data.ProxyRuntimeState
import com.example.data.Z
import com.example.service.PermissionStatusHelper
import com.example.ui.theme.BrandAmber
import com.example.ui.theme.BrandCyan
import com.example.ui.theme.DrawerApiBlue
import com.example.ui.theme.DrawerCheckGreen
import com.example.ui.theme.DrawerFormatActiveGreen
import com.example.ui.theme.DrawerHistoryPurple
import com.example.ui.theme.DrawerMailBlue
import com.example.ui.theme.DrawerNamesOrange
import com.example.ui.theme.DrawerSpeedBrown
import com.example.ui.theme.DrawerTelegramBlue
import com.example.ui.theme.LocalRcPalette
import com.example.ui.theme.SectionCyan
import com.example.viewmodel.MainUiState
import java.util.Locale

@Composable
fun RcDrawerContent(
    state: MainUiState,
    proxyState: ProxyRuntimeState,
    onSetApiKey: () -> Unit,
    onSelectApiProvider: (NumberApiProvider) -> Unit = {},
    onOpenSpeed: () -> Unit,
    onToggleCheck: () -> Unit,
    onOpenTelegram: () -> Unit,
    onOpenLoginCookie: () -> Unit,
    onOpenProxySettings: () -> Unit,
    onToggleProxy: () -> Unit,
    onToggleAutoCountryProxy: (Boolean) -> Unit = {},
    onToggleAgreeProxy: (Boolean) -> Unit = {},
    onSelectSheetMode: (Int) -> Unit,
    onOpenNamesManager: () -> Unit,
    onOpenMailMod: () -> Unit,
    onOpenOtpHistory: () -> Unit,
    onClearSheet: () -> Unit,
    onOpenLanguagePicker: () -> Unit,
    onOpenUserAgent: () -> Unit,
    onRotateDeviceId: () -> Unit = {},
    onToggleRealDevice: (Boolean) -> Unit = {},
    onSelectCookieMode: (String) -> Unit = {},
    onUploadPpFolder: () -> Unit = {},
    onToggleCustomPpMode: (Boolean) -> Unit = {},
    onSelectAutoCreateGender: (String) -> Unit = {},
    onSelectAutoCreatePlatform: (String) -> Unit = {},
    onToggleTheme: () -> Unit = {},
    onToggleBubbleFirstName: (Boolean) -> Unit = {},
    onToggleBubbleLastName: (Boolean) -> Unit = {},
    onToggleBubbleGen: (Boolean) -> Unit = {},
    onToggleBubbleSheet: (Boolean) -> Unit = {},
    onToggleBubbleNumber: (Boolean) -> Unit = {},
    onToggleBubbleAutoLite: (Boolean) -> Unit = {},
    onToggleBubbleProxy: (Boolean) -> Unit = {},
    onOpenPermissionManager: () -> Unit = {},
    onOpenWallet: () -> Unit = {}
) {
    val palette = LocalRcPalette.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var permSnapshot by remember { mutableStateOf(PermissionStatusHelper.snapshot(context)) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permSnapshot = PermissionStatusHelper.snapshot(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val speedLabel = if (state.speedMultiplier % 1f == 0f) {
        "${state.speedMultiplier.toInt()}x"
    } else {
        "${state.speedMultiplier}x"
    }

    ModalDrawerSheet(
        drawerContainerColor = palette.drawerBackground,
        modifier = Modifier.width(322.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // 1. COMPACT HERO HEADER + LIVE PROXY IP STRIP
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(13.dp))
                    .background(
                        Brush.linearGradient(
                            colors = if (palette.isDark) {
                                listOf(Color(0xFF0F2038), Color(0xFF132C4A), Color(0xFF1B1938))
                            } else {
                                listOf(Color(0xFF0284C7), Color(0xFF0EA5E9), Color(0xFF2563EB))
                            }
                        )
                    )
                    .border(
                        width = 1.dp,
                        color = BrandCyan.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(13.dp)
                    )
                    .padding(horizontal = 10.dp, vertical = 7.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = Z.HUB_TITLE,
                                color = BrandAmber,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.3.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (state.isAgentLocked && state.agentName.isNotBlank()) {
                                Surface(
                                    color = BrandAmber.copy(alpha = 0.22f),
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(0.8.dp, BrandAmber.copy(alpha = 0.7f)),
                                    modifier = Modifier
                                        .padding(top = 3.dp)
                                        .testTag("menu_agent_name_badge")
                                ) {
                                    Text(
                                        text = "Ajent: ${state.agentName}",
                                        color = if (palette.isDark) BrandAmber else Color.White,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val anyKeyConfigured = state.stexApiKey.isNotBlank() ||
                                state.mkApiKey.isNotBlank() ||
                                state.slApiKey.isNotBlank() ||
                                state.arzenApiKey.isNotBlank()
                            StatusChip(
                                text = if (state.isAgentLocked) "LOCKED" else if (anyKeyConfigured) "ALL PANELS" else "NO KEYS",
                                accent = if (anyKeyConfigured) Color(0xFF34D399) else Color(0xFFF87171)
                            )
                            StatusChip(
                                text = if (state.useRealDeviceIdentity) "REAL" else state.currentDeviceId.take(6).ifEmpty { "AUTO" },
                                accent = if (state.useRealDeviceIdentity) Color(0xFF34D399) else Color(0xFF67E8F9)
                            )
                            StatusChip(
                                text = "S#${state.sheetModeType}",
                                accent = Color(0xFF6EE7B7)
                            )
                        }
                    }

                    val hasProxy = proxyState.isConnected
                    val headerCountry = proxyState.exitCountryName.ifBlank { proxyState.exitCountry }
                    val headerFlag = proxyState.exitFlag.ifBlank { if (hasProxy) "🛡️" else "🌐" }
                    Surface(
                        color = if (hasProxy) Color(0xFF064E3B).copy(alpha = 0.65f) else Color.Black.copy(alpha = 0.28f),
                        shape = RoundedCornerShape(9.dp),
                        border = BorderStroke(
                            1.dp,
                            if (hasProxy) Color(0xFF34D399).copy(alpha = 0.65f) else Color.White.copy(alpha = 0.16f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .clickable(onClick = onOpenProxySettings)
                            .testTag("menu_header_proxy_ip_badge")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (hasProxy) Color(0xFF34D399) else Color(0xFF94A3B8))
                            )
                            Text(text = headerFlag, fontSize = 13.sp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = when {
                                        hasProxy && proxyState.exitIp.isNotEmpty() ->
                                            "IP: ${proxyState.exitIp}"
                                        hasProxy && proxyState.isAutoResolving ->
                                            proxyState.targetCountryLabel.ifBlank { "Resolving IP..." }
                                        hasProxy ->
                                            "Proxy: ${proxyState.activeProfile.host}"
                                        proxyState.isAutoResolving ->
                                            "Connecting ${proxyState.targetCountryLabel}..."
                                        else -> "IP: Direct (Proxy OFF)"
                                    },
                                    color = if (hasProxy) Color(0xFFA7F3D0) else Color.White.copy(alpha = 0.92f),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (hasProxy) {
                                    val subParts = buildList {
                                        if (headerCountry.isNotEmpty()) add(headerCountry)
                                        add(proxyState.activeProfile.protocol.label)
                                        if (proxyState.latencyMs > 0L) add("${proxyState.latencyMs}ms")
                                    }
                                    Text(
                                        text = subParts.joinToString(" • "),
                                        color = Color(0xFF67E8F9),
                                        fontSize = 9.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (proxyState.autoCountryProxyEnabled) {
                                Surface(
                                    color = Color(0xFF0EA5E9).copy(alpha = 0.25f),
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(0.8.dp, Color(0xFF38BDF8).copy(alpha = 0.6f))
                                ) {
                                    Text(
                                        text = "AUTO",
                                        color = Color(0xFF7DD3FC),
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 1B. USER WALLET & WITHDRAW CARD (Only when agent-locked & withdrawEnabled)
            if (state.isAgentLocked && state.withdrawEnabled) {
                val hasWalletSession = state.walletUserUid.isNotBlank()
                Surface(
                    color = if (hasWalletSession) {
                        Color(0xFF065F46).copy(alpha = if (palette.isDark) 0.35f else 0.14f)
                    } else {
                        Color(0xFFD97706).copy(alpha = if (palette.isDark) 0.24f else 0.12f)
                    },
                    shape = RoundedCornerShape(11.dp),
                    border = BorderStroke(
                        1.2.dp,
                        if (hasWalletSession) Color(0xFF10B981) else Color(0xFFF59E0B)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .clickable(onClick = onOpenWallet)
                        .testTag("menu_wallet_withdraw")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 9.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AccountBalanceWallet,
                            contentDescription = "User Wallet & Withdraw",
                            tint = if (hasWalletSession) Color(0xFF10B981) else Color(0xFFF59E0B),
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (hasWalletSession) {
                                    "Wallet • ${state.walletUserName}"
                                } else {
                                    "Wallet & Withdraw"
                                },
                                color = palette.primaryText,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (hasWalletSession) {
                                    "Earned: ৳ ${String.format(Locale.US, "%.2f", state.walletTotalEarned)} • OTPs: ${state.walletTotalOtps}"
                                } else {
                                    "আয় দেখতে ও উইথড্র করতে লগইন/সাইনআপ করুন"
                                },
                                color = palette.secondaryText,
                                fontSize = 9.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            color = if (hasWalletSession) Color(0xFF10B981) else Color(0xFFF59E0B),
                            shape = RoundedCornerShape(7.dp)
                        ) {
                            Text(
                                text = if (hasWalletSession) {
                                    "৳ ${String.format(Locale.US, "%.2f", state.walletBalance)}"
                                } else {
                                    "LOGIN"
                                },
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            // 2. QUICK CONTROLS ROW (4 Compact Bento Tiles)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                CompactGridTile(
                    title = "Check 2x",
                    badgeText = if (state.isCheckEnabled) "ON" else "OFF",
                    icon = Icons.Filled.Shield,
                    accentColor = DrawerCheckGreen,
                    isActive = state.isCheckEnabled,
                    testTag = "menu_check_toggle",
                    onClick = onToggleCheck,
                    modifier = Modifier.weight(1f)
                )
                CompactGridTile(
                    title = "Login CC",
                    badgeText = "COOKIE",
                    icon = Icons.Filled.VpnKey,
                    accentColor = Color(0xFF7C3AED),
                    isActive = true,
                    testTag = "menu_login_cc",
                    onClick = onOpenLoginCookie,
                    modifier = Modifier.weight(1f)
                )
                CompactGridTile(
                    title = "Speed",
                    badgeText = speedLabel,
                    icon = Icons.Filled.Speed,
                    accentColor = DrawerSpeedBrown,
                    isActive = true,
                    testTag = "menu_speed_settings",
                    onClick = onOpenSpeed,
                    modifier = Modifier.weight(1f)
                )
                CompactGridTile(
                    title = "UA",
                    badgeText = if (state.currentUserAgent.isNotEmpty()) "Custom" else "Auto",
                    icon = Icons.Filled.Language,
                    accentColor = Color(0xFF0E7490),
                    isActive = state.currentUserAgent.isNotEmpty(),
                    testTag = "menu_user_agent",
                    onClick = onOpenUserAgent,
                    modifier = Modifier.weight(1f)
                )
            }

            // 3. COMPACT IN-APP PROXY BAR (Proxy + Auto-C + Agree + Switch)
            val proxyActive = proxyState.isConnected
            val proxyAccent = if (proxyActive) Color(0xFF10B981) else Color(0xFF38BDF8)
            val autoCountryOn = proxyState.autoCountryProxyEnabled
            val agreeProxyOn = proxyState.agreeProxyEnabled
            Surface(
                color = if (proxyActive) {
                    Color(0xFF10B981).copy(alpha = if (palette.isDark) 0.16f else 0.10f)
                } else {
                    palette.inputBackground
                },
                shape = RoundedCornerShape(11.dp),
                border = BorderStroke(
                    if (proxyActive) 1.3.dp else 1.dp,
                    if (proxyActive) Color(0xFF10B981) else palette.inputBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .clickable(onClick = onOpenProxySettings)
                    .testTag("menu_proxy_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.VpnLock,
                        contentDescription = "App Proxy",
                        tint = proxyAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Proxy",
                            color = palette.primaryText,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when {
                                proxyActive && proxyState.exitIp.isNotEmpty() -> proxyState.exitIp
                                proxyActive -> proxyState.activeProfile.protocol.label
                                proxyState.activeProfile.isValid -> proxyState.activeProfile.host
                                else -> "OFF"
                            },
                            color = if (proxyActive) Color(0xFF34D399) else palette.secondaryText,
                            fontSize = 9.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    MiniInlineToggleChip(
                        label = "Auto-C",
                        icon = Icons.Filled.Public,
                        isOn = autoCountryOn,
                        activeColor = Color(0xFF0EA5E9),
                        testTag = "menu_auto_country_proxy_toggle",
                        onClick = { onToggleAutoCountryProxy(!autoCountryOn) }
                    )
                    MiniInlineToggleChip(
                        label = "Agree",
                        icon = Icons.Filled.Shield,
                        isOn = agreeProxyOn,
                        activeColor = Color(0xFF10B981),
                        testTag = "menu_agree_proxy_toggle",
                        onClick = { onToggleAgreeProxy(!agreeProxyOn) }
                    )
                    Switch(
                        checked = proxyState.isConnected || proxyState.isEnabled,
                        onCheckedChange = { onToggleProxy() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = Color(0xFF10B981),
                            uncheckedThumbColor = Color(0xFF94A3B8),
                            uncheckedTrackColor = Color(0xFF1E293B)
                        ),
                        modifier = Modifier.testTag("menu_proxy_switch")
                    )
                }
            }

            // 4. GENDER & COOKIE MODE
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                CompactSegmentTile(
                    label = "Male",
                    icon = Icons.Filled.Male,
                    accentColor = Color(0xFF2563EB),
                    isSelected = state.autoCreateGender != "female",
                    testTag = "menu_gender_male",
                    onClick = { onSelectAutoCreateGender("male") },
                    modifier = Modifier.weight(1f)
                )
                CompactSegmentTile(
                    label = "Female",
                    icon = Icons.Filled.Female,
                    accentColor = Color(0xFFDB2777),
                    isSelected = state.autoCreateGender == "female",
                    testTag = "menu_gender_female",
                    onClick = { onSelectAutoCreateGender("female") },
                    modifier = Modifier.weight(1f)
                )
                CompactSegmentTile(
                    label = "S-Cookie",
                    icon = Icons.Filled.Lock,
                    accentColor = Color(0xFF059669),
                    isSelected = state.cookieCaptureMode != "B",
                    testTag = "menu_cookie_mode_s",
                    onClick = { onSelectCookieMode("S") },
                    modifier = Modifier.weight(1f)
                )
                CompactSegmentTile(
                    label = "B-Cookie",
                    icon = Icons.Filled.Sync,
                    accentColor = Color(0xFF0284C7),
                    isSelected = state.cookieCaptureMode == "B",
                    testTag = "menu_cookie_mode_b",
                    onClick = { onSelectCookieMode("B") },
                    modifier = Modifier.weight(1f)
                )
            }

            // 5. SHEET FORMAT (3x2 Compact Grid)
            SectionLabel(title = "SHEET FORMAT", color = SectionCyan)
            val formats = listOf(
                1 to "1. U+P+CK",
                2 to "2. U+P+2FA",
                3 to "3. +CK+Mail",
                4 to "4. +CK+2FA",
                5 to "5. +2FA+CK",
                6 to "6. +2FA+Mail"
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                formats.chunked(3).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        rowItems.forEach { (mode, label) ->
                            CompactSheetFormatChip(
                                title = label,
                                isSelected = state.sheetModeType == mode,
                                testTag = "menu_mode_$mode",
                                onClick = { onSelectSheetMode(mode) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // 6. SYSTEM & TOOLS (3x4 Organized Bento Grid)
            SectionLabel(title = "SYSTEM & TOOLS", color = BrandAmber)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    CompactGridTile(
                        title = "Perms",
                        badgeText = "${permSnapshot.grantedCount}/${permSnapshot.totalCount}",
                        icon = Icons.Filled.Security,
                        accentColor = if (permSnapshot.allGranted) Color(0xFF10B981) else Color(0xFFF59E0B),
                        isActive = permSnapshot.allGranted,
                        testTag = "menu_permission_manager",
                        onClick = onOpenPermissionManager,
                        modifier = Modifier.weight(1f)
                    )
                    CompactGridTile(
                        title = "ProxyCfg",
                        badgeText = if (proxyState.isConnected) "ON" else "SETUP",
                        icon = Icons.Filled.VpnLock,
                        accentColor = if (proxyState.isConnected) Color(0xFF10B981) else Color(0xFF0EA5E9),
                        isActive = proxyState.isConnected,
                        testTag = "menu_proxy_settings",
                        onClick = onOpenProxySettings,
                        modifier = Modifier.weight(1f)
                    )
                    if (!state.isAgentLocked) {
                        CompactGridTile(
                            title = "API Keys",
                            badgeText = if (state.activeApiKey.isNotBlank()) state.activeProvider.shortLabel else "ADD",
                            icon = Icons.Filled.Key,
                            accentColor = DrawerApiBlue,
                            isActive = state.activeApiKey.isNotBlank(),
                            testTag = "menu_set_rc_api_key",
                            onClick = onSetApiKey,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    CompactGridTile(
                        title = "Dev ID",
                        badgeText = if (state.useRealDeviceIdentity) "REAL" else state.currentDeviceId.take(4).ifEmpty { "NEW" },
                        icon = Icons.Filled.PermDeviceInformation,
                        accentColor = Color(0xFF059669),
                        isActive = true,
                        testTag = "menu_device_id",
                        onClick = onRotateDeviceId,
                        modifier = Modifier.weight(1f)
                    )
                    CompactGridTile(
                        title = "RealPhone",
                        badgeText = if (state.useRealDeviceIdentity) "ON" else "OFF",
                        icon = Icons.Filled.Smartphone,
                        accentColor = Color(0xFF10B981),
                        isActive = state.useRealDeviceIdentity,
                        testTag = "menu_real_device_switch_row",
                        badgeTestTag = "menu_real_device_switch",
                        onClick = { onToggleRealDevice(!state.useRealDeviceIdentity) },
                        modifier = Modifier.weight(1f)
                    )
                    if (state.telegramChannelUrl.isNotBlank()) {
                        CompactGridTile(
                            title = "Telegram",
                            badgeText = "JOIN",
                            icon = Icons.AutoMirrored.Filled.Send,
                            accentColor = DrawerTelegramBlue,
                            isActive = true,
                            testTag = "menu_telegram_channel",
                            onClick = onOpenTelegram,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    CompactGridTile(
                        title = "Names",
                        badgeText = if (state.customNamesList.isNotBlank()) "LIST" else "AUTO",
                        icon = Icons.Filled.Edit,
                        accentColor = DrawerNamesOrange,
                        isActive = state.customNamesList.isNotBlank(),
                        testTag = "menu_custom_name",
                        onClick = onOpenNamesManager,
                        modifier = Modifier.weight(1f)
                    )
                    CompactGridTile(
                        title = "Mail Mod",
                        badgeText = if (state.mailModList.isNotBlank()) "LIST" else "CFG",
                        icon = Icons.Filled.Email,
                        accentColor = DrawerMailBlue,
                        isActive = state.mailModList.isNotBlank(),
                        testTag = "menu_mail_mod",
                        onClick = onOpenMailMod,
                        modifier = Modifier.weight(1f)
                    )
                    CompactGridTile(
                        title = "OTP Log",
                        badgeText = "VIEW",
                        icon = Icons.Filled.History,
                        accentColor = DrawerHistoryPurple,
                        isActive = true,
                        testTag = "menu_history_otp",
                        onClick = onOpenOtpHistory,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    CompactGridTile(
                        title = "Theme",
                        badgeText = if (state.isDarkTheme) "DARK" else "LIGHT",
                        icon = if (state.isDarkTheme) Icons.Filled.DarkMode else Icons.Filled.LightMode,
                        accentColor = BrandAmber,
                        isActive = state.isDarkTheme,
                        testTag = "menu_theme_toggle",
                        onClick = onToggleTheme,
                        modifier = Modifier.weight(1f)
                    )
                    CompactGridTile(
                        title = "Upload PP",
                        badgeText = if (state.customPpCount > 0) "${state.customPpCount}" else "DIR",
                        icon = Icons.Filled.FolderOpen,
                        accentColor = Color(0xFFEA580C),
                        isActive = state.customPpCount > 0,
                        testTag = "menu_upload_pp",
                        onClick = onUploadPpFolder,
                        modifier = Modifier.weight(1f)
                    )
                    CompactGridTile(
                        title = "PP Source",
                        badgeText = if (state.isCustomPpMode) "CUST" else "AUTO",
                        icon = Icons.Filled.PhotoLibrary,
                        accentColor = Color(0xFF0284C7),
                        isActive = state.isCustomPpMode,
                        testTag = "menu_custom_pp_switch_row",
                        badgeTestTag = "menu_custom_pp_switch",
                        onClick = { onToggleCustomPpMode(!state.isCustomPpMode) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 7. SHORT (BUBBLES) + CLEAR SHEET (4x2 Compact Grid)
            SectionLabel(title = "SHORT (BUBBLES) & SHEET", color = SectionCyan)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    CompactBubbleChip(
                        title = "F.Name",
                        checked = state.showBubbleFirstName,
                        onCheckedChange = onToggleBubbleFirstName,
                        testTag = "menu_shortcut_firstname",
                        modifier = Modifier.weight(1f)
                    )
                    CompactBubbleChip(
                        title = "L.Name",
                        checked = state.showBubbleLastName,
                        onCheckedChange = onToggleBubbleLastName,
                        testTag = "menu_shortcut_lastname",
                        modifier = Modifier.weight(1f)
                    )
                    CompactBubbleChip(
                        title = "Gen 2FA",
                        checked = state.showBubbleGen,
                        onCheckedChange = onToggleBubbleGen,
                        testTag = "menu_shortcut_gen",
                        modifier = Modifier.weight(1f)
                    )
                    CompactBubbleChip(
                        title = "Sheet",
                        checked = state.showBubbleSheet,
                        onCheckedChange = onToggleBubbleSheet,
                        testTag = "menu_shortcut_sheet",
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    CompactBubbleChip(
                        title = "Number",
                        checked = state.showBubbleNumber,
                        onCheckedChange = onToggleBubbleNumber,
                        testTag = "menu_shortcut_number",
                        modifier = Modifier.weight(1f)
                    )
                    CompactBubbleChip(
                        title = "Auto FB",
                        checked = state.showBubbleAutoLite,
                        onCheckedChange = onToggleBubbleAutoLite,
                        testTag = "menu_shortcut_autolite",
                        modifier = Modifier.weight(1f)
                    )
                    CompactBubbleChip(
                        title = "Proxy",
                        checked = state.showBubbleProxy,
                        onCheckedChange = onToggleBubbleProxy,
                        testTag = "menu_shortcut_proxy",
                        modifier = Modifier.weight(1f)
                    )
                    // Clear Excel Sheet destructive action tile
                    Surface(
                        color = Color(0xFF991B1B).copy(alpha = if (palette.isDark) 0.30f else 0.13f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.55f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onClearSheet)
                            .testTag("menu_sheet_clear")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 5.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteSweep,
                                contentDescription = "Clear Excel Sheet",
                                tint = if (palette.isDark) Color(0xFFFCA5A5) else Color(0xFFDC2626),
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Clear",
                                color = if (palette.isDark) Color(0xFFFCA5A5) else Color(0xFFB91C1C),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(title: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier.padding(horizontal = 2.dp, vertical = 1.dp)
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(10.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(color)
        )
        Text(
            text = title,
            color = color,
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.8.sp
        )
    }
}

@Composable
private fun StatusChip(text: String, accent: Color) {
    Surface(
        color = Color.Black.copy(alpha = 0.28f),
        shape = RoundedCornerShape(6.dp)
    ) {
        Text(
            text = text,
            color = accent,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun CompactGridTile(
    title: String,
    badgeText: String,
    icon: ImageVector,
    accentColor: Color,
    isActive: Boolean,
    testTag: String,
    badgeTestTag: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalRcPalette.current
    val containerBg = if (isActive) {
        accentColor.copy(alpha = if (palette.isDark) 0.22f else 0.13f)
    } else {
        palette.inputBackground
    }
    val borderColor = if (isActive) {
        accentColor.copy(alpha = 0.65f)
    } else {
        palette.inputBorder
    }

    Surface(
        color = containerBg,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = if (isActive) accentColor else palette.secondaryText,
                    modifier = Modifier.size(14.dp)
                )
                Surface(
                    color = if (isActive) accentColor else palette.drawerInactiveItem,
                    shape = RoundedCornerShape(5.dp),
                    modifier = if (badgeTestTag != null) Modifier.testTag(badgeTestTag) else Modifier
                ) {
                    Text(
                        text = badgeText,
                        color = if (isActive) Color.White else palette.secondaryText,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = title,
                color = palette.primaryText,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MiniInlineToggleChip(
    label: String,
    icon: ImageVector,
    isOn: Boolean,
    activeColor: Color,
    testTag: String,
    onClick: () -> Unit
) {
    val palette = LocalRcPalette.current
    Surface(
        color = if (isOn) activeColor.copy(alpha = if (palette.isDark) 0.26f else 0.16f) else palette.drawerInactiveItem,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, if (isOn) activeColor else palette.inputBorder),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isOn) activeColor else palette.secondaryText,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = label,
                color = if (isOn) palette.primaryText else palette.secondaryText,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CompactSegmentTile(
    label: String,
    icon: ImageVector,
    accentColor: Color,
    isSelected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalRcPalette.current
    val bgColor = if (isSelected) {
        accentColor.copy(alpha = if (palette.isDark) 0.26f else 0.14f)
    } else {
        palette.inputBackground
    }
    val borderColor = if (isSelected) accentColor else palette.inputBorder

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(if (isSelected) 1.4.dp else 1.dp, borderColor),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 5.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isSelected) accentColor else palette.secondaryText,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = label,
                color = if (isSelected && palette.isDark) Color.White else palette.primaryText,
                fontSize = 10.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CompactSheetFormatChip(
    title: String,
    isSelected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalRcPalette.current
    val bgColor = if (isSelected) {
        DrawerFormatActiveGreen.copy(alpha = if (palette.isDark) 0.24f else 0.14f)
    } else {
        palette.inputBackground
    }
    val borderColor = if (isSelected) DrawerFormatActiveGreen else palette.inputBorder

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(9.dp),
        border = BorderStroke(if (isSelected) 1.4.dp else 1.dp, borderColor),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                color = if (isSelected) {
                    if (palette.isDark) Color.White else Color(0xFF065F46)
                } else {
                    palette.primaryText
                },
                fontSize = 10.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (isSelected) {
                Spacer(modifier = Modifier.width(2.dp))
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Selected",
                    tint = DrawerFormatActiveGreen,
                    modifier = Modifier.size(12.dp)
                )
            }
        }
    }
}

@Composable
private fun CompactBubbleChip(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalRcPalette.current
    val bgColor = if (checked) {
        BrandCyan.copy(alpha = if (palette.isDark) 0.20f else 0.12f)
    } else {
        palette.inputBackground
    }
    val borderColor = if (checked) BrandCyan.copy(alpha = 0.75f) else palette.inputBorder
    Surface(
        color = bgColor,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(if (checked) 1.3.dp else 1.dp, borderColor),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable { onCheckedChange(!checked) }
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = title,
                color = palette.primaryText,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Surface(
                color = if (checked) BrandCyan else palette.drawerInactiveItem,
                shape = RoundedCornerShape(4.dp)
            ) {
                Text(
                    text = if (checked) "ON" else "OFF",
                    color = if (checked) Color.White else palette.secondaryText,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                )
            }
        }
    }
}
