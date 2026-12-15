package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VpnLock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.AppProxyEngine
import com.example.data.CountryDialCodeHelper
import com.example.data.FacebookLanguages
import com.example.data.FbLanguageOption
import com.example.data.NoticeItem
import com.example.data.NumberApiProvider
import com.example.data.OtpRecord
import com.example.data.PasswordHelper
import com.example.data.PpCategory
import com.example.data.Z
import com.example.data.ProxyProfile
import com.example.data.ProxyProtocol
import com.example.data.ProxyRuntimeState
import com.example.data.ProxyTestResult
import android.Manifest
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.AppUpdateDoc
import com.example.data.CustomPpFolderManager
import com.example.data.LinkGuard
import com.example.data.ProfilePhotoBank
import com.example.data.TerminalRangeItem
import com.example.data.UpdateDownloadState
import com.example.data.copyToClipboard
import com.example.service.PermissionStatusHelper
import com.example.ui.theme.BrandCyan
import com.example.ui.theme.Btn2FaPurple
import com.example.ui.theme.BtnRangeTeal
import com.example.ui.theme.LocalRcPalette
import com.example.viewmodel.ActiveDialog
import com.example.viewmodel.MainUiState
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.SystemUpdate
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun RcDialogsHost(
    state: MainUiState,
    proxyState: ProxyRuntimeState,
    otpHistory: List<OtpRecord>,
    notices: List<NoticeItem>,
    noticeError: String,
    onDismiss: () -> Unit,
    onSelectRangeTab: (Int) -> Unit = {},
    onSelectRangeProvider: (NumberApiProvider) -> Unit = {},
    onSelectRangeProviderFilter: (NumberApiProvider?) -> Unit = {},
    onRefreshRanges: () -> Unit = { onSelectRangeTab(2) },
    onRangeSearchChange: (String) -> Unit,
    onSelectRange: (TerminalRangeItem) -> Unit,
    onSelectConsoleProviderFilter: (NumberApiProvider?) -> Unit = {},
    onConsoleSearchChange: (String) -> Unit = {},
    onToggleConsoleAutoLive: () -> Unit = {},
    onRefreshConsole: () -> Unit = {},
    onSaveRcApi: (String) -> Boolean,
    onSaveApiKeys: (String, String, String, String, NumberApiProvider) -> Boolean = { rc, _, _, _, _ -> onSaveRcApi(rc) },
    onSelectSpeed: (Float) -> Unit,
    onRefreshNotices: () -> Unit,
    onOpenNoticeCenter: () -> Unit,
    onDismissStartupNotice: () -> Unit,
    onSavePassword: (pass: String, isRandom: Boolean, useDate: Boolean, dateSuffix: String) -> Unit,
    onCopyPassword: (String) -> Unit = {},
    onSaveCustomNames: (String) -> Unit,
    onClearCustomNames: () -> Unit,
    onSaveMailMod: (String, String) -> Unit,
    onExportCsv: () -> Unit,
    onCopyAllSheet: () -> Unit,
    onCheckSheetUids: () -> Unit = {},
    onClearSheet: () -> Unit,
    onSaveTwoFaPrompt: (uid: String, cookies: String, mode: Int, secret: String) -> Unit,
    onClearOtpHistory: () -> Unit,
    onSelectFbLanguage: (FbLanguageOption) -> Unit,
    onSelectPpCategory: (PpCategory) -> Unit,
    onToggleCustomPpMode: (Boolean) -> Unit = {},
    onPickCustomPpFolder: () -> Unit = {},
    onUseCustomPp: () -> Unit = {},
    onSetUserAgent: (String) -> Unit,
    onLoginCookie: (String) -> Unit,
    onConnectProxy: (ProxyProfile) -> Unit,
    onDisconnectProxy: () -> Unit,
    onSaveProxyProfile: (ProxyProfile) -> Unit,
    onSaveProxyProfilesBatch: (List<ProxyProfile>) -> Unit = {},
    onDeleteProxyProfile: (String) -> Unit,
    onTestProxy: (ProxyProfile, (ProxyTestResult) -> Unit) -> Unit,
    onToggleAutoCountryProxy: (Boolean) -> Unit = {},
    onToggleAutoConnectProxy: (Boolean) -> Unit = {},
    onToggleCheckProxyOnly: (Boolean) -> Unit = {},
    onToggleAgreeProxy: (Boolean) -> Unit = {},
    onWalletLoginOrRegister: (String, String, Boolean) -> Unit = { _, _, _ -> },
    onWalletLogout: () -> Unit = {},
    onSubmitWithdraw: (String, String, String) -> Unit = { _, _, _ -> }
) {
    when (val dialog = state.activeDialog) {
        ActiveDialog.None -> Unit
        ActiveDialog.LoginCookie -> {
            LoginCookieDialog(
                onDismiss = onDismiss,
                onLogin = onLoginCookie
            )
        }
        ActiveDialog.RangePicker -> {
            RangePickerDialog(
                state = state,
                onDismiss = onDismiss,
                onSelectProviderFilter = onSelectRangeProviderFilter,
                onRefresh = onRefreshRanges,
                onSearchChange = onRangeSearchChange,
                onSelect = onSelectRange
            )
        }
        ActiveDialog.ConsoleViewer -> {
            ConsoleViewerDialog(
                state = state,
                onDismiss = onDismiss,
                onSelectProviderFilter = onSelectConsoleProviderFilter,
                onSearchChange = onConsoleSearchChange,
                onToggleAutoLive = onToggleConsoleAutoLive,
                onRefresh = onRefreshConsole,
                onSelect = onSelectRange
            )
        }
        ActiveDialog.RcApiKey -> {
            RcApiKeyDialog(
                currentStexKey = state.stexApiKey,
                currentMkKey = state.mkApiKey,
                currentSlKey = state.slApiKey,
                currentArzenKey = state.arzenApiKey,
                currentProvider = state.activeProvider,
                isAgentLocked = state.isAgentLocked,
                agentName = state.agentName,
                stexActive = state.stexActive,
                mkActive = state.mkActive,
                slActive = state.slActive,
                arzenActive = state.arzenActive,
                onDismiss = onDismiss,
                onSaveApiKeys = onSaveApiKeys
            )
        }
        ActiveDialog.SpeedSelector -> {
            SpeedMultiplierDialog(
                currentSpeed = state.speedMultiplier,
                agreeProxyEnabled = proxyState.agreeProxyEnabled,
                onToggleAgreeProxy = onToggleAgreeProxy,
                notices = notices,
                noticeError = noticeError,
                onDismiss = onDismiss,
                onSelect = onSelectSpeed,
                onRefreshNotices = onRefreshNotices,
                onOpenAllNotices = onOpenNoticeCenter
            )
        }
        ActiveDialog.Notices -> {
            NoticeCenterDialog(
                notices = notices,
                noticeError = noticeError,
                onRefresh = onRefreshNotices,
                onDismiss = onDismiss
            )
        }
        ActiveDialog.PasswordManager -> {
            PasswordManagerDialog(
                currentPassword = state.savedPassword,
                isRandomPassword = state.isRandomPassword,
                usePasswordDate = state.usePasswordDate,
                passwordDateSuffix = state.passwordDateSuffix,
                activeSessionPassword = state.activeSessionPassword,
                onDismiss = onDismiss,
                onCopyPassword = onCopyPassword,
                onSave = onSavePassword
            )
        }
        ActiveDialog.NamesManager -> {
            NamesManagerDialog(
                currentNames = state.customNamesList,
                onDismiss = onDismiss,
                onSave = onSaveCustomNames,
                onClear = onClearCustomNames
            )
        }
        ActiveDialog.MailMod -> {
            MailModDialog(
                currentMailList = state.mailModList,
                currentDongVanKey = state.dongVanApiKey,
                onDismiss = onDismiss,
                onSave = onSaveMailMod
            )
        }
        ActiveDialog.SheetPreview -> {
            SheetPreviewDialog(
                sheetData = state.savedSheetData,
                uidCheckStatuses = state.uidCheckStatuses,
                isUidChecking = state.isUidCheckTabOpen,
                uidCheckStatusText = state.uidCheckStatusText,
                onDismiss = onDismiss,
                onDownloadCsv = onExportCsv,
                onCopyAll = onCopyAllSheet,
                onCheck = onCheckSheetUids,
                onClear = onClearSheet
            )
        }
        ActiveDialog.OtpHistory -> {
            OtpHistoryDialog(
                records = otpHistory,
                onDismiss = onDismiss,
                onClearHistory = onClearOtpHistory
            )
        }
        ActiveDialog.LanguagePicker -> {
            LanguagePickerDialog(
                currentLocale = state.fbLocale,
                onDismiss = onDismiss,
                onSelectLanguage = onSelectFbLanguage
            )
        }
        ActiveDialog.AutoPpPicker -> {
            AutoPpPickerDialog(
                state = state,
                onDismiss = onDismiss,
                onSelectCategory = onSelectPpCategory,
                onToggleCustomMode = onToggleCustomPpMode,
                onPickCustomFolder = onPickCustomPpFolder,
                onUseCustomPp = onUseCustomPp
            )
        }
        ActiveDialog.UserAgentPicker -> {
            UserAgentPickerDialog(
                currentUserAgent = state.currentUserAgent,
                onDismiss = onDismiss,
                onSave = onSetUserAgent
            )
        }
        ActiveDialog.ProxySettings -> {
            ProxySettingsDialog(
                proxyState = proxyState,
                onDismiss = onDismiss,
                onConnect = onConnectProxy,
                onDisconnect = onDisconnectProxy,
                onSaveProfile = onSaveProxyProfile,
                onSaveBatch = onSaveProxyProfilesBatch,
                onDeleteProfile = onDeleteProxyProfile,
                onTest = onTestProxy,
                onToggleAutoCountry = onToggleAutoCountryProxy,
                onToggleAutoConnect = onToggleAutoConnectProxy,
                onToggleCheckProxy = onToggleCheckProxyOnly,
                onToggleAgreeProxy = onToggleAgreeProxy
            )
        }
        ActiveDialog.ConfirmClearSheet -> {
            val rowCount = remember(state.savedSheetData) {
                if (state.savedSheetData.isBlank()) 0
                else state.savedSheetData.trim().split("\n").count { it.isNotEmpty() }
            }
            ConfirmClearSheetDialog(
                rowCount = rowCount,
                onDismiss = onDismiss,
                onConfirm = {
                    onClearSheet()
                    onDismiss()
                }
            )
        }

        ActiveDialog.SheetEditor -> Unit

        ActiveDialog.OverlayPermissionPrompt -> {
            OverlayPermissionPromptDialog(onDismiss = onDismiss)
        }

        ActiveDialog.PermissionManager -> {
            PermissionManagerDialog(onDismiss = onDismiss)
        }

        ActiveDialog.Wallet -> {
            UserWalletDialog(
                state = state,
                onDismiss = onDismiss,
                onLoginOrRegister = onWalletLoginOrRegister,
                onLogout = onWalletLogout,
                onSubmitWithdraw = onSubmitWithdraw
            )
        }

        is ActiveDialog.TwoFaSavePrompt -> {
            TwoFaSavePromptDialog(
                mode = dialog.mode,
                defaultSecret = state.last2FaSecret,
                onDismiss = onDismiss,
                onSave = { secret ->
                    onSaveTwoFaPrompt(dialog.uid, dialog.cookies, dialog.mode, secret)
                }
            )
        }
    }

    val startupPopup = state.startupNoticePopup
    if (startupPopup != null && state.activeDialog == ActiveDialog.None) {
        StartupNoticePopupDialog(
            notice = startupPopup,
            onDismiss = onDismissStartupNotice,
            onViewAll = onOpenNoticeCenter
        )
    }
}

@Composable
private fun RangePickerDialog(
    state: MainUiState,
    onDismiss: () -> Unit,
    onSelectProviderFilter: (NumberApiProvider?) -> Unit = {},
    onRefresh: () -> Unit = {},
    onSearchChange: (String) -> Unit,
    onSelect: (TerminalRangeItem) -> Unit
) {
    val palette = LocalRcPalette.current
    val activeRangeCode = state.rangeInput.trim().ifEmpty { state.selectedRid.trim() }
    val activeCountry = remember(activeRangeCode) {
        CountryDialCodeHelper.detectFromPhoneNumber(activeRangeCode)
    }

    val headerGradient = if (palette.isDark) {
        Brush.horizontalGradient(listOf(Color(0xFF0E2238), Color(0xFF0A2E2E)))
    } else {
        Brush.horizontalGradient(listOf(Color(0xFFE0F2FE), Color(0xFFCCFBF1)))
    }
    val tealAccent = if (palette.isDark) Color(0xFF2DD4BF) else BtnRangeTeal
    val emeraldAccent = if (palette.isDark) Color(0xFF34D399) else Color(0xFF059669)
    val amberAccent = if (palette.isDark) Color(0xFFFB923C) else Color(0xFFEA580C)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 540.dp)
                .testTag("dialog_range_picker"),
            shape = RoundedCornerShape(22.dp),
            color = palette.dialogBackground,
            border = BorderStroke(1.2.dp, palette.dialogBorder),
            tonalElevation = 8.dp,
            shadowElevation = 16.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Top Gradient Header Banner
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(headerGradient)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(tealAccent.copy(alpha = if (palette.isDark) 0.18f else 0.15f))
                                .border(1.dp, tealAccent.copy(alpha = 0.4f), RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Public,
                                contentDescription = "Facebook Ranges",
                                tint = tealAccent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Facebook Live Ranges (All Panels)",
                                color = palette.primaryText,
                                fontSize = 16.5.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = state.rangeBalanceText,
                                color = emeraldAccent,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = onRefresh,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.dialogCard.copy(alpha = 0.85f))
                                .border(1.dp, palette.dialogBorder, RoundedCornerShape(12.dp))
                                .testTag("btn_refresh_ranges")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Refresh Facebook Ranges",
                                tint = palette.accentCyan,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFEF4444).copy(alpha = if (palette.isDark) 0.18f else 0.12f))
                                .border(
                                    1.dp,
                                    Color(0xFFEF4444).copy(alpha = 0.35f),
                                    RoundedCornerShape(12.dp)
                                )
                                .testTag("btn_close_ranges")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Close",
                                tint = if (palette.isDark) Color(0xFFF87171) else Color(0xFFDC2626),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // Active Range + Auto Country Short Name Banner
                    if (activeRangeCode.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.dialogCard.copy(alpha = if (palette.isDark) 0.78f else 0.92f))
                                .border(1.dp, tealAccent.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = activeCountry?.flag ?: "🌐",
                                fontSize = 18.sp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = activeCountry?.name ?: "Custom Range",
                                        color = palette.primaryText,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (activeCountry != null) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        RangeBadge(
                                            text = activeCountry.isoCode,
                                            textColor = tealAccent,
                                            bgColor = tealAccent.copy(alpha = 0.15f),
                                            borderColor = tealAccent.copy(alpha = 0.4f)
                                        )
                                    }
                                }
                                Text(
                                    text = "Active: $activeRangeCode",
                                    color = palette.secondaryText,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(emeraldAccent.copy(alpha = 0.14f))
                                    .border(0.8.dp, emeraldAccent.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Person,
                                    contentDescription = null,
                                    tint = emeraldAccent,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = if (activeCountry != null) "${activeCountry.isoCode} Names" else "Auto Names",
                                    color = emeraldAccent,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    // Search Bar
                    OutlinedTextField(
                        value = state.rangeSearchQuery,
                        onValueChange = onSearchChange,
                        placeholder = {
                            Text(
                                text = "Search FB range, RC-, RCHUB-, country (SL, BD)...",
                                color = palette.secondaryText,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = "Search",
                                tint = palette.accentCyan,
                                modifier = Modifier.size(19.dp)
                            )
                        },
                        trailingIcon = {
                            if (state.rangeSearchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchChange("") }) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Clear Search",
                                        tint = palette.secondaryText,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = palette.primaryText,
                            unfocusedTextColor = palette.primaryText,
                            focusedContainerColor = palette.dialogCard,
                            unfocusedContainerColor = palette.dialogCard,
                            focusedBorderColor = tealAccent,
                            unfocusedBorderColor = palette.dialogBorder
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_range_search")
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            if (state.isRangesLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = tealAccent
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text(
                                text = state.rangeStatusText,
                                color = palette.secondaryText,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    when {
                        state.isRangesLoading && state.rangeItems.isEmpty() -> {
                            RangeLoadingBox(
                                text = "Fetching Facebook ranges...",
                                accent = tealAccent
                            )
                        }

                        state.rangeItems.isEmpty() -> {
                            RangeEmptyBox(
                                message = state.rangeStatusText,
                                showClearSearch = state.rangeSearchQuery.isNotEmpty(),
                                onClearSearch = { onSearchChange("") },
                                onRetry = onRefresh
                            )
                        }

                        else -> {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 240.dp, max = 380.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                itemsIndexed(
                                    state.rangeItems,
                                    key = { idx, item -> "${idx}_${item.provider?.id ?: ""}_${item.rid}_${item.rangeRaw}_${item.batchTag}" }
                                ) { _, item ->
                                    val isSelected = item.rid.equals(state.selectedRid, ignoreCase = true) ||
                                        item.rid.equals(state.rangeInput.trim(), ignoreCase = true)
                                    RangeEntryCard(
                                        item = item,
                                        isSelected = isSelected,
                                        accentColor = tealAccent,
                                        emeraldAccent = emeraldAccent,
                                        amberAccent = amberAccent,
                                        testTag = "range_item_${item.rid}",
                                        onClick = { onSelect(item) }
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
private fun ConsoleViewerDialog(
    state: MainUiState,
    onDismiss: () -> Unit,
    onSelectProviderFilter: (NumberApiProvider?) -> Unit,
    onSearchChange: (String) -> Unit,
    onToggleAutoLive: () -> Unit,
    onRefresh: () -> Unit,
    onSelect: (TerminalRangeItem) -> Unit
) {
    val palette = LocalRcPalette.current
    val amberAccent = if (palette.isDark) Color(0xFFFBBF24) else Color(0xFFD97706)
    val emeraldAccent = if (palette.isDark) Color(0xFF34D399) else Color(0xFF059669)
    val tealAccent = if (palette.isDark) Color(0xFF2DD4BF) else BtnRangeTeal

    val headerGradient = if (palette.isDark) {
        Brush.horizontalGradient(listOf(Color(0xFF231709), Color(0xFF151E2E)))
    } else {
        Brush.horizontalGradient(listOf(Color(0xFFFEF3C7), Color(0xFFE0F2FE)))
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 560.dp)
                .testTag("dialog_console_viewer"),
            shape = RoundedCornerShape(22.dp),
            color = palette.dialogBackground,
            border = BorderStroke(1.2.dp, palette.dialogBorder),
            tonalElevation = 8.dp,
            shadowElevation = 16.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(headerGradient)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(amberAccent.copy(alpha = if (palette.isDark) 0.18f else 0.16f))
                                .border(1.dp, amberAccent.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Sensors,
                                contentDescription = "Live Console & Radar",
                                tint = amberAccent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Live Console / Radar (All Panels)",
                                color = palette.primaryText,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = state.consoleSummaryText,
                                color = emeraldAccent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Surface(
                            color = if (state.isConsoleAutoLive) {
                                emeraldAccent.copy(alpha = if (palette.isDark) 0.22f else 0.16f)
                            } else {
                                palette.dialogCard
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                1.dp,
                                if (state.isConsoleAutoLive) emeraldAccent.copy(alpha = 0.6f) else palette.dialogBorder
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onToggleAutoLive)
                                .testTag("btn_console_auto_live")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(if (state.isConsoleAutoLive) emeraldAccent else palette.secondaryText)
                                )
                                Text(
                                    text = if (state.isConsoleAutoLive) "LIVE" else "PAUSED",
                                    color = if (state.isConsoleAutoLive) emeraldAccent else palette.secondaryText,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(6.dp))
                        IconButton(
                            onClick = onRefresh,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(palette.dialogCard.copy(alpha = 0.85f))
                                .border(1.dp, palette.dialogBorder, RoundedCornerShape(11.dp))
                                .testTag("btn_refresh_console")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Refresh Console",
                                tint = palette.accentCyan,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(Color(0xFFEF4444).copy(alpha = if (palette.isDark) 0.18f else 0.12f))
                                .border(1.dp, Color(0xFFEF4444).copy(alpha = 0.35f), RoundedCornerShape(11.dp))
                                .testTag("btn_close_console")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Close Console",
                                tint = if (palette.isDark) Color(0xFFF87171) else Color(0xFFDC2626),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    OutlinedTextField(
                        value = state.consoleSearchQuery,
                        onValueChange = onSearchChange,
                        placeholder = {
                            Text(
                                text = "Search console: RC-, RCHUB-, country (SL, BD)...",
                                color = palette.secondaryText,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = "Search Console",
                                tint = amberAccent,
                                modifier = Modifier.size(19.dp)
                            )
                        },
                        trailingIcon = {
                            if (state.consoleSearchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchChange("") }) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Clear Console Search",
                                        tint = palette.secondaryText,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = palette.primaryText,
                            unfocusedTextColor = palette.primaryText,
                            focusedContainerColor = palette.dialogCard,
                            unfocusedContainerColor = palette.dialogCard,
                            focusedBorderColor = amberAccent,
                            unfocusedBorderColor = palette.dialogBorder
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_console_search")
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (state.isConsoleLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = amberAccent
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(
                            text = state.consoleStatusText,
                            color = palette.secondaryText,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    when {
                        state.isConsoleLoading && state.consoleItems.isEmpty() -> {
                            RangeLoadingBox(
                                text = "Polling Console & Radar across all panels...",
                                accent = amberAccent
                            )
                        }

                        state.consoleItems.isEmpty() -> {
                            RangeEmptyBox(
                                message = state.consoleStatusText,
                                showClearSearch = state.consoleSearchQuery.isNotEmpty(),
                                onClearSearch = { onSearchChange("") },
                                onRetry = onRefresh
                            )
                        }

                        else -> {
                            val items = state.consoleItems
                            val masterRange = items.firstOrNull()
                            val appHitsMap = remember(items) {
                                val map = mutableMapOf<String, Pair<Int, String>>()
                                for (entry in items) {
                                    val app = entry.appName.ifEmpty {
                                        com.example.data.SmsClassificationHelper.detectFbApp(entry.messagePreview)
                                    }
                                    val current = map[app] ?: Pair(0, entry.rangeRaw)
                                    val totalH = current.first + maxOf(entry.hits, 1)
                                    val bestR = if (entry.hits >= (items.firstOrNull { it.rangeRaw == current.second }?.hits ?: 0)) {
                                        entry.rangeRaw
                                    } else {
                                        current.second
                                    }
                                    map[app] = Pair(totalH, bestR)
                                }
                                map
                            }
                            val topAppEntry = appHitsMap.maxByOrNull { it.value.first }
                            val topAppName = topAppEntry?.key ?: (masterRange?.appName?.ifEmpty { "Lite" } ?: "Lite")
                            val topAppHits = topAppEntry?.value?.first ?: (masterRange?.hits ?: 1)
                            val topAppRange = topAppEntry?.value?.second ?: (masterRange?.rangeRaw ?: "")

                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        color = amberAccent.copy(alpha = if (palette.isDark) 0.16f else 0.12f),
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, amberAccent.copy(alpha = 0.5f)),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable { masterRange?.let { onSelect(it) } }
                                            .testTag("banner_top_range")
                                    ) {
                                        Column(modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.LocalFireDepartment,
                                                    contentDescription = null,
                                                    tint = amberAccent,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Text(
                                                    text = "HIGHEST RANGE",
                                                    color = amberAccent,
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    letterSpacing = 0.4.sp
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = masterRange?.rangeRaw ?: "--",
                                                color = palette.primaryText,
                                                fontSize = 12.sp,
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val masterCountry = remember(masterRange?.rid) {
                                                masterRange?.rid?.let { CountryDialCodeHelper.detectFromPhoneNumber(it) }
                                            }
                                            Text(
                                                text = "${masterRange?.hits ?: 0} Hits" + (if (formatTimeAgo(masterRange?.lastAt ?: 0L).isNotEmpty()) " • ${formatTimeAgo(masterRange?.lastAt ?: 0L)}" else ""),
                                                color = palette.secondaryText,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1
                                            )
                                        }
                                    }

                                    Surface(
                                        color = Color(0xFF06B6D4).copy(alpha = if (palette.isDark) 0.16f else 0.12f),
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, Color(0xFF06B6D4).copy(alpha = 0.5f)),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable {
                                                val matching = items.firstOrNull { it.rangeRaw == topAppRange } ?: masterRange
                                                matching?.let { onSelect(it) }
                                            }
                                            .testTag("banner_top_app")
                                    ) {
                                        Column(modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Bolt,
                                                    contentDescription = null,
                                                    tint = Color(0xFF06B6D4),
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Text(
                                                    text = "TOP APP",
                                                    color = Color(0xFF06B6D4),
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    letterSpacing = 0.4.sp
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = "$topAppName ($topAppHits OTPs)",
                                                color = palette.primaryText,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "On: $topAppRange" + (if (formatTimeAgo(items.firstOrNull { it.rangeRaw == topAppRange }?.lastAt ?: 0L).isNotEmpty()) " • ${formatTimeAgo(items.firstOrNull { it.rangeRaw == topAppRange }?.lastAt ?: 0L)}" else ""),
                                                color = palette.secondaryText,
                                                fontSize = 10.sp,
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 220.dp, max = 380.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    itemsIndexed(
                                        items,
                                        key = { idx, item -> "${idx}_${item.provider?.id ?: ""}_${item.rid}_${item.rangeRaw}" }
                                    ) { idx, item ->
                                        val isSelected = item.rid.equals(state.selectedRid, ignoreCase = true) ||
                                            item.rid.equals(state.rangeInput.trim(), ignoreCase = true)
                                        RangeEntryCard(
                                            item = item,
                                            isSelected = isSelected,
                                            isMaster = (idx == 0),
                                            showProvider = false,
                                            accentColor = tealAccent,
                                            emeraldAccent = emeraldAccent,
                                            amberAccent = amberAccent,
                                            testTag = "console_item_${item.rid}",
                                            onClick = { onSelect(item) }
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
}



@Composable
private fun RangeLoadingBox(text: String, accent: Color) {
    val palette = LocalRcPalette.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(300.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(palette.dialogCard)
            .border(1.dp, palette.dialogBorder, RoundedCornerShape(16.dp)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(32.dp),
                strokeWidth = 3.dp,
                color = accent
            )
            Text(
                text = text,
                color = palette.secondaryText,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun RangeEmptyBox(
    message: String,
    showClearSearch: Boolean,
    onClearSearch: () -> Unit,
    onRetry: () -> Unit
) {
    val palette = LocalRcPalette.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(300.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(palette.dialogCard)
            .border(1.dp, palette.dialogBorder, RoundedCornerShape(16.dp))
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.SearchOff,
                contentDescription = null,
                tint = palette.secondaryText.copy(alpha = 0.7f),
                modifier = Modifier.size(38.dp)
            )
            Text(
                text = message,
                color = palette.primaryText,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (showClearSearch) {
                    OutlinedButton(onClick = onClearSearch) {
                        Text("Clear Search", fontSize = 12.sp)
                    }
                }
                Button(
                    onClick = onRetry,
                    colors = ButtonDefaults.buttonColors(containerColor = BtnRangeTeal)
                ) {
                    Text("Retry", fontSize = 12.sp, color = Color.White)
                }
            }
        }
    }
}

private data class BadgeStyle(
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val color: Color
)

@Composable
private fun AppTypeBadge(appName: String, modifier: Modifier = Modifier) {
    val style = when (appName) {
        "Lite" -> BadgeStyle("Lite", Icons.Filled.Bolt, Color(0xFF06B6D4))
        "Chrome" -> BadgeStyle("Chrome", Icons.Filled.Language, Color(0xFFF59E0B))
        "Browser" -> BadgeStyle("Browser", Icons.Filled.OpenInBrowser, Color(0xFF10B981))
        "FB Official" -> BadgeStyle("FB Official", Icons.Filled.ThumbUp, Color(0xFF3B82F6))
        "Messenger" -> BadgeStyle("Messenger", Icons.Filled.Forum, Color(0xFFA855F7))
        "Via Browser" -> BadgeStyle("Via Browser", Icons.Filled.Link, Color(0xFFF97316))
        else -> BadgeStyle(appName.ifEmpty { "Facebook" }, Icons.Filled.Public, Color(0xFF3B82F6))
    }
    Surface(
        color = style.color.copy(alpha = 0.16f),
        shape = RoundedCornerShape(7.dp),
        border = BorderStroke(1.dp, style.color.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.5.dp)
        ) {
            Icon(
                imageVector = style.icon,
                contentDescription = style.label,
                tint = style.color,
                modifier = Modifier.size(11.5.dp)
            )
            Text(
                text = style.label,
                color = style.color,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun OtpTypeBadge(otpType: String, modifier: Modifier = Modifier) {
    val isForget = otpType.equals("Forget", ignoreCase = true)
    val color = if (isForget) Color(0xFFF59E0B) else Color(0xFF38BDF8)
    Surface(
        color = color.copy(alpha = 0.16f),
        shape = RoundedCornerShape(7.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Text(
            text = otpType.ifEmpty { "Forget" },
            color = color,
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.5.dp),
            maxLines = 1
        )
    }
}

@Composable
private fun LanguageBadge(language: String, modifier: Modifier = Modifier) {
    val cleanLang = language.ifEmpty { "English" }
    Surface(
        color = Color(0xFF64748B).copy(alpha = 0.14f),
        shape = RoundedCornerShape(7.dp),
        border = BorderStroke(1.dp, Color(0xFF64748B).copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Language,
                contentDescription = null,
                tint = Color(0xFF94A3B8),
                modifier = Modifier.size(10.dp)
            )
            Text(
                text = cleanLang,
                color = Color(0xFFCBD5E1),
                fontSize = 9.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun RangeEntryCard(
    item: TerminalRangeItem,
    isSelected: Boolean,
    isMaster: Boolean = false,
    showProvider: Boolean = true,
    accentColor: Color,
    emeraldAccent: Color,
    amberAccent: Color,
    testTag: String,
    onClick: () -> Unit
) {
    val palette = LocalRcPalette.current
    val countryInfo = remember(item.rid) {
        CountryDialCodeHelper.detectFromPhoneNumber(item.rid)
    }
    val shortIso = countryInfo?.isoCode?.ifEmpty { item.countryCode }
        ?: item.countryCode.trim().uppercase().ifEmpty { "--" }
    val flagEmoji = countryInfo?.flag
        ?: item.countryCode.takeIf { it.isNotBlank() }?.let { CountryDialCodeHelper.flagForIso(it) }
        ?: "🌐"
    val countryFullName = countryInfo?.name
        ?: item.countryCode.takeIf { it.isNotBlank() }?.let { CountryDialCodeHelper.countryNameForIso(it) }
            ?.takeIf { it.isNotBlank() && !it.equals(shortIso, ignoreCase = true) }
        ?: ""

    val cardBg = when {
        isSelected -> if (palette.isDark) Color(0xFF0D2832) else Color(0xFFE6FFFA)
        isMaster -> if (palette.isDark) Color(0xFF2A1C08) else Color(0xFFFEF3C7)
        else -> palette.dialogCard
    }
    val cardBorder = when {
        isSelected -> accentColor
        isMaster -> amberAccent
        else -> palette.dialogBorder
    }

    val providerBadge = when (item.provider) {
        NumberApiProvider.MK_NETWORK -> Triple("MK (RC-)", Color(0xFF8B5CF6), Color(0xFF7C3AED))
        NumberApiProvider.ARZEN_SMS -> Triple("Arzen (RCHUB-)", Color(0xFF3B82F6), Color(0xFF2563EB))
        NumberApiProvider.SL_VIRTUAL -> Triple("SL", Color(0xFF10B981), Color(0xFF059669))
        NumberApiProvider.STEX -> Triple("Stex", Color(0xFF14B8A6), Color(0xFF0D9488))
        null -> null
    }

    val detectedApp = item.appName.ifEmpty {
        com.example.data.SmsClassificationHelper.detectFbApp(item.messagePreview)
    }
    val detectedOtpType = item.otpType.ifEmpty {
        com.example.data.SmsClassificationHelper.detectOtpType(item.messagePreview)
    }


    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(cardBg)
            .border(
                width = if (isSelected || isMaster) 1.5.dp else 1.dp,
                color = cardBorder,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp)
            .testTag(testTag)
    ) {
        if (isMaster) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Star,
                        contentDescription = "Master Range",
                        tint = amberAccent,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "MASTER RANGE #1",
                        color = amberAccent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.5.sp
                    )
                }
                Text(
                    text = "🔥 ${item.hits} Hits (Highest)",
                    color = amberAccent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Country Flag + Short Code Avatar Box
            Column(
                modifier = Modifier
                    .width(48.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(
                        if (isSelected) accentColor.copy(alpha = 0.16f)
                        else if (isMaster) amberAccent.copy(alpha = 0.16f)
                        else palette.dialogBackground
                    )
                    .border(
                        1.dp,
                        if (isSelected) accentColor.copy(alpha = 0.45f)
                        else if (isMaster) amberAccent.copy(alpha = 0.45f)
                        else palette.dialogBorder,
                        RoundedCornerShape(11.dp)
                    )
                    .padding(vertical = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = flagEmoji,
                    fontSize = 17.sp
                )
                Text(
                    text = shortIso,
                    color = if (isSelected) accentColor else if (isMaster) amberAccent else palette.secondaryText,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.5.sp
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = item.rangeRaw,
                        color = palette.primaryText,
                        fontSize = 14.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (shortIso != "--" || countryFullName.isNotEmpty()) {
                        val countryLabel = if (countryFullName.isNotEmpty() && shortIso != "--") {
                            "• $shortIso ($countryFullName)"
                        } else if (countryFullName.isNotEmpty()) {
                            "• $countryFullName"
                        } else {
                            "• $shortIso"
                        }
                        Text(
                            text = countryLabel,
                            color = palette.secondaryText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Badges row: App Logo/Badge, OTP Type (Forget / 5 Digit), Language, Provider, Hits/Time
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    // 1. App Name + Logo
                    AppTypeBadge(appName = detectedApp)

                    // 2. OTP Type Badge: Forget vs 5 Digit
                    OtpTypeBadge(otpType = detectedOtpType)



                    // 4. Provider Badge (MK / Arzen / Stex / SL)
                    if (showProvider && providerBadge != null) {
                        RangeBadge(
                            text = providerBadge.first,
                            textColor = providerBadge.second,
                            bgColor = providerBadge.third.copy(alpha = 0.14f),
                            borderColor = providerBadge.third.copy(alpha = 0.38f)
                        )
                    }

                    // 5. Hits count & time ago
                    val infoParts = mutableListOf<String>()
                    if (item.hits > 0) infoParts.add("${item.hits} hits")
                    val ago = formatTimeAgo(item.lastAt)
                    if (ago.isNotEmpty()) infoParts.add(ago)
                    val metaText = if (infoParts.isNotEmpty()) {
                        infoParts.joinToString(" • ")
                    } else {
                        "RID ${item.rid}"
                    }
                    Text(
                        text = metaText,
                        color = palette.secondaryText,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(
                        if (isSelected) accentColor
                        else palette.dialogBackground
                    )
                    .border(
                        width = 1.4.dp,
                        color = if (isSelected) accentColor else palette.dialogBorder,
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = "Selected",
                        tint = Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun RangeBadge(text: String, textColor: Color, bgColor: Color, borderColor: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bgColor)
            .border(0.8.dp, borderColor, RoundedCornerShape(6.dp))
            .padding(horizontal = 7.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun RcApiKeyDialog(
    currentStexKey: String,
    currentMkKey: String,
    currentSlKey: String,
    currentArzenKey: String,
    currentProvider: NumberApiProvider,
    isAgentLocked: Boolean = false,
    agentName: String = "",
    stexActive: Boolean = true,
    mkActive: Boolean = true,
    slActive: Boolean = true,
    arzenActive: Boolean = true,
    onDismiss: () -> Unit,
    onSaveApiKeys: (String, String, String, String, NumberApiProvider) -> Boolean
) {
    val palette = LocalRcPalette.current
    var stexApiKey by remember { mutableStateOf(currentStexKey) }
    var mkApiKey by remember { mutableStateOf(currentMkKey) }
    var slApiKey by remember { mutableStateOf(currentSlKey) }
    var arzenApiKey by remember { mutableStateOf(currentArzenKey) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (isAgentLocked) "🔒 API Keys (Permanent Lock)" else "🔑 API Providers & Keys",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isAgentLocked) {
                    Surface(
                        color = Color(0xFFF59E0B).copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Ajent: ${agentName.ifBlank { "Assigned" }}",
                                color = Color(0xFFF59E0B),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "এই APK-এর সকল API Key অ্যাডমিন কর্তৃক পার্মানেন্টলি লক করা আছে। এখান থেকে API পরিবর্তন বা ক্লিয়ার করা যাবে না।",
                                color = palette.secondaryText,
                                fontSize = 12.sp,
                                lineHeight = 17.sp
                            )
                        }
                    }

                    val lockedPanels = listOf(
                        Triple("Stex API", currentStexKey.isNotBlank(), stexActive),
                        Triple("MK Network", currentMkKey.isNotBlank(), mkActive),
                        Triple("SL Virtual", currentSlKey.isNotBlank(), slActive),
                        Triple("ArzenSms", currentArzenKey.isNotBlank(), arzenActive)
                    )
                    lockedPanels.forEach { (label, configured, panelOn) ->
                        Surface(
                            color = palette.inputBackground,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, palette.inputBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = label,
                                    color = palette.primaryText,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = when {
                                        !panelOn -> "🔴 Admin OFF"
                                        configured -> "🔒 Locked & Active"
                                        else -> "Not Set"
                                    },
                                    color = when {
                                        !panelOn -> Color(0xFFEF4444)
                                        configured -> Color(0xFF10B981)
                                        else -> palette.secondaryText
                                    },
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = "Manage manual API keys for all 4 panels. Request routing is automatic (RC- for MK Network, RCHUB- for ArzenSms, Stex & SL for direct ranges).",
                        fontSize = 12.sp,
                        color = palette.secondaryText
                    )

                    // Stex API Key
                    OutlinedTextField(
                        value = stexApiKey,
                        onValueChange = { stexApiKey = it },
                        label = { Text("Stex API Key (mauthapi)") },
                        placeholder = { Text("Enter Stex API key") },
                        singleLine = true,
                        trailingIcon = {
                            if (stexApiKey.isNotEmpty()) {
                                IconButton(
                                    onClick = { stexApiKey = "" },
                                    modifier = Modifier.testTag("btn_clear_stex_api_key")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Clear Stex API Key"
                                    )
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_stex_api_key")
                    )

                    // MK Network Key
                    OutlinedTextField(
                        value = mkApiKey,
                        onValueChange = { mkApiKey = it },
                        label = { Text("MK Network Key (mknetwork-key)") },
                        placeholder = { Text("Enter MK Network v3 API key") },
                        singleLine = true,
                        trailingIcon = {
                            if (mkApiKey.isNotEmpty()) {
                                IconButton(
                                    onClick = { mkApiKey = "" },
                                    modifier = Modifier.testTag("btn_clear_mk_api_key")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Clear MK API Key"
                                    )
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_mk_api_key")
                    )

                    // SL Virtual Key
                    OutlinedTextField(
                        value = slApiKey,
                        onValueChange = { slApiKey = it },
                        label = { Text("SL Virtual Key (X-API-KEY)") },
                        placeholder = { Text("Enter SL Virtual Developer API key") },
                        singleLine = true,
                        trailingIcon = {
                            if (slApiKey.isNotEmpty()) {
                                IconButton(
                                    onClick = { slApiKey = "" },
                                    modifier = Modifier.testTag("btn_clear_sl_api_key")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Clear SL API Key"
                                    )
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_sl_api_key")
                    )

                    // ArzenSms Key
                    OutlinedTextField(
                        value = arzenApiKey,
                        onValueChange = { arzenApiKey = it },
                        label = { Text("ArzenSms Key (X-API-Key)") },
                        placeholder = { Text("Enter ArzenSms API key (zx_...)") },
                        singleLine = true,
                        trailingIcon = {
                            if (arzenApiKey.isNotEmpty()) {
                                IconButton(
                                    onClick = { arzenApiKey = "" },
                                    modifier = Modifier.testTag("btn_clear_arzen_api_key")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Clear ArzenSms API Key"
                                    )
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_arzen_api_key")
                    )
                }
            }
        },
        confirmButton = {
            if (!isAgentLocked) {
                Button(
                    onClick = { onSaveApiKeys(stexApiKey, mkApiKey, slApiKey, arzenApiKey, currentProvider) },
                    modifier = Modifier.testTag("btn_save_rc_api_key")
                ) {
                    Text("Save & Apply")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (isAgentLocked) "Close" else "Cancel") }
        }
    )
}

@Composable
private fun SpeedMultiplierDialog(
    currentSpeed: Float,
    agreeProxyEnabled: Boolean = false,
    onToggleAgreeProxy: (Boolean) -> Unit = {},
    notices: List<NoticeItem>,
    noticeError: String,
    onDismiss: () -> Unit,
    onSelect: (Float) -> Unit,
    onRefreshNotices: () -> Unit,
    onOpenAllNotices: () -> Unit
) {
    val options = listOf(
        0.2f to "⚡ 0.2x (Very Slow / Ultra Safe)",
        0.5f to "⚡ 0.5x (Slow)",
        1.0f to "⚡ 1.0x (Normal)",
        1.5f to "⚡ 1.5x (Fast)",
        2.0f to "⚡ 2.0x (Super Fast)",
        3.0f to "⚡ 3.0x (Rocket)"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF0F172A))
                .border(1.2.dp, Color(0xFF1E293B), RoundedCornerShape(18.dp))
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "🛠️ Tools & Speed Settings",
                    color = Color(0xFFF8FAFC),
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF28151E))
                        .border(1.dp, Color(0xFF4C1D24), RoundedCornerShape(10.dp))
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close",
                        tint = Color(0xFFEF4444),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            options.forEach { (value, label) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onSelect(value) }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = currentSpeed == value, onClick = { onSelect(value) })
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = label, color = Color(0xFFE2E8F0), fontSize = 13.sp)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (agreeProxyEnabled) Color(0xFF0A2438) else Color(0xFF111827))
                    .border(
                        1.2.dp,
                        if (agreeProxyEnabled) Color(0xFF0EA5E9) else Color(0xFF334155),
                        RoundedCornerShape(12.dp)
                    )
                    .clickable { onToggleAgreeProxy(!agreeProxyEnabled) }
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .testTag("row_agree_proxy_tools"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.VpnLock,
                    contentDescription = "Agree Proxy",
                    tint = if (agreeProxyEnabled) Color(0xFF38BDF8) else Color(0xFF64748B),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Agree Proxy (I Agree)",
                        color = Color(0xFFF1F5F9),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "ON রাখলে I Agree চাপার সময় Main-এর মতো Proxy কানেক্ট হবে",
                        color = Color(0xFF94A3B8),
                        fontSize = 10.sp,
                        lineHeight = 13.sp
                    )
                }
                Switch(
                    checked = agreeProxyEnabled,
                    onCheckedChange = onToggleAgreeProxy,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = Color(0xFF10B981),
                        uncheckedThumbColor = Color(0xFF94A3B8),
                        uncheckedTrackColor = Color(0xFF1E293B)
                    ),
                    modifier = Modifier.testTag("switch_agree_proxy_tools")
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = Color(0xFF1E293B))
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.Campaign,
                    contentDescription = "Live Notices",
                    tint = Color(0xFFFBBF24),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "📢 Project Notices (${notices.size})",
                    color = Color(0xFFFBBF24),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onRefreshNotices,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier.height(28.dp)
                ) {
                    Text("Refresh", color = Color(0xFF38BDF8), fontSize = 11.5.sp)
                }
                if (notices.isNotEmpty()) {
                    TextButton(
                        onClick = onOpenAllNotices,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier.height(28.dp)
                    ) {
                        Text("Open All", color = Color(0xFF34D399), fontSize = 11.5.sp)
                    }
                }
            }

            if (noticeError.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "⚠️ $noticeError",
                    color = Color(0xFFF87171),
                    fontSize = 11.sp
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            if (notices.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF111827))
                        .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(10.dp))
                        .padding(14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No project notices yet",
                        color = Color(0xFF64748B),
                        fontSize = 12.sp
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 175.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(notices.take(10), key = { it.id }) { notice ->
                        NoticeCardRow(notice = notice)
                    }
                }
            }
        }
    }
}

@Composable
private fun PasswordManagerDialog(
    currentPassword: String,
    isRandomPassword: Boolean,
    usePasswordDate: Boolean,
    passwordDateSuffix: String,
    activeSessionPassword: String,
    onDismiss: () -> Unit,
    onCopyPassword: (String) -> Unit,
    onSave: (pass: String, isRandom: Boolean, useDate: Boolean, dateSuffix: String) -> Unit
) {
    val palette = LocalRcPalette.current
    var pass by remember { mutableStateOf(currentPassword) }
    var isRandom by remember { mutableStateOf(isRandomPassword) }
    var useDate by remember { mutableStateOf(usePasswordDate) }
    var dateText by remember { mutableStateOf(passwordDateSuffix) }
    var randomBase by remember {
        mutableStateOf(PasswordHelper.generateRandomPassword(useDate = false, dateSuffix = ""))
    }
    val todayHint = remember { PasswordHelper.getTodayDateHint() }
    val cleanDate = PasswordHelper.sanitizeDateSuffix(dateText)
    val livePreview = if (isRandom) {
        if (useDate && cleanDate.isNotEmpty()) "$randomBase$cleanDate" else randomBase
    } else {
        pass.trim()
    }
    val currentDisplayPass = if (isRandom) {
        activeSessionPassword.ifBlank { livePreview }
    } else {
        pass.trim()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Key,
                    contentDescription = "Password Manager",
                    tint = BrandCyan
                )
                Text("Password Settings", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = pass,
                    onValueChange = { pass = it },
                    label = {
                        Text(
                            if (isRandom) "Fixed Password (Random OFF হলে ব্যবহার হবে)"
                            else "পাসওয়ার্ড লিখুন"
                        )
                    },
                    placeholder = { Text("উদাঃ MyPass@2026") },
                    singleLine = true,
                    trailingIcon = if (pass.isNotEmpty()) {
                        {
                            IconButton(onClick = { pass = "" }) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Clear password"
                                )
                            }
                        }
                    } else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_permanent_password")
                )

                // Random Pass Toggle Row
                Surface(
                    color = if (isRandom) BrandCyan.copy(alpha = 0.14f) else palette.inputBackground,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (isRandom) BrandCyan.copy(alpha = 0.7f) else palette.inputBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { isRandom = !isRandom }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shuffle,
                            contentDescription = "Random Pass",
                            tint = if (isRandom) BrandCyan else palette.secondaryText,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Random Pass",
                                color = palette.primaryText,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "প্রতিবার আলাদা র‍্যান্ডম পাসওয়ার্ড নিবে",
                                color = palette.secondaryText,
                                fontSize = 11.sp
                            )
                        }
                        Switch(
                            checked = isRandom,
                            onCheckedChange = { isRandom = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = BrandCyan
                            ),
                            modifier = Modifier.testTag("switch_random_password")
                        )
                    }
                }

                // Optional Use Date Toggle Row
                Surface(
                    color = if (useDate) Color(0xFF10B981).copy(alpha = 0.13f) else palette.inputBackground,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (useDate) Color(0xFF10B981).copy(alpha = 0.65f) else palette.inputBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { useDate = !useDate }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DateRange,
                            contentDescription = "Use Date",
                            tint = if (useDate) Color(0xFF10B981) else palette.secondaryText,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Use Date (ঐচ্ছিক)",
                                color = palette.primaryText,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (useDate) {
                                    "Random Pass এর শেষে আপনার Date যোগ হবে"
                                } else {
                                    "চাইলে Date সেট করতে পারেন, না চাইলে নাই"
                                },
                                color = palette.secondaryText,
                                fontSize = 11.sp
                            )
                        }
                        Switch(
                            checked = useDate,
                            onCheckedChange = { useDate = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = Color(0xFF10B981)
                            ),
                            modifier = Modifier.testTag("switch_use_password_date")
                        )
                    }
                }

                if (useDate) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = dateText,
                            onValueChange = { dateText = it },
                            label = { Text("Date লিখুন (শেষে যোগ হবে)") },
                            placeholder = { Text("উদাঃ $todayHint বা 2026") },
                            singleLine = true,
                            trailingIcon = {
                                if (dateText.isNotEmpty()) {
                                    IconButton(onClick = { dateText = "" }) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "Clear date"
                                        )
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_password_date")
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { dateText = todayHint },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Today ($todayHint)", fontSize = 12.sp)
                            }
                            Text(
                                text = if (cleanDate.isEmpty()) "ফাঁকা রাখলে Date যোগ হবে না"
                                else "শেষে বসবে: $cleanDate",
                                fontSize = 11.sp,
                                color = palette.secondaryText
                            )
                        }
                    }
                }

                // Live Preview + Copy Bar
                Surface(
                    color = palette.inputBackground,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, palette.inputBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isRandom) "Sample Random Pass" else "Current Password",
                                fontSize = 10.5.sp,
                                color = palette.secondaryText
                            )
                            Text(
                                text = livePreview.ifBlank { "Set password or enable Random Pass" },
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                color = if (livePreview.isNotBlank()) BrandCyan else palette.secondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isRandom) {
                            IconButton(
                                onClick = {
                                    randomBase = PasswordHelper.generateRandomPassword(
                                        useDate = false,
                                        dateSuffix = ""
                                    )
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = "New sample password",
                                    tint = BrandCyan
                                )
                            }
                        }
                        IconButton(
                            onClick = { onCopyPassword(currentDisplayPass) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ContentCopy,
                                contentDescription = "Copy password",
                                tint = palette.primaryText
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(pass, isRandom, useDate, dateText) },
                modifier = Modifier.testTag("btn_save_password")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun NamesManagerDialog(
    currentNames: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
    onClear: () -> Unit
) {
    var text by remember { mutableStateOf(currentNames) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Custom Names Manager", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "ℹ️ ফরম্যাট: Firstname|Lastname|Gender (যেমন: David|Smith|male বা Mary|Miller|female)\nফাঁকা রাখলে ডিফল্ট নাম ব্যবহার হবে।",
                    fontSize = 11.5.sp,
                    color = Color(0xFF38BDF8)
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = { Text("Firstname|Lastname|Gender\n(প্রতি লাইনে একটি করে নাম লিখুন)") },
                    minLines = 6,
                    maxLines = 9,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(text) }) { Text("Save Names") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onClear) { Text("Use Default") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

@Composable
private fun MailModDialog(
    currentMailList: String,
    currentDongVanKey: String,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var mails by remember { mutableStateOf(currentMailList) }
    var apiKey by remember { mutableStateOf(currentDongVanKey) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Set Mail Mod (DongVan)", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = mails,
                    onValueChange = { mails = it },
                    label = { Text("email|password|refresh_token|client_id") },
                    minLines = 6,
                    maxLines = 9,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text("DongVan API Key (Optional if refresh_token given)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(mails, apiKey) }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun TwoFaSavePromptDialog(
    mode: Int,
    defaultSecret: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var secret by remember { mutableStateOf(defaultSecret) }
    val title = when (mode) {
        2 -> "Save uid+pass+2fa"
        4 -> "Save uid+pass+cookie+2fa"
        5 -> "Save uid+pass+2fa+cookie"
        else -> "Save uid+pass+2fa+mail"
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = secret,
                onValueChange = { secret = it },
                label = { Text("Enter 2FA Secret Key...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(onClick = { onSave(secret) }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun SheetPreviewDialog(
    sheetData: String,
    uidCheckStatuses: Map<String, String> = emptyMap(),
    isUidChecking: Boolean = false,
    uidCheckStatusText: String = "",
    onDismiss: () -> Unit,
    onDownloadCsv: () -> Unit,
    onCopyAll: () -> Unit,
    onCheck: () -> Unit = {},
    onClear: () -> Unit
) {
    val context = LocalContext.current
    var showConfirmClear by remember { mutableStateOf(false) }
    val rows = remember(sheetData) {
        if (sheetData.isEmpty()) emptyList()
        else sheetData.trim().split("\n").filter { it.isNotEmpty() }
    }
    val uidRegex = remember { Regex("\\d{4,25}") }
    val (liveCount, deadCount) = remember(rows, uidCheckStatuses) {
        var live = 0
        var dead = 0
        rows.forEach { row ->
            val rawUid = row.split(",").firstOrNull()?.trim()?.replace("\"", "").orEmpty()
            val cleanUid = uidRegex.find(rawUid)?.value ?: rawUid
            when (uidCheckStatuses[cleanUid] ?: uidCheckStatuses[rawUid]) {
                "LIVE" -> live++
                "DEAD" -> dead++
            }
        }
        live to dead
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF0F172A))
                .border(1.2.dp, Color(0xFF1E293B), RoundedCornerShape(18.dp))
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "📋 Saved Accounts Sheet",
                        color = Color(0xFFF8FAFC),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Total Accounts: ${rows.size} Pcs",
                        color = Color(0xFF38BDF8),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (liveCount > 0 || deadCount > 0) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "✅ $liveCount Live   •   ❌ $deadCount Dead",
                            color = Color(0xFFCBD5E1),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (isUidChecking) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(12.dp),
                                strokeWidth = 1.8.dp,
                                color = Color(0xFF38BDF8)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = uidCheckStatusText.ifBlank { "Checking Live UIDs..." },
                                color = Color(0xFF38BDF8),
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF28151E))
                        .border(1.dp, Color(0xFF4C1D24), RoundedCornerShape(10.dp))
                        .clickable(onClick = onDismiss)
                        .testTag("btn_sheet_preview_close"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close",
                        tint = Color(0xFFEF4444),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Button(
                    onClick = onDownloadCsv,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
                    contentPadding = PaddingValues(horizontal = 4.dp),
                    modifier = Modifier
                        .weight(0.95f)
                        .height(40.dp)
                        .testTag("btn_sheet_preview_csv")
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("CSV", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
                Button(
                    onClick = onCopyAll,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB)),
                    contentPadding = PaddingValues(horizontal = 4.dp),
                    modifier = Modifier
                        .weight(1.1f)
                        .height(40.dp)
                        .testTag("btn_sheet_preview_copy_all")
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("Copy", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
                Button(
                    onClick = onCheck,
                    enabled = rows.isNotEmpty() && !isUidChecking,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                    contentPadding = PaddingValues(horizontal = 4.dp),
                    modifier = Modifier
                        .weight(1.05f)
                        .height(40.dp)
                        .testTag("btn_sheet_preview_check")
                ) {
                    if (isUidChecking) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(13.dp),
                            strokeWidth = 1.8.dp,
                            color = Color.White
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Checking", fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    } else {
                        Icon(Icons.Filled.Check, contentDescription = "Check Live UID", modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("Check", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }
                }
                Button(
                    onClick = { showConfirmClear = true },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                    contentPadding = PaddingValues(horizontal = 4.dp),
                    modifier = Modifier
                        .weight(0.95f)
                        .height(40.dp)
                        .testTag("btn_sheet_preview_clear")
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("Clear", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
            }

            if (showConfirmClear) {
                ConfirmClearSheetDialog(
                    rowCount = rows.size,
                    onDismiss = { showConfirmClear = false },
                    onConfirm = {
                        showConfirmClear = false
                        onClear()
                        onDismiss()
                    }
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (rows.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text("📂", fontSize = 34.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "কোনো অ্যাকাউন্ট শিটে সেভ করা নেই!\nSAVE বাটনে চাপ দিলে এখানে যুক্ত হবে।",
                        color = Color(0xFF64748B),
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(rows) { index, row ->
                        val cols = row.split(",")
                        val uidRaw = cols.getOrNull(0)?.trim()?.replace("\"", "") ?: ""
                        val cleanUid = uidRegex.find(uidRaw)?.value ?: uidRaw
                        val pass = cols.getOrNull(1)?.trim()?.replace("\"", "") ?: ""
                        val uidStatus = uidCheckStatuses[cleanUid] ?: uidCheckStatuses[uidRaw]
                        val statusBadge = when (uidStatus) {
                            "LIVE" -> "✅"
                            "DEAD" -> "❌"
                            else -> ""
                        }
                        val cardBorderColor = when (uidStatus) {
                            "LIVE" -> Color(0xFF10B981)
                            "DEAD" -> Color(0xFFEF4444)
                            else -> Color(0xFF334155)
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF1E293B))
                                .border(1.dp, cardBorderColor, RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "#${index + 1}",
                                    color = Color(0xFF38BDF8),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(0xFF0F172A))
                                        .border(1.dp, Color(0xFF1E3A5F), RoundedCornerShape(6.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (statusBadge.isNotEmpty()) "UID: $cleanUid $statusBadge" else "UID: $cleanUid",
                                    color = when (uidStatus) {
                                        "LIVE" -> Color(0xFF6EE7B7)
                                        "DEAD" -> Color(0xFFFCA5A5)
                                        else -> Color(0xFFF1F5F9)
                                    },
                                    fontSize = 13.sp,
                                    fontFamily = FontFamily.Monospace,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                SmallCopyPill(
                                    text = "Copy",
                                    color = Color(0xFF38BDF8),
                                    bg = Color(0xFF0C243B),
                                    border = Color(0xFF1D4ED8),
                                    onClick = { copyToClipboard(context, "UID", cleanUid) }
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Pass: $pass",
                                    color = Color(0xFF94A3B8),
                                    fontSize = 12.sp,
                                    fontFamily = FontFamily.Monospace,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                SmallCopyPill(
                                    text = "Copy",
                                    color = Color(0xFF34D399),
                                    bg = Color(0xFF063023),
                                    border = Color(0xFF047857),
                                    onClick = { copyToClipboard(context, "PASS", pass) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OtpHistoryDialog(
    records: List<OtpRecord>,
    onDismiss: () -> Unit,
    onClearHistory: () -> Unit
) {
    val context = LocalContext.current
    val fmt = remember { SimpleDateFormat("hh:mm a, dd MMM", Locale.getDefault()) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF0F172A))
                .border(1.2.dp, Color(0xFF1E293B), RoundedCornerShape(18.dp))
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "📜 OTP History",
                        color = Color(0xFFF8FAFC),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${records.size} Records Saved",
                        color = Color(0xFFA78BFA),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (records.isNotEmpty()) {
                    OutlinedButton(
                        onClick = onClearHistory,
                        border = BorderStroke(1.dp, Color(0xFFEF4444)),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Text("Clear", color = Color(0xFFF87171), fontSize = 11.sp)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF28151E))
                        .border(1.dp, Color(0xFF4C1D24), RoundedCornerShape(10.dp))
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close",
                        tint = Color(0xFFEF4444),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (records.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text("📭", fontSize = 32.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "No OTP records yet.\nAllocated numbers and received OTPs appear here.",
                        color = Color(0xFF64748B),
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(records, key = { "${it.number}_${it.timestamp}" }) { rec ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF1E293B))
                                .border(1.dp, Color(0xFF334155), RoundedCornerShape(12.dp))
                                .padding(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "+${rec.number}",
                                    color = Color(0xFFF8FAFC),
                                    fontSize = 13.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                if (rec.otp.isNotEmpty()) {
                                    SmallCopyPill(
                                        text = "OTP: ${rec.otp}",
                                        color = Color(0xFF34D399),
                                        bg = Color(0xFF063023),
                                        border = Color(0xFF047857),
                                        onClick = { copyToClipboard(context, "OTP", rec.otp) }
                                    )
                                } else {
                                    SmallCopyPill(
                                        text = "Copy Num",
                                        color = Color(0xFF38BDF8),
                                        bg = Color(0xFF0C243B),
                                        border = Color(0xFF1D4ED8),
                                        onClick = { copyToClipboard(context, "Number", rec.number) }
                                    )
                                }
                            }
                            if (rec.message.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = rec.message,
                                    color = Color(0xFF94A3B8),
                                    fontSize = 11.5.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Range: ${rec.rid}  •  ${fmt.format(Date(rec.timestamp))}",
                                color = Color(0xFF64748B),
                                fontSize = 10.5.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallCopyPill(
    text: String,
    color: Color,
    bg: Color,
    border: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(6.dp),
        color = bg,
        border = BorderStroke(1.dp, border)
    ) {
        Text(
            text = text,
            color = color,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

private fun formatTimeAgo(lastAt: Long): String {
    if (lastAt <= 0L) return ""
    val diffSec = ((System.currentTimeMillis() - lastAt) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60L -> "${diffSec}s ago"
        diffSec < 3600L -> "${diffSec / 60L}m ago"
        else -> "${diffSec / 3600L}h ago"
    }
}

@Composable
private fun LanguagePickerDialog(
    currentLocale: String,
    onDismiss: () -> Unit,
    onSelectLanguage: (FbLanguageOption) -> Unit
) {
    var search by remember { mutableStateOf("") }
    val filtered = remember(search) {
        val q = search.trim().lowercase()
        if (q.isEmpty()) FacebookLanguages.all
        else FacebookLanguages.all.filter {
            it.englishName.lowercase().contains(q) ||
                it.nativeName.lowercase().contains(q) ||
                it.locale.lowercase().contains(q)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF0B1120))
                .border(1.2.dp, Color(0xFF1E293B), RoundedCornerShape(18.dp))
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "🌐 Facebook Languages",
                        color = Color(0xFFF8FAFC),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${FacebookLanguages.all.size} supported locales • Auto adapts to selection",
                        color = Color(0xFF10B981),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF28151E))
                        .border(1.dp, Color(0xFF4C1D24), RoundedCornerShape(10.dp))
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close",
                        tint = Color(0xFFEF4444),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("🔍 Search language (e.g. Bangla, English, Arabic, Indo)...", color = Color(0xFF64748B), fontSize = 12.5.sp) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color(0xFFF1F5F9),
                    unfocusedTextColor = Color(0xFFF1F5F9),
                    focusedContainerColor = Color(0xFF111827),
                    unfocusedContainerColor = Color(0xFF111827),
                    focusedBorderColor = Color(0xFF10B981),
                    unfocusedBorderColor = Color(0xFF283548)
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("search_fb_language")
            )

            Spacer(modifier = Modifier.height(10.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(360.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                items(filtered, key = { it.locale }) { item ->
                    val isSelected = item.locale.equals(currentLocale, ignoreCase = true)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSelected) Color(0xFF063729) else Color(0xFF111827))
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) Color(0xFF10B981) else Color(0xFF1E293B),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { onSelectLanguage(item) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.nativeName,
                                color = Color(0xFFF8FAFC),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${item.englishName}  •  ${item.locale}",
                                color = Color(0xFF94A3B8),
                                fontSize = 11.5.sp
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) Color(0xFF10B981) else Color(0xFF0B1120))
                                .border(
                                    width = 1.2.dp,
                                    color = if (isSelected) Color(0xFF34D399) else Color(0xFF334155),
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = "Selected",
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConfirmClearSheetDialog(
    rowCount: Int,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val palette = LocalRcPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.dialogBackground,
        title = {
            Text(
                text = "⚠️ Sheet Clear Confirm?",
                color = palette.primaryText,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
        },
        text = {
            Text(
                text = if (rowCount > 0) {
                    "আপনি কি নিশ্চিত যে শিট থেকে সব ($rowCount টি) সেভ করা অ্যাকাউন্ট ক্লিয়ার করতে চান? ক্লিয়ার করলে আর ফিরে পাওয়া যাবে না।"
                } else {
                    "আপনি কি নিশ্চিত যে Excel Sheet ক্লিয়ার করতে চান?"
                },
                color = palette.secondaryText,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_confirm_clear_sheet")
            ) {
                Text("হ্যাঁ, ক্লিয়ার করুন", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_cancel_clear_sheet")
            ) {
                Text("না, বাতিল করুন", color = palette.secondaryText)
            }
        }
    )
}

@Composable
private fun AutoPpPickerDialog(
    state: MainUiState,
    onDismiss: () -> Unit,
    onSelectCategory: (PpCategory) -> Unit,
    onToggleCustomMode: (Boolean) -> Unit,
    onPickCustomFolder: () -> Unit,
    onUseCustomPp: () -> Unit
) {
    val context = LocalContext.current
    var shuffleVersion by remember { mutableIntStateOf(0) }
    var isSyncingCloud by remember { mutableStateOf(true) }
    var customPreviewBitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }

    LaunchedEffect(state.autoPpCompletedSeq) {
        isSyncingCloud = true
        withContext(Dispatchers.IO) {
            ProfilePhotoBank.syncAllCategoriesFromCloud(context)
        }
        isSyncingCloud = false
        shuffleVersion++
    }

    LaunchedEffect(state.customPpPreviewUri, state.isCustomPpMode, state.autoPpCompletedSeq) {
        customPreviewBitmap = if (state.customPpPreviewUri.isNotEmpty()) {
            withContext(Dispatchers.IO) {
                CustomPpFolderManager.loadPreviewBitmap(context, state.customPpPreviewUri, maxSize = 180)
            }
        } else null
    }

    val currentIndices = remember(shuffleVersion, state.autoPpCompletedSeq, state.autoPpPhotoIndex, state.isAutoPpTabOpen) {
        mapOf(
            PpCategory.MALE to ProfilePhotoBank.currentIndex(context, PpCategory.MALE),
            PpCategory.FEMALE to ProfilePhotoBank.currentIndex(context, PpCategory.FEMALE),
            PpCategory.NATURE to ProfilePhotoBank.currentIndex(context, PpCategory.NATURE)
        )
    }
    val remainingCounts = remember(shuffleVersion, state.autoPpCompletedSeq, state.autoPpPhotoIndex, state.isAutoPpTabOpen) {
        mapOf(
            PpCategory.MALE to ProfilePhotoBank.getRemainingCount(context, PpCategory.MALE),
            PpCategory.FEMALE to ProfilePhotoBank.getRemainingCount(context, PpCategory.FEMALE),
            PpCategory.NATURE to ProfilePhotoBank.getRemainingCount(context, PpCategory.NATURE)
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF0B1120))
                .border(1.2.dp, Color(0xFF1E293B), RoundedCornerShape(18.dp))
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "📸 Auto PP • Photo Source",
                        color = Color(0xFFF8FAFC),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (state.isCustomPpMode) {
                            "Custom Folder Mode • Rotates Every Pic"
                        } else if (isSyncingCloud) {
                            "Syncing global pool..."
                        } else {
                            "Auto Mode • 40,000 Unique Photos"
                        },
                        color = Color(0xFFFB923C),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (!state.isCustomPpMode) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF172554))
                            .border(1.dp, Color(0xFF2563EB), RoundedCornerShape(10.dp))
                            .clickable {
                                ProfilePhotoBank.randomizeAllIndices(context)
                                shuffleVersion++
                            }
                            .testTag("btn_shuffle_auto_pp"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shuffle,
                            contentDescription = "Shuffle Preview Photos",
                            tint = Color(0xFF60A5FA),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF28151E))
                        .border(1.dp, Color(0xFF4C1D24), RoundedCornerShape(10.dp))
                        .clickable(onClick = onDismiss)
                        .testTag("btn_close_auto_pp"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close",
                        tint = Color(0xFFEF4444),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Auto <-> Custom Switch Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF111827))
                    .border(
                        1.dp,
                        if (state.isCustomPpMode) Color(0xFFEA580C) else Color(0xFF334155),
                        RoundedCornerShape(12.dp)
                    )
                    .clickable { onToggleCustomMode(!state.isCustomPpMode) }
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .testTag("dialog_custom_pp_switch_row"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (state.isCustomPpMode) "Mode: Custom Folder (ON)" else "Mode: Auto 40k Packs",
                        color = Color(0xFFF8FAFC),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Switch between Built-in Auto & Your Folder",
                        color = Color(0xFF94A3B8),
                        fontSize = 10.5.sp
                    )
                }
                Switch(
                    checked = state.isCustomPpMode,
                    onCheckedChange = onToggleCustomMode,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = Color(0xFFEA580C),
                        uncheckedThumbColor = Color(0xFF94A3B8),
                        uncheckedTrackColor = Color(0xFF1E293B)
                    ),
                    modifier = Modifier.testTag("dialog_custom_pp_switch")
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (state.isCustomPpMode) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF111827))
                        .border(1.2.dp, Color(0xFFFB923C).copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val bmp = customPreviewBitmap
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Next Custom PP Preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(1.2.dp, Color(0xFFFB923C), RoundedCornerShape(12.dp))
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFF1E293B))
                                    .border(1.2.dp, Color(0xFF475569), RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.FolderOpen,
                                    contentDescription = "Folder",
                                    tint = Color(0xFFFB923C),
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (state.customPpFolderName.isNotEmpty()) {
                                    "📁 ${state.customPpFolderName}"
                                } else {
                                    "📁 No Folder Selected"
                                },
                                color = Color(0xFFF8FAFC),
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (state.customPpCount > 0) {
                                    "${state.customPpCount} Photos • Next #${state.customPpNextIndex + 1} (Cycles All)"
                                } else {
                                    "Choose a folder containing photos"
                                },
                                color = Color(0xFF38BDF8),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onPickCustomFolder,
                            border = BorderStroke(1.dp, Color(0xFF38BDF8)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_dialog_pick_custom_folder")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FolderOpen,
                                contentDescription = null,
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (state.customPpCount > 0) "Change Folder" else "Choose Folder",
                                color = Color(0xFF38BDF8),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (state.customPpCount > 0) {
                            Button(
                                onClick = onUseCustomPp,
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEA580C)),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1.1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_dialog_use_custom_pp")
                            ) {
                                Text(
                                    text = "AUTO UPLOAD",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            } else {
                PpCategory.entries.forEach { category ->
                    val idx = currentIndices[category] ?: 0
                    val remaining = remainingCounts[category] ?: category.totalCount
                    val previewBitmap by produceState(
                        initialValue = ProfilePhotoBank.renderThumbnailBitmap(context, category, idx, targetSize = 180),
                        category, idx, shuffleVersion
                    ) {
                        value = ProfilePhotoBank.loadThumbnailBitmap(context, category, idx, targetSize = 180)
                    }
                    val accentColor = when (category) {
                        PpCategory.MALE -> Color(0xFF38BDF8)
                        PpCategory.FEMALE -> Color(0xFFF472B6)
                        PpCategory.NATURE -> Color(0xFF34D399)
                    }
                    val badgeText = when (category) {
                        PpCategory.MALE -> "👨 Male Portraits"
                        PpCategory.FEMALE -> "👩 Female Portraits"
                        PpCategory.NATURE -> "🌿 Nature Landscapes"
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 5.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF111827))
                            .border(1.2.dp, accentColor.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                            .clickable(enabled = remaining > 0) { onSelectCategory(category) }
                            .padding(10.dp)
                            .testTag("auto_pp_option_${category.name.lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            bitmap = previewBitmap.asImageBitmap(),
                            contentDescription = "${category.label} preview photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(58.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, accentColor, RoundedCornerShape(12.dp))
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = badgeText,
                                color = Color(0xFFF8FAFC),
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "$remaining / ${category.totalCount} Left • Next #${idx + 1}",
                                color = accentColor,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Unique look • Auto removes after 1 use",
                                color = Color(0xFF94A3B8),
                                fontSize = 10.5.sp
                            )
                        }
                        Surface(
                            color = accentColor.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = if (remaining > 0) "AUTO" else "USED",
                                color = accentColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NoticeCenterDialog(
    notices: List<NoticeItem>,
    noticeError: String,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF0B1120))
                .border(1.2.dp, Color(0xFF1E293B), RoundedCornerShape(18.dp))
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.Notifications,
                    contentDescription = "Notices",
                    tint = Color(0xFFFBBF24),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "📢 Project Notices",
                        color = Color(0xFFF8FAFC),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (noticeError.isNotEmpty()) "⚠️ $noticeError" else "${notices.size} Notices Received",
                        color = if (noticeError.isNotEmpty()) Color(0xFFF87171) else Color(0xFF34D399),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF132238))
                        .border(1.dp, Color(0xFF1E3A5F), RoundedCornerShape(10.dp))
                        .clickable(onClick = onRefresh)
                        .testTag("btn_refresh_notices"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Refresh Notices",
                        tint = Color(0xFF38BDF8),
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF28151E))
                        .border(1.dp, Color(0xFF4C1D24), RoundedCornerShape(10.dp))
                        .clickable(onClick = onDismiss)
                        .testTag("btn_close_notices"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close",
                        tint = Color(0xFFEF4444),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (notices.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text("🔔", fontSize = 34.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "এখনো কোনো নোটিস আসেনি।\nপ্রজেক্ট থেকে নতুন নোটিস এলে সাথে সাথে এখানে দেখা যাবে।",
                        color = Color(0xFF64748B),
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 400.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(notices, key = { it.id }) { notice ->
                        NoticeCardRow(notice = notice)
                    }
                }
            }
        }
    }
}

@Composable
private fun StartupNoticePopupDialog(
    notice: NoticeItem,
    onDismiss: () -> Unit,
    onViewAll: () -> Unit
) {
    val context = LocalContext.current
    val timeText = remember(notice.timeSec) { formatNoticeTime(notice.timeSec) }
    val typeBadge = remember(notice.type) { noticeTypeLabel(notice.type) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF0F172A))
                .border(1.5.dp, Color(0xFFF59E0B), RoundedCornerShape(18.dp))
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF451A03))
                        .border(1.dp, Color(0xFFF59E0B), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Campaign,
                        contentDescription = "Important Notice",
                        tint = Color(0xFFFBBF24),
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "📢 New Notice #${notice.id}",
                        color = Color(0xFFF8FAFC),
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "$typeBadge • $timeText",
                        color = Color(0xFFFBBF24),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF28151E))
                        .border(1.dp, Color(0xFFEF4444), RoundedCornerShape(10.dp))
                        .clickable(onClick = onDismiss)
                        .testTag("btn_close_startup_notice"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close Notice Popup",
                        tint = Color(0xFFF87171),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF1E293B))
                    .border(1.dp, Color(0xFF334155), RoundedCornerShape(12.dp))
                    .padding(14.dp)
            ) {
                Text(
                    text = notice.text,
                    color = Color(0xFFF1F5F9),
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { copyToClipboard(context, "Notice", notice.text) },
                    border = BorderStroke(1.dp, Color(0xFF38BDF8)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(40.dp)
                ) {
                    Text("Copy", color = Color(0xFF38BDF8), fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onViewAll,
                    border = BorderStroke(1.dp, Color(0xFFF59E0B)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(40.dp)
                ) {
                    Text("All Notices", color = Color(0xFFFBBF24), fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(40.dp)
                ) {
                    Text("Close", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun NoticeCardRow(notice: NoticeItem) {
    val context = LocalContext.current
    val formattedTime = remember(notice.timeSec) { formatNoticeTime(notice.timeSec) }
    val typeBadge = remember(notice.type) { noticeTypeLabel(notice.type) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF111827))
            .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(12.dp))
            .padding(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RangeBadge(
                text = "#${notice.id}",
                textColor = Color(0xFF38BDF8),
                bgColor = Color(0xFF0C243B),
                borderColor = Color(0xFF1D4ED8)
            )
            Spacer(modifier = Modifier.width(6.dp))
            RangeBadge(
                text = typeBadge,
                textColor = Color(0xFFFBBF24),
                bgColor = Color(0xFF3B2408),
                borderColor = Color(0xFF92400E)
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = formattedTime,
                color = Color(0xFF64748B),
                fontSize = 10.sp
            )
            Spacer(modifier = Modifier.width(6.dp))
            SmallCopyPill(
                text = "Copy",
                color = Color(0xFF34D399),
                bg = Color(0xFF063023),
                border = Color(0xFF047857),
                onClick = { copyToClipboard(context, "Notice", notice.text) }
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = notice.text,
            color = Color(0xFFE2E8F0),
            fontSize = 12.5.sp,
            lineHeight = 18.sp
        )
    }
}

private fun noticeTypeLabel(type: String): String {
    return when (type.lowercase()) {
        "photo" -> "🖼️ PHOTO"
        "video" -> "🎬 VIDEO"
        "document" -> "📄 DOC"
        "animation" -> "🎞️ GIF"
        "audio" -> "🎵 AUDIO"
        "voice" -> "🎤 VOICE"
        "sticker" -> "🎭 STICKER"
        else -> "📝 TEXT"
    }
}

private fun formatNoticeTime(timeSec: Long): String {
    if (timeSec <= 0L) return ""
    val ms = if (timeSec < 10_000_000_000L) timeSec * 1000L else timeSec
    return try {
        SimpleDateFormat("hh:mm a, dd MMM", Locale.getDefault()).format(Date(ms))
    } catch (_: Exception) {
        ""
    }
}

@Composable
private fun UserAgentPickerDialog(
    currentUserAgent: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    val palette = LocalRcPalette.current
    var customUa by remember { mutableStateOf(currentUserAgent) }
    val presets = listOf(
        "Default System UA" to "",
        "Android Chrome 124 (Pixel 8)" to "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36",
        "Samsung Galaxy S24 Browser" to "Mozilla/5.0 (Linux; Android 14; SM-S928B) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/123.0.0.0 Mobile Safari/537.36",
        "iPhone 15 Pro (iOS Safari)" to "Mozilla/5.0 (iPhone; CPU iPhone OS 17_4 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.4 Mobile/15E148 Safari/604.1",
        "Windows 11 Desktop Chrome" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.dialogBackground,
        title = {
            Text(
                text = "🌐 User-Agent সিস্টেম",
                color = palette.primaryText,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "নিচে থেকে একটি User-Agent বেছে নিন অথবা কাস্টম লিখুন:",
                    color = palette.secondaryText,
                    fontSize = 12.sp
                )
                presets.forEach { (label, uaValue) ->
                    val isSelected = customUa == uaValue
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) Color(0xFF0E7490) else palette.dialogCard)
                            .border(
                                1.dp,
                                if (isSelected) Color(0xFF38BDF8) else palette.dialogBorder,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable { customUa = uaValue }
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = label,
                            color = if (isSelected) Color.White else palette.primaryText,
                            fontSize = 12.5.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = customUa,
                    onValueChange = { customUa = it },
                    label = { Text("Custom User-Agent", fontSize = 11.sp) },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 3,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = palette.primaryText,
                        unfocusedTextColor = palette.primaryText,
                        focusedBorderColor = palette.accentCyan,
                        unfocusedBorderColor = palette.inputBorder
                    )
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(customUa) },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7))
            ) {
                Text("Apply", color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = palette.secondaryText)
            }
        }
    )
}

@Composable
private fun LoginCookieDialog(
    onDismiss: () -> Unit,
    onLogin: (String) -> Unit
) {
    val context = LocalContext.current
    val palette = LocalRcPalette.current
    var cookieInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.dialogBackground,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Key,
                    contentDescription = "Login Cookie",
                    tint = Btn2FaPurple,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Login CC (Cookie Login)",
                    color = palette.primaryText,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Facebook কুকি (c_user, xs ইত্যাদি) নিচের বক্সে পেস্ট করুন:",
                    color = palette.secondaryText,
                    fontSize = 12.sp
                )
                OutlinedTextField(
                    value = cookieInput,
                    onValueChange = { cookieInput = it },
                    label = { Text("Paste Cookie Here", fontSize = 11.sp) },
                    placeholder = {
                        Text(
                            text = "c_user=1000...; xs=...; datr=...",
                            fontSize = 11.sp,
                            color = palette.secondaryText.copy(alpha = 0.6f)
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(135.dp)
                        .testTag("input_login_cookie"),
                    maxLines = 6,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = palette.primaryText,
                        unfocusedTextColor = palette.primaryText,
                        focusedBorderColor = Btn2FaPurple,
                        unfocusedBorderColor = palette.inputBorder
                    )
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            val clip = if (cm?.hasPrimaryClip() == true) {
                                cm.primaryClip?.getItemAt(0)?.text?.toString() ?: ""
                            } else ""
                            if (clip.isNotBlank()) {
                                cookieInput = clip.trim()
                            }
                        },
                        border = BorderStroke(1.dp, palette.inputBorder),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_paste_cookie")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentPaste,
                            contentDescription = "Paste Cookie",
                            tint = palette.accentCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Paste", color = palette.primaryText, fontSize = 12.sp)
                    }

                    if (cookieInput.isNotEmpty()) {
                        TextButton(
                            onClick = { cookieInput = "" },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("btn_clear_cookie_input")
                        ) {
                            Text("Clear", color = palette.secondaryText, fontSize = 12.sp)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onLogin(cookieInput) },
                colors = ButtonDefaults.buttonColors(containerColor = Btn2FaPurple),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_confirm_login_cookie")
            ) {
                Text("Login", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_cancel_login_cookie")
            ) {
                Text("Cancel", color = palette.secondaryText)
            }
        }
    )
}

@Composable
private fun ProxySettingsDialog(
    proxyState: ProxyRuntimeState,
    onDismiss: () -> Unit,
    onConnect: (ProxyProfile) -> Unit,
    onDisconnect: () -> Unit,
    onSaveProfile: (ProxyProfile) -> Unit,
    onSaveBatch: (List<ProxyProfile>) -> Unit = {},
    onDeleteProfile: (String) -> Unit,
    onTest: (ProxyProfile, (ProxyTestResult) -> Unit) -> Unit,
    onToggleAutoCountry: (Boolean) -> Unit,
    onToggleAutoConnect: (Boolean) -> Unit,
    onToggleCheckProxy: (Boolean) -> Unit,
    onToggleAgreeProxy: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val current = proxyState.activeProfile
    var profileId by remember(current.id) { mutableStateOf(current.id) }
    var profileName by remember(current.id) { mutableStateOf(current.name) }
    var countryCodeText by remember(current.id) { mutableStateOf(current.countryCode) }
    var protocol by remember(current.id) { mutableStateOf(current.protocol) }
    var host by remember(current.id) { mutableStateOf(current.host) }
    var portText by remember(current.id) { mutableStateOf(if (current.port > 0) current.port.toString() else "") }
    var username by remember(current.id) { mutableStateOf(current.username) }
    var password by remember(current.id) { mutableStateOf(current.password) }
    var bypassRcApi by remember(current.id) { mutableStateOf(current.bypassRcApi) }
    var showPassword by remember { mutableStateOf(false) }
    var showCountryPicker by remember { mutableStateOf(false) }
    var countrySearchQuery by remember { mutableStateOf("") }
    var quickPasteNotice by remember { mutableStateOf("") }
    var lastTestResult by remember { mutableStateOf<ProxyTestResult?>(null) }

    fun buildEditedProfile(): ProxyProfile {
        val port = portText.trim().toIntOrNull()?.coerceIn(1, 65535) ?: protocol.defaultPort
        return ProxyProfile(
            id = profileId.ifBlank { java.util.UUID.randomUUID().toString() },
            name = profileName.trim(),
            protocol = protocol,
            host = host.trim(),
            port = port,
            username = username.trim(),
            password = password.trim(),
            bypassRcApi = bypassRcApi,
            countryCode = countryCodeText.trim().uppercase(Locale.US).take(2)
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF0B1120))
                .border(
                    width = 1.4.dp,
                    color = if (proxyState.isConnected) Color(0xFF10B981) else Color(0xFF1E293B),
                    shape = RoundedCornerShape(18.dp)
                )
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            // Top Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(
                            if (proxyState.isConnected) Color(0xFF064E3B) else Color(0xFF0F2537)
                        )
                        .border(
                            1.dp,
                            if (proxyState.isConnected) Color(0xFF10B981) else Color(0xFF38BDF8),
                            RoundedCornerShape(9.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.VpnLock,
                        contentDescription = "In-App Proxy",
                        tint = if (proxyState.isConnected) Color(0xFF34D399) else Color(0xFF38BDF8),
                        modifier = Modifier.size(17.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "App Proxy Tunnel",
                            color = Color(0xFFF8FAFC),
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            color = if (proxyState.isConnected) Color(0xFF10B981) else Color(0xFF334155),
                            shape = RoundedCornerShape(5.dp)
                        ) {
                            Text(
                                text = if (proxyState.isConnected) "ACTIVE" else "OFFLINE",
                                color = Color.White,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
                            )
                        }
                    }
                    Text(
                        text = "Auto protocol • IPv4 fast • App & Clone VPN",
                        color = Color(0xFF94A3B8),
                        fontSize = 10.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(Color(0xFF28151E))
                        .border(1.dp, Color(0xFF4C1D24), RoundedCornerShape(9.dp))
                        .clickable(onClick = onDismiss)
                        .testTag("btn_close_proxy_dialog"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close",
                        tint = Color(0xFFEF4444),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Compact 2x2 Grid for Auto-Country, Auto CN, Check Proxy & Agree Proxy
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CompactProxyModeTile(
                        title = "Auto-Country",
                        subtitle = "Match & auto OFF",
                        icon = Icons.Filled.Public,
                        checked = proxyState.autoCountryProxyEnabled,
                        onToggle = { onToggleAutoCountry(!proxyState.autoCountryProxyEnabled) },
                        rowTag = "row_auto_country_proxy",
                        switchTag = "switch_auto_country_proxy",
                        modifier = Modifier.weight(1f)
                    )
                    CompactProxyModeTile(
                        title = "Auto CN",
                        subtitle = "Auto connect",
                        icon = Icons.Filled.Refresh,
                        checked = proxyState.autoConnectProxyEnabled,
                        onToggle = { onToggleAutoConnect(!proxyState.autoConnectProxyEnabled) },
                        rowTag = "row_auto_connect_proxy",
                        switchTag = "switch_auto_connect_proxy",
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CompactProxyModeTile(
                        title = "Check Proxy",
                        subtitle = "Check browser only",
                        icon = Icons.Filled.Check,
                        checked = proxyState.proxyForCheckOnly,
                        onToggle = { onToggleCheckProxy(!proxyState.proxyForCheckOnly) },
                        rowTag = "row_check_proxy_only",
                        switchTag = "switch_check_proxy_only",
                        modifier = Modifier.weight(1f)
                    )
                    CompactProxyModeTile(
                        title = "Agree Proxy",
                        subtitle = "On I Agree tap",
                        icon = Icons.Filled.VpnLock,
                        checked = proxyState.agreeProxyEnabled,
                        onToggle = { onToggleAgreeProxy(!proxyState.agreeProxyEnabled) },
                        rowTag = "row_agree_proxy",
                        switchTag = "switch_agree_proxy",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Live Tunnel Telemetry Card
            if (proxyState.isConnected || proxyState.exitIp.isNotEmpty() || proxyState.lastError.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF111827))
                        .border(
                            1.dp,
                            if (proxyState.isConnected) Color(0xFF065F46) else Color(0xFF1E293B),
                            RoundedCornerShape(12.dp)
                        )
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (proxyState.isConnected) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "● Local Relay 127.0.0.1:${proxyState.localPort}",
                                color = Color(0xFF34D399),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${proxyState.activeConnections} conn",
                                color = Color(0xFF38BDF8),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            text = if (proxyState.isVpnActive) {
                                "🛡️ App Proxy VPN Tunnel: ACTIVE (FB / Messenger / Clones)"
                            } else if (proxyState.vpnPermissionNeeded) {
                                "⚠️ App Proxy VPN: Tap Permission Manager to Allow VPN"
                            } else {
                                "⏳ App Proxy VPN Tunnel: Starting..."
                            },
                            color = if (proxyState.isVpnActive) Color(0xFF34D399) else Color(0xFFFBBF24),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "↑ ${AppProxyEngine.formatBytes(proxyState.bytesSent)}   •   ↓ ${AppProxyEngine.formatBytes(proxyState.bytesReceived)}",
                            color = Color(0xFFCBD5E1),
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    if (proxyState.exitIp.isNotEmpty()) {
                        val cName = proxyState.exitCountryName.ifBlank { proxyState.exitCountry }
                        val flagPrefix = proxyState.exitFlag.ifBlank { "🌐" }
                        val countrySuffix = if (cName.isNotEmpty()) " • $flagPrefix $cName" else ""
                        val pingSuffix = if (proxyState.latencyMs > 0L) " • ${proxyState.latencyMs}ms" else ""
                        Text(
                            text = "Exit IP: ${proxyState.exitIp}$countrySuffix$pingSuffix",
                            color = Color(0xFF67E8F9),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    } else if (proxyState.isConnected && proxyState.isAutoResolving) {
                        Text(
                            text = "⏳ Detecting Exit IP & Network...",
                            color = Color(0xFF67E8F9),
                            fontSize = 11.sp
                        )
                    }
                    if (proxyState.lastError.isNotEmpty()) {
                        Text(
                            text = "⚠️ ${proxyState.lastError}",
                            color = Color(0xFFF87171),
                            fontSize = 11.sp
                        )
                    }
                }
            }

            // Quick Paste / Import Bar (supports single OR multi-line batch country proxies!)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        val clip = if (cm?.hasPrimaryClip() == true) {
                            cm.primaryClip?.getItemAt(0)?.text?.toString() ?: ""
                        } else ""
                        val batch = AppProxyEngine.parseProxyBatch(clip, protocol, countryCodeText)
                        when {
                            batch.size > 1 -> {
                                onSaveBatch(batch)
                                val first = batch.first()
                                profileId = first.id
                                profileName = first.name
                                if (first.countryCode.isNotEmpty()) countryCodeText = first.countryCode
                                protocol = first.protocol
                                host = first.host
                                portText = first.port.toString()
                                username = first.username
                                password = first.password
                                quickPasteNotice = "✅ ${batch.size} টি Country Proxy Import ও Save হয়েছে"
                                lastTestResult = null
                            }
                            batch.size == 1 -> {
                                val parsed = batch.first()
                                protocol = parsed.protocol
                                host = parsed.host
                                portText = parsed.port.toString()
                                username = parsed.username
                                password = parsed.password
                                if (parsed.countryCode.isNotEmpty()) {
                                    countryCodeText = parsed.countryCode
                                }
                                val ccShow = parsed.countryCode.ifEmpty { countryCodeText.uppercase(Locale.US) }
                                val ccInfo = if (ccShow.isNotEmpty()) " (${CountryDialCodeHelper.flagForIso(ccShow)}$ccShow)" else ""
                                quickPasteNotice = "✅ Imported ${parsed.protocol.label} ${parsed.host}:${parsed.port}$ccInfo"
                                lastTestResult = null
                            }
                            else -> {
                                quickPasteNotice = "⚠️ Format: ip:port:user:pass, US|ip:port:user:pass বা socks5://user:pass@ip:port"
                            }
                        }
                    },
                    border = BorderStroke(1.dp, Color(0xFF38BDF8)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_proxy_paste")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentPaste,
                        contentDescription = "Paste Proxy",
                        tint = Color(0xFF38BDF8),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Quick Paste Proxy (Single / List)",
                        color = Color(0xFF38BDF8),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = {
                        profileId = java.util.UUID.randomUUID().toString()
                        profileName = ""
                        countryCodeText = ""
                        host = ""
                        portText = protocol.defaultPort.toString()
                        username = ""
                        password = ""
                        quickPasteNotice = ""
                        lastTestResult = null
                    },
                    border = BorderStroke(1.dp, Color(0xFF334155)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_proxy_clear")
                ) {
                    Text("Clear", color = Color(0xFF94A3B8), fontSize = 12.sp)
                }
            }

            if (quickPasteNotice.isNotEmpty()) {
                Text(
                    text = quickPasteNotice,
                    color = if (quickPasteNotice.startsWith("✅")) Color(0xFF34D399) else Color(0xFFFBBF24),
                    fontSize = 11.sp
                )
            }

            // Protocol Selector (SOCKS5 / HTTP / HTTPS / SOCKS4)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(11.dp))
                    .background(Color(0xFF111827))
                    .border(1.dp, Color(0xFF1F2937), RoundedCornerShape(11.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ProxyProtocol.entries.forEach { proto ->
                    val active = protocol == proto
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (active) Color(0xFF0284C7) else Color.Transparent)
                            .clickable {
                                val oldDefault = protocol.defaultPort.toString()
                                protocol = proto
                                if (portText.isBlank() || portText == oldDefault) {
                                    portText = proto.defaultPort.toString()
                                }
                            }
                            .padding(vertical = 8.dp)
                            .testTag("btn_proxy_proto_${proto.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = proto.label,
                            color = if (active) Color.White else Color(0xFF94A3B8),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Profile Name + Country Code (ISO-2)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = profileName,
                    onValueChange = { profileName = it },
                    label = { Text("Profile Name (Optional)", fontSize = 11.sp) },
                    placeholder = { Text("e.g. USA Proxy", fontSize = 12.sp, color = Color(0xFF64748B)) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color(0xFFF8FAFC),
                        unfocusedTextColor = Color(0xFFF8FAFC),
                        focusedContainerColor = Color(0xFF111827),
                        unfocusedContainerColor = Color(0xFF111827),
                        focusedBorderColor = BrandCyan,
                        unfocusedBorderColor = Color(0xFF283548)
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1.75f)
                        .testTag("input_proxy_name")
                )
                OutlinedTextField(
                    value = countryCodeText,
                    onValueChange = { next ->
                        countryCodeText = next.filter { it.isLetter() }.uppercase(Locale.US).take(2)
                    },
                    label = { Text("Country", fontSize = 11.sp) },
                    placeholder = { Text("US/BD", fontSize = 12.sp, color = Color(0xFF64748B)) },
                    leadingIcon = if (countryCodeText.length == 2) {
                        {
                            Text(
                                text = CountryDialCodeHelper.flagForIso(countryCodeText),
                                fontSize = 14.sp
                            )
                        }
                    } else null,
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color(0xFFF8FAFC),
                        unfocusedTextColor = Color(0xFFF8FAFC),
                        focusedContainerColor = Color(0xFF111827),
                        unfocusedContainerColor = Color(0xFF111827),
                        focusedBorderColor = BrandCyan,
                        unfocusedBorderColor = Color(0xFF283548)
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(0.95f)
                        .testTag("input_proxy_country")
                )
            }

            // 1-Tap Quick Country Chips + Searchable Country Picker
            val quickCountries = remember { listOf("US", "GB", "BD", "IN", "PK", "VN", "ID", "NG", "BR", "RU") }
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item {
                    Surface(
                        color = if (showCountryPicker) Color(0xFF0284C7) else Color(0xFF132238),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (showCountryPicker) Color(0xFF38BDF8) else Color(0xFF1E3A5F)),
                        modifier = Modifier
                            .clickable { showCountryPicker = !showCountryPicker }
                            .testTag("btn_proxy_country_picker")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = "Pick Country",
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Pick Country",
                                color = Color(0xFFE0F2FE),
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                items(quickCountries) { iso ->
                    val normSelected = if (countryCodeText.equals("UK", true)) "GB" else countryCodeText.uppercase(Locale.US)
                    val selected = normSelected == iso
                    Surface(
                        color = if (selected) Color(0xFF065F46) else Color(0xFF111827),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (selected) Color(0xFF10B981) else Color(0xFF1E293B)),
                        modifier = Modifier.clickable {
                            countryCodeText = iso
                            showCountryPicker = false
                        }
                    ) {
                        Text(
                            text = "${CountryDialCodeHelper.flagForIso(iso)} $iso",
                            color = if (selected) Color(0xFFA7F3D0) else Color(0xFFCBD5E1),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            if (showCountryPicker) {
                val filteredProxyCountries = remember(countrySearchQuery) {
                    val q = countrySearchQuery.trim().lowercase(Locale.US)
                    val all = com.example.data.WorldCountries.list
                    if (q.isEmpty()) all else all.filter {
                        it.name.lowercase(Locale.US).contains(q) || it.iso.lowercase(Locale.US).contains(q)
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF0F172A))
                        .border(1.dp, Color(0xFF1E3A5F), RoundedCornerShape(12.dp))
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = countrySearchQuery,
                        onValueChange = { countrySearchQuery = it },
                        placeholder = { Text("Search country (e.g. USA, BD, Vietnam)...", fontSize = 11.5.sp, color = Color(0xFF64748B)) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color(0xFFF8FAFC),
                            unfocusedTextColor = Color(0xFFF8FAFC),
                            focusedContainerColor = Color(0xFF111827),
                            unfocusedContainerColor = Color(0xFF111827),
                            focusedBorderColor = BrandCyan,
                            unfocusedBorderColor = Color(0xFF283548)
                        ),
                        shape = RoundedCornerShape(9.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(filteredProxyCountries, key = { it.iso }) { item ->
                            val isPicked = countryCodeText.equals(item.iso, ignoreCase = true)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isPicked) Color(0xFF064E3B) else Color(0xFF111827))
                                    .clickable {
                                        countryCodeText = item.iso
                                        if (profileName.isBlank()) {
                                            profileName = "${item.name} Proxy"
                                        }
                                        showCountryPicker = false
                                        countrySearchQuery = ""
                                    }
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(text = item.flag, fontSize = 15.sp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = item.name,
                                    color = Color(0xFFF8FAFC),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = item.iso,
                                    color = Color(0xFF38BDF8),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Server Host + Port
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = host,
                    onValueChange = { host = it },
                    label = { Text("Server IP / Host", fontSize = 11.sp) },
                    placeholder = { Text("192.168.1.1", fontSize = 12.sp, color = Color(0xFF64748B)) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color(0xFFF8FAFC),
                        unfocusedTextColor = Color(0xFFF8FAFC),
                        focusedContainerColor = Color(0xFF111827),
                        unfocusedContainerColor = Color(0xFF111827),
                        focusedBorderColor = BrandCyan,
                        unfocusedBorderColor = Color(0xFF283548)
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1.75f)
                        .testTag("input_proxy_host")
                )
                OutlinedTextField(
                    value = portText,
                    onValueChange = { next ->
                        portText = next.filter { it.isDigit() }.take(5)
                    },
                    label = { Text("Port", fontSize = 11.sp) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color(0xFFF8FAFC),
                        unfocusedTextColor = Color(0xFFF8FAFC),
                        focusedContainerColor = Color(0xFF111827),
                        unfocusedContainerColor = Color(0xFF111827),
                        focusedBorderColor = BrandCyan,
                        unfocusedBorderColor = Color(0xFF283548)
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(0.9f)
                        .testTag("input_proxy_port")
                )
            }

            // Username + Password
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Username", fontSize = 11.sp) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color(0xFFF8FAFC),
                        unfocusedTextColor = Color(0xFFF8FAFC),
                        focusedContainerColor = Color(0xFF111827),
                        unfocusedContainerColor = Color(0xFF111827),
                        focusedBorderColor = BrandCyan,
                        unfocusedBorderColor = Color(0xFF283548)
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_proxy_user")
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password", fontSize = 11.sp) },
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clickable { showPassword = !showPassword },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = "Toggle password",
                                tint = Color(0xFF94A3B8),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color(0xFFF8FAFC),
                        unfocusedTextColor = Color(0xFFF8FAFC),
                        focusedContainerColor = Color(0xFF111827),
                        unfocusedContainerColor = Color(0xFF111827),
                        focusedBorderColor = BrandCyan,
                        unfocusedBorderColor = Color(0xFF283548)
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_proxy_pass")
                )
            }

            val detectedCountryTag = remember(host, username, password) {
                buildEditedProfile().detectDynamicCountryTag()
            }
            if (detectedCountryTag != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(9.dp))
                        .background(Color(0xFF062E24))
                        .border(1.dp, Color(0xFF10B981), RoundedCornerShape(9.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("banner_auto_country_detected"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "✅ Auto-Country Active: '$detectedCountryTag' কোডটা নাম্বারের country অনুযায়ী অটো বদলে কানেক্ট হবে",
                        color = Color(0xFFA7F3D0),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = 14.sp
                    )
                }
            }


            // Routing Scope Toggle (FB & Browser vs Entire App)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF111827))
                    .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(10.dp))
                    .clickable { bypassRcApi = !bypassRcApi }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (bypassRcApi) "Scope: FB Browser & Checker" else "Scope: Full App (FB + RC API)",
                        color = Color(0xFFE2E8F0),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (bypassRcApi) {
                            "OTP API fast • FB & Clones via proxy"
                        } else {
                            "All HTTP & WebView traffic via proxy"
                        },
                        color = Color(0xFF94A3B8),
                        fontSize = 10.sp
                    )
                }
                Surface(
                    color = if (!bypassRcApi) Color(0xFF0284C7) else Color(0xFF1E293B),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = if (!bypassRcApi) "FULL" else "FB",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            // Test Result Banner
            lastTestResult?.let { res ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (res.success) Color(0xFF064E3B) else Color(0xFF450A0A))
                        .border(
                            1.dp,
                            if (res.success) Color(0xFF10B981) else Color(0xFFEF4444),
                            RoundedCornerShape(10.dp)
                        )
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    val info = if (res.success) {
                        val extra = listOfNotNull(
                            res.country.takeIf { it.isNotEmpty() },
                            res.isp.takeIf { it.isNotEmpty() }
                        ).joinToString(" • ")
                        val extraStr = if (extra.isNotEmpty()) " ($extra)" else ""
                        "✅ Proxy Working • IP: ${res.exitIp}$extraStr • ${res.latencyMs}ms"
                    } else {
                        "❌ Test Failed: ${res.error}"
                    }
                    Text(
                        text = info,
                        color = if (res.success) Color(0xFFA7F3D0) else Color(0xFFFECACA),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Action Buttons: Test | Save | Connect/Disconnect
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        lastTestResult = null
                        onTest(buildEditedProfile()) { res ->
                            lastTestResult = res
                            if (res.success) {
                                res.detectedProtocol?.let { detectedProto ->
                                    protocol = detectedProto
                                }
                                if (countryCodeText.isBlank() && res.country.length == 2) {
                                    countryCodeText = res.country.uppercase(Locale.US)
                                }
                            }
                        }
                    },
                    enabled = !proxyState.isTesting && host.isNotBlank(),
                    border = BorderStroke(1.dp, Color(0xFF38BDF8)),
                    shape = RoundedCornerShape(11.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .weight(0.9f)
                        .height(46.dp)
                        .testTag("btn_proxy_test")
                ) {
                    if (proxyState.isTesting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = Color(0xFF38BDF8)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Speed,
                            contentDescription = "Test Proxy",
                            tint = Color(0xFF38BDF8),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Test", color = Color(0xFF38BDF8), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                OutlinedButton(
                    onClick = { onSaveProfile(buildEditedProfile()) },
                    enabled = host.isNotBlank(),
                    border = BorderStroke(1.dp, Color(0xFFF59E0B)),
                    shape = RoundedCornerShape(11.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .weight(0.85f)
                        .height(46.dp)
                        .testTag("btn_proxy_save")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Save,
                        contentDescription = "Save Profile",
                        tint = Color(0xFFFBBF24),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Save", color = Color(0xFFFBBF24), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = {
                        if (proxyState.isConnected) {
                            onDisconnect()
                        } else {
                            onConnect(buildEditedProfile())
                        }
                    },
                    enabled = proxyState.isConnected || host.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (proxyState.isConnected) Color(0xFFDC2626) else Color(0xFF059669)
                    ),
                    shape = RoundedCornerShape(11.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .weight(1.35f)
                        .height(46.dp)
                        .testTag("btn_proxy_toggle_connect")
                ) {
                    Icon(
                        imageVector = if (proxyState.isConnected) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                        contentDescription = if (proxyState.isConnected) "Stop Proxy" else "Start Proxy",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (proxyState.isConnected) "STOP" else "START",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            // Saved Proxy Profiles
            if (proxyState.savedProfiles.isNotEmpty()) {
                HorizontalDivider(color = Color(0xFF1E293B))
                Text(
                    text = "Saved Proxies (${proxyState.savedProfiles.size})",
                    color = Color(0xFF94A3B8),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    proxyState.savedProfiles.take(20).forEach { saved ->
                        val isCurrentActive = proxyState.isConnected &&
                            proxyState.activeProfile.host.equals(saved.host, true) &&
                            proxyState.activeProfile.port == saved.port &&
                            proxyState.activeProfile.protocol == saved.protocol

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isCurrentActive) Color(0xFF063729) else Color(0xFF111827))
                                .border(
                                    1.dp,
                                    if (isCurrentActive) Color(0xFF10B981) else Color(0xFF1E293B),
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    profileId = saved.id
                                    profileName = saved.name
                                    countryCodeText = saved.countryCode
                                    protocol = saved.protocol
                                    host = saved.host
                                    portText = saved.port.toString()
                                    username = saved.username
                                    password = saved.password
                                    bypassRcApi = saved.bypassRcApi
                                    lastTestResult = null
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = Color(0xFF0F2537),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = saved.protocol.label,
                                    color = Color(0xFF38BDF8),
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            if (saved.countryCode.isNotEmpty()) {
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "${CountryDialCodeHelper.flagForIso(saved.countryCode)} ${saved.countryCode}",
                                    color = Color(0xFF34D399),
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = saved.displayTitle(),
                                    color = Color(0xFFF8FAFC),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${saved.host}:${saved.port}" + if (saved.username.isNotEmpty()) " (Auth)" else "",
                                    color = Color(0xFF94A3B8),
                                    fontSize = 10.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isCurrentActive) Color(0xFF7F1D1D) else Color(0xFF064E3B))
                                    .clickable {
                                        if (isCurrentActive) {
                                            onDisconnect()
                                        } else {
                                            profileId = saved.id
                                            profileName = saved.name
                                            countryCodeText = saved.countryCode
                                            protocol = saved.protocol
                                            host = saved.host
                                            portText = saved.port.toString()
                                            username = saved.username
                                            password = saved.password
                                            bypassRcApi = saved.bypassRcApi
                                            onConnect(saved)
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isCurrentActive) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                    contentDescription = if (isCurrentActive) "Stop Saved Proxy" else "Connect Saved Proxy",
                                    tint = if (isCurrentActive) Color(0xFFFCA5A5) else Color(0xFF34D399),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onDeleteProfile(saved.id) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Delete,
                                    contentDescription = "Delete Proxy",
                                    tint = Color(0xFFF87171),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactProxyModeTile(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    checked: Boolean,
    onToggle: () -> Unit,
    rowTag: String,
    switchTag: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (checked) Color(0xFF0A2438) else Color(0xFF111827))
            .border(
                1.dp,
                if (checked) Color(0xFF0EA5E9) else Color(0xFF334155),
                RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onToggle)
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .testTag(rowTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = if (checked) Color(0xFF38BDF8) else Color(0xFF64748B),
            modifier = Modifier.size(16.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = Color(0xFFF1F5F9),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = Color(0xFF94A3B8),
                fontSize = 9.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Surface(
            color = if (checked) Color(0xFF10B981) else Color(0xFF1E293B),
            shape = RoundedCornerShape(5.dp),
            modifier = Modifier.testTag(switchTag)
        ) {
            Text(
                text = if (checked) "ON" else "OFF",
                color = if (checked) Color.White else Color(0xFF94A3B8),
                fontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
            )
        }
    }
}



private fun sheetColumnLabel(index: Int): String {
    var n = index
    val sb = StringBuilder()
    while (n >= 0) {
        sb.insert(0, ('A' + (n % 26)))
        n = (n / 26) - 1
    }
    return sb.toString()
}

@Composable
fun HalfScreenSheetEditor(
    initialRows: List<List<String>>,
    initialColCount: Int = 5,
    onSave: (List<List<String>>, Int) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalRcPalette.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val horizontalScrollState = rememberScrollState()

    var colCount by remember(initialRows, initialColCount) {
        mutableIntStateOf(
            maxOf(initialColCount, initialRows.maxOfOrNull { it.size } ?: 0).coerceAtLeast(1)
        )
    }

    val rowsState = remember(initialRows, initialColCount) {
        val initCols = maxOf(initialColCount, initialRows.maxOfOrNull { it.size } ?: 0).coerceAtLeast(1)
        mutableStateListOf<List<String>>().apply {
            if (initialRows.isEmpty()) {
                repeat(6) { add(List(initCols) { "" }) }
            } else {
                initialRows.forEach { r ->
                    add(List(initCols) { idx -> r.getOrElse(idx) { "" } })
                }
            }
        }
    }

    fun addColumn() {
        val nextCols = colCount + 1
        colCount = nextCols
        for (r in 0 until rowsState.size) {
            val cur = rowsState[r]
            if (cur.size < nextCols) {
                rowsState[r] = cur + List(nextCols - cur.size) { "" }
            }
        }
        scope.launch {
            horizontalScrollState.animateScrollTo(horizontalScrollState.maxValue + 420)
        }
    }

    fun removeColumn(colIdx: Int) {
        if (colCount > 1) {
            for (r in 0 until rowsState.size) {
                val updated = rowsState[r].toMutableList()
                if (colIdx < updated.size) updated.removeAt(colIdx)
                rowsState[r] = updated
            }
            colCount -= 1
        } else {
            for (r in 0 until rowsState.size) {
                rowsState[r] = listOf("")
            }
        }
    }

    val cellWidth = 148.dp
    val rowNumWidth = 38.dp
    val rowActionWidth = 34.dp

    Surface(
        color = palette.dialogCard,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        border = BorderStroke(1.2.dp, palette.accentCyan.copy(alpha = 0.55f)),
        shadowElevation = 18.dp,
        modifier = modifier
            .fillMaxWidth()
            .fillMaxHeight(0.54f)
            .testTag("half_screen_sheet_editor")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp)
        ) {
            // Top Bar: Title + (+ Col) + (+ Row) + SAVE Button + Close
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "📊 Sheet (A - ${sheetColumnLabel(colCount - 1)})",
                        color = palette.primaryText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${rowsState.size} Rows • $colCount Cols",
                        color = palette.secondaryText,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Button(
                    onClick = { addColumn() },
                    shape = RoundedCornerShape(9.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7C3AED)),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier
                        .height(34.dp)
                        .testTag("btn_sheet_editor_add_col")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Add Column", modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(2.dp))
                    Text("Col", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }

                Button(
                    onClick = {
                        rowsState.add(List(colCount) { "" })
                        scope.launch {
                            listState.animateScrollToItem(rowsState.lastIndex.coerceAtLeast(0))
                        }
                    },
                    shape = RoundedCornerShape(9.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier
                        .height(34.dp)
                        .testTag("btn_sheet_editor_add_row")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Add Row", modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(2.dp))
                    Text("Row", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }

                Button(
                    onClick = { onSave(rowsState.map { it.toList() }, colCount) },
                    shape = RoundedCornerShape(9.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier
                        .height(34.dp)
                        .testTag("btn_sheet_editor_save")
                ) {
                    Icon(Icons.Filled.Save, contentDescription = "Save Sheet", modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("SAVE", fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, softWrap = false)
                }

                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(palette.inputBackground)
                        .border(1.dp, palette.inputBorder, RoundedCornerShape(9.dp))
                        .clickable(onClick = onDismiss)
                        .testTag("btn_sheet_editor_close"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close Sheet Editor",
                        tint = Color(0xFFEF4444),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Scrollable Spreadsheet Grid (Dynamic Columns A..Z+ and Unlimited Rows)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.inputBackground)
                    .border(1.dp, palette.inputBorder, RoundedCornerShape(12.dp))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(horizontalScrollState)
                ) {
                    // Column Headers (A, B, C, ... with Remove X and + Add Col)
                    Row(
                        modifier = Modifier
                            .background(
                                if (palette.isDark) Color(0xFF0B1324) else Color(0xFFE2E8F0)
                            )
                            .padding(vertical = 7.dp, horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier.width(rowNumWidth),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "#",
                                color = palette.secondaryText,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        for (colIndex in 0 until colCount) {
                            val colLabel = sheetColumnLabel(colIndex)
                            Row(
                                modifier = Modifier
                                    .width(cellWidth)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(palette.accentCyan.copy(alpha = 0.14f))
                                    .border(
                                        0.8.dp,
                                        palette.accentCyan.copy(alpha = 0.45f),
                                        RoundedCornerShape(6.dp)
                                    )
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = colLabel,
                                    color = palette.accentCyan,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(1f)
                                )
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(Color(0xFF7F1D1D).copy(alpha = 0.22f))
                                        .clickable { removeColumn(colIndex) }
                                        .testTag("btn_sheet_remove_col_$colLabel"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Remove Column $colLabel",
                                        tint = Color(0xFFF87171),
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(width = rowActionWidth, height = 28.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFF7C3AED).copy(alpha = 0.22f))
                                .border(0.8.dp, Color(0xFFA78BFA).copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                                .clickable { addColumn() }
                                .testTag("btn_sheet_header_add_col"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = "Add Column",
                                tint = Color(0xFFC4B5FD),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = palette.inputBorder)

                    // Unlimited Rows List
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        itemsIndexed(rowsState) { rowIndex, rowValues ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(rowNumWidth)
                                        .height(40.dp)
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(
                                            if (palette.isDark) Color(0xFF0F172A) else Color(0xFFF1F5F9)
                                        )
                                        .border(0.8.dp, palette.inputBorder, RoundedCornerShape(7.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${rowIndex + 1}",
                                        color = palette.secondaryText,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                for (colIndex in 0 until colCount) {
                                    val colLabel = sheetColumnLabel(colIndex)
                                    val cellValue = rowValues.getOrElse(colIndex) { "" }
                                    Box(
                                        modifier = Modifier
                                            .width(cellWidth)
                                            .height(40.dp)
                                            .clip(RoundedCornerShape(7.dp))
                                            .background(
                                                if (palette.isDark) Color(0xFF090F1E) else Color.White
                                            )
                                            .border(
                                                1.dp,
                                                if (cellValue.isNotEmpty()) palette.accentCyan.copy(alpha = 0.65f)
                                                else palette.inputBorder,
                                                RoundedCornerShape(7.dp)
                                            )
                                            .padding(horizontal = 8.dp),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        if (cellValue.isEmpty()) {
                                            Text(
                                                text = "----------",
                                                color = palette.secondaryText.copy(alpha = 0.4f),
                                                fontSize = 11.5.sp
                                            )
                                        }
                                        BasicTextField(
                                            value = cellValue,
                                            onValueChange = { newVal ->
                                                val updated = rowValues.toMutableList()
                                                while (updated.size < colCount) updated.add("")
                                                updated[colIndex] = newVal
                                                rowsState[rowIndex] = updated
                                            },
                                            singleLine = true,
                                            textStyle = TextStyle(
                                                color = palette.primaryText,
                                                fontSize = 12.sp,
                                                fontFamily = FontFamily.Monospace
                                            ),
                                            cursorBrush = SolidColor(palette.accentCyan),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("sheet_cell_${rowIndex}_${colLabel}")
                                        )
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .size(rowActionWidth)
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(Color(0xFF7F1D1D).copy(alpha = 0.2f))
                                        .clickable {
                                            if (rowsState.size > 1) {
                                                rowsState.removeAt(rowIndex)
                                            } else {
                                                rowsState[0] = List(colCount) { "" }
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Clear or Remove Row",
                                        tint = Color(0xFFF87171),
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }

                        item {
                            OutlinedButton(
                                onClick = {
                                    repeat(3) { rowsState.add(List(colCount) { "" }) }
                                },
                                shape = RoundedCornerShape(9.dp),
                                border = BorderStroke(1.dp, palette.accentCyan.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .padding(top = 4.dp)
                                    .height(36.dp)
                            ) {
                                Icon(
                                    Icons.Filled.Add,
                                    contentDescription = null,
                                    tint = palette.accentCyan,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = "+ Add 3 More Rows",
                                    color = palette.accentCyan,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OverlayPermissionPromptDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val palette = LocalRcPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.dialogCard,
        title = {
            Text(
                text = "Display Over Other Apps",
                color = palette.primaryText,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(
                text = "অ্যাপ থেকে বের হয়ে অন্য অ্যাপের উপরেও বাবলগুলো ভাসমান রাখতে 'Display over other apps' পারমিশন Allow করুন।",
                color = palette.secondaryText,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    onDismiss()
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        try {
                            val intent = Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${context.packageName}")
                            ).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                        } catch (_: Throwable) {
                            try {
                                val fallback = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                context.startActivity(fallback)
                            } catch (_: Throwable) {}
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                modifier = Modifier.testTag("btn_allow_overlay_permission")
            ) {
                Text("Allow Permission", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Later", color = palette.secondaryText)
            }
        }
    )
}

@Composable
private fun PermissionManagerDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val palette = LocalRcPalette.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var snapshot by remember { mutableStateOf(PermissionStatusHelper.snapshot(context)) }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        snapshot = PermissionStatusHelper.snapshot(context)
        if (!granted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            } catch (_: Throwable) {}
        }
    }

    val vpnLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { _ ->
        snapshot = PermissionStatusHelper.snapshot(context)
        if (snapshot.vpnGranted) {
            AppProxyEngine.setVpnTunnelState(active = false, permissionMissing = false)
            AppProxyEngine.startVpnIfProxyConnected(context)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                snapshot = PermissionStatusHelper.snapshot(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = palette.dialogCard,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.2.dp, palette.accentCyan.copy(alpha = 0.45f)),
            shadowElevation = 16.dp,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .testTag("permission_manager_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(Color(0xFF0284C7).copy(alpha = 0.18f))
                            .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.5f), RoundedCornerShape(11.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Security,
                            contentDescription = "Permission Manager",
                            tint = Color(0xFF38BDF8),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Permission Manager",
                            color = palette.primaryText,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = if (snapshot.allGranted) {
                                "All ${snapshot.totalCount}/${snapshot.totalCount} permissions ready ✅"
                            } else {
                                "${snapshot.grantedCount}/${snapshot.totalCount} granted • Allow missing below"
                            },
                            color = if (snapshot.allGranted) Color(0xFF10B981) else Color(0xFFF59E0B),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(palette.inputBackground)
                            .border(1.dp, palette.inputBorder, RoundedCornerShape(9.dp))
                            .clickable(onClick = onDismiss)
                            .testTag("btn_permission_manager_close"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close",
                            tint = Color(0xFFEF4444),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                HorizontalDivider(color = palette.inputBorder)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    PermissionItemCard(
                        icon = Icons.Filled.Layers,
                        accentColor = Color(0xFF0EA5E9),
                        title = "Display Over Other Apps",
                        description = "অন্য অ্যাপের (Facebook Lite) উপরে বাবল ও Sheet ভাসমান রাখতে প্রয়োজন।",
                        granted = snapshot.overlayGranted,
                        actionLabel = "Allow",
                        testTag = "perm_item_overlay",
                        onAction = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                                try {
                                    val intent = Intent(
                                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                        Uri.parse("package:${context.packageName}")
                                    ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                                    context.startActivity(intent)
                                } catch (_: Throwable) {
                                    try {
                                        val fallback = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION).apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                        context.startActivity(fallback)
                                    } catch (_: Throwable) {}
                                }
                            }
                        }
                    )

                    PermissionItemCard(
                        icon = Icons.Filled.AccessibilityNew,
                        accentColor = Color(0xFF2563EB),
                        title = "Accessibility (RC Tools Auto Create)",
                        description = "FB Lite, Official Facebook, Messenger ও Clone অ্যাপের ভেতর অটো Create Account, Get Started, নাম, নাম্বার ও OTP বসাতে চালু করুন।",
                        granted = snapshot.accessibilityGranted,
                        actionLabel = "Enable",
                        testTag = "perm_item_accessibility",
                        onAction = {
                            Toast.makeText(
                                context,
                                "Installed apps -> 'RC Tools Auto Create' চালু করুন",
                                Toast.LENGTH_LONG
                            ).show()
                            try {
                                val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                context.startActivity(intent)
                            } catch (_: Throwable) {}
                        }
                    )

                    PermissionItemCard(
                        icon = Icons.Filled.Notifications,
                        accentColor = Color(0xFF10B981),
                        title = "Notifications & Live OTP",
                        description = "ব্যাকগ্রাউন্ডে OTP রিসিভ অ্যালার্ট ও বাবল সার্ভিস চালু রাখতে প্রয়োজন।",
                        granted = snapshot.notificationsGranted,
                        actionLabel = "Allow",
                        testTag = "perm_item_notifications",
                        onAction = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                try {
                                    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    context.startActivity(intent)
                                } catch (_: Throwable) {}
                            }
                        }
                    )

                    PermissionItemCard(
                        icon = Icons.Filled.BatteryChargingFull,
                        accentColor = Color(0xFFF59E0B),
                        title = "Unrestricted Battery",
                        description = "অ্যাপের বাইরে কাজ করার সময় সার্ভিস ও বাবল বন্ধ হওয়া আটকাতে Unrestricted দিন।",
                        granted = snapshot.batteryUnrestricted,
                        actionLabel = "Allow",
                        testTag = "perm_item_battery",
                        onAction = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                                try {
                                    val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    context.startActivity(intent)
                                } catch (_: Throwable) {
                                    try {
                                        val fallback = Intent(
                                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                            Uri.parse("package:${context.packageName}")
                                        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                                        context.startActivity(fallback)
                                    } catch (_: Throwable) {}
                                }
                            }
                        }
                    )

                    PermissionItemCard(
                        icon = Icons.Filled.VpnLock,
                        accentColor = Color(0xFF06B6D4),
                        title = "App Proxy VPN",
                        description = "FB Lite, Official Facebook, Messenger ও Clone অ্যাপে Proxy (Main / Auto / Agree Proxy) কাজ করাতে VPN অনুমতি দিন।",
                        granted = snapshot.vpnGranted,
                        actionLabel = "Allow",
                        testTag = "perm_item_vpn",
                        onAction = {
                            val prep = com.example.service.FbLiteVpnService.prepareIntent(context)
                            if (prep != null) {
                                try {
                                    vpnLauncher.launch(prep)
                                } catch (_: Throwable) {}
                            } else {
                                snapshot = PermissionStatusHelper.snapshot(context)
                                AppProxyEngine.startVpnIfProxyConnected(context)
                            }
                        }
                    )
                }

                HorizontalDivider(color = palette.inputBorder)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            try {
                                val intent = Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.parse("package:${context.packageName}")
                                ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                                context.startActivity(intent)
                            } catch (_: Throwable) {}
                        },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, palette.inputBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .testTag("btn_perm_app_info")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = null,
                            tint = palette.secondaryText,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "App Info",
                            color = palette.primaryText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Button(
                        onClick = {
                            snapshot = PermissionStatusHelper.snapshot(context)
                            onDismiss()
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .testTag("btn_perm_done")
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Done", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionItemCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accentColor: Color,
    title: String,
    description: String,
    granted: Boolean,
    actionLabel: String,
    testTag: String,
    onAction: () -> Unit
) {
    val palette = LocalRcPalette.current
    val statusColor = if (granted) Color(0xFF10B981) else Color(0xFFF59E0B)
    Surface(
        color = palette.inputBackground,
        shape = RoundedCornerShape(13.dp),
        border = BorderStroke(1.dp, if (granted) Color(0xFF10B981).copy(alpha = 0.45f) else palette.inputBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 11.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accentColor.copy(alpha = 0.16f))
                    .border(1.dp, accentColor.copy(alpha = 0.4f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accentColor,
                    modifier = Modifier.size(19.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = title,
                        color = palette.primaryText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Text(
                        text = if (granted) "GRANTED" else "OFF",
                        color = statusColor,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(statusColor.copy(alpha = 0.15f))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = description,
                    color = palette.secondaryText,
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
            }
            Button(
                onClick = onAction,
                shape = RoundedCornerShape(9.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (granted) Color(0xFF065F46) else accentColor
                ),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                modifier = Modifier.height(34.dp)
            ) {
                Text(
                    text = if (granted) "OK" else actionLabel,
                    color = Color.White,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UserWalletDialog(
    state: MainUiState,
    onDismiss: () -> Unit,
    onLoginOrRegister: (String, String, Boolean) -> Unit,
    onLogout: () -> Unit,
    onSubmitWithdraw: (String, String, String) -> Unit
) {
    val palette = LocalRcPalette.current
    var isSignUpMode by remember { mutableStateOf(false) }
    var usernameInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    val availableMethods = state.walletPaymentMethods
    var selectedMethod by remember { mutableStateOf(availableMethods.firstOrNull().orEmpty()) }
    LaunchedEffect(availableMethods) {
        if (availableMethods.isEmpty()) {
            selectedMethod = ""
        } else if (selectedMethod !in availableMethods) {
            selectedMethod = availableMethods.first()
        }
    }
    var accountNumber by remember { mutableStateOf("") }
    var withdrawAmount by remember { mutableStateOf("") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 520.dp)
                .heightIn(max = 660.dp)
                .testTag("dialog_user_wallet"),
            shape = RoundedCornerShape(22.dp),
            color = palette.dialogBackground,
            border = BorderStroke(1.2.dp, palette.dialogBorder),
            tonalElevation = 8.dp,
            shadowElevation = 16.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                if (palette.isDark) {
                                    listOf(Color(0xFF064E3B), Color(0xFF0F172A))
                                } else {
                                    listOf(Color(0xFFD1FAE5), Color(0xFFE0F2FE))
                                }
                            )
                        )
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AccountBalanceWallet,
                        contentDescription = "User Wallet",
                        tint = if (palette.isDark) Color(0xFF34D399) else Color(0xFF047857),
                        modifier = Modifier.size(24.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (state.agentName.isNotBlank()) "Wallet • ${state.agentName}" else "User Wallet & Withdraw",
                            color = palette.primaryText,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (state.walletUserUid.isNotBlank()) {
                                "User: ${state.walletUserName}"
                            } else {
                                "OTP আয় জমা ও উইথড্র করতে লগইন করুন"
                            },
                            color = palette.secondaryText,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("wallet_dialog_close")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close",
                            tint = palette.primaryText
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (state.walletStatusMsg.isNotBlank()) {
                        Surface(
                            color = if (state.walletStatusMsg.startsWith("❌")) {
                                Color(0xFFEF4444).copy(alpha = 0.14f)
                            } else {
                                Color(0xFF10B981).copy(alpha = 0.14f)
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = state.walletStatusMsg,
                                color = palette.primaryText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    if (state.walletUserUid.isBlank()) {
                        // Login / Sign Up Switcher
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { isSignUpMode = false },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (!isSignUpMode) Color(0xFF059669) else palette.inputBackground,
                                    contentColor = if (!isSignUpMode) Color.White else palette.primaryText
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("wallet_tab_login")
                            ) {
                                Text("Login", fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = { isSignUpMode = true },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isSignUpMode) Color(0xFF0284C7) else palette.inputBackground,
                                    contentColor = if (isSignUpMode) Color.White else palette.primaryText
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("wallet_tab_signup")
                            ) {
                                Text("Sign Up", fontWeight = FontWeight.Bold)
                            }
                        }

                        OutlinedTextField(
                            value = usernameInput,
                            onValueChange = { usernameInput = it },
                            label = { Text("Username") },
                            placeholder = { Text("যেমন: rahim01") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("wallet_username_input")
                        )

                        OutlinedTextField(
                            value = passwordInput,
                            onValueChange = { passwordInput = it },
                            label = { Text("Password") },
                            placeholder = { Text("কমপক্ষে ৪ অক্ষর") },
                            singleLine = true,
                            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(
                                    onClick = { showPassword = !showPassword },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                        contentDescription = "Toggle password"
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("wallet_password_input")
                        )

                        Button(
                            onClick = {
                                onLoginOrRegister(usernameInput, passwordInput, isSignUpMode)
                            },
                            enabled = !state.isWalletBusy,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("wallet_auth_submit")
                        ) {
                            if (state.isWalletBusy) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text(
                                    text = if (isSignUpMode) "নতুন অ্যাকাউন্ট খুলুন" else "ওয়ালেটে লগইন করুন",
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    } else {
                        // Balance Summary Card
                        Surface(
                            color = if (palette.isDark) Color(0xFF064E3B).copy(alpha = 0.45f) else Color(0xFFECFDF5),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = "Available Balance",
                                            color = palette.secondaryText,
                                            fontSize = 11.5.sp
                                        )
                                        Text(
                                            text = "৳ ${String.format(Locale.US, "%.2f", state.walletBalance)}",
                                            color = if (palette.isDark) Color(0xFF34D399) else Color(0xFF047857),
                                            fontSize = 24.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = onLogout,
                                        shape = RoundedCornerShape(9.dp),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("wallet_logout_button")
                                    ) {
                                        Text("Logout", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                HorizontalDivider(color = Color(0xFF10B981).copy(alpha = 0.25f))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "মোট OTP: ${state.walletTotalOtps}",
                                        color = palette.primaryText,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "আয়: ৳ ${String.format(Locale.US, "%.2f", state.walletTotalEarned)}",
                                        color = palette.primaryText,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "উইথড্র: ৳ ${String.format(Locale.US, "%.2f", state.walletTotalWithdrawn)}",
                                        color = palette.primaryText,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        // Withdraw Request Form
                        if (state.walletUserBlocked) {
                            Surface(
                                color = Color(0xFFEF4444).copy(alpha = 0.16f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "⛔ এজেন্ট আপনার ওয়ালেট অ্যাকাউন্টটি ব্লক করেছেন। নতুন আয় ও উইথড্র সাময়িকভাবে বন্ধ আছে।",
                                    color = palette.primaryText,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                        Text(
                            text = "Withdraw Request",
                            color = palette.primaryText,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        if (availableMethods.isEmpty()) {
                            Surface(
                                color = Color(0xFFEF4444).copy(alpha = 0.14f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "এজেন্ট এখনো কোনো পেমেন্ট মেথড চালু রাখেনি।",
                                    color = palette.primaryText,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        } else {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                availableMethods.forEach { method ->
                                    val active = selectedMethod == method
                                    Surface(
                                        color = if (active) Color(0xFF059669) else palette.inputBackground,
                                        shape = RoundedCornerShape(9.dp),
                                        border = BorderStroke(
                                            1.dp,
                                            if (active) Color(0xFF10B981) else palette.inputBorder
                                        ),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .clip(RoundedCornerShape(9.dp))
                                            .clickable { selectedMethod = method }
                                            .testTag("wallet_method_${method.lowercase()}")
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 14.dp)
                                        ) {
                                            Text(
                                                text = method,
                                                color = if (active) Color.White else palette.primaryText,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = accountNumber,
                            onValueChange = { accountNumber = it },
                            label = { Text("${selectedMethod.ifBlank { "Payment" }} Number / Address") },
                            placeholder = { Text("01XXXXXXXXX / TRC20") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("wallet_account_input")
                        )

                        OutlinedTextField(
                            value = withdrawAmount,
                            onValueChange = { withdrawAmount = it },
                            label = { Text("Amount (৳)") },
                            placeholder = { Text("যেমন: 100") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("wallet_amount_input")
                        )

                        val minDisplay = if (state.walletMinWithdraw % 1.0 == 0.0) {
                            state.walletMinWithdraw.toInt().toString()
                        } else {
                            String.format(Locale.US, "%.2f", state.walletMinWithdraw)
                        }
                        Text(
                            text = "💡 সর্বনিম্ন উইথড্র পরিমাণ ৳ $minDisplay",
                            color = palette.secondaryText,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium
                        )

                        Button(
                            onClick = {
                                onSubmitWithdraw(selectedMethod, accountNumber, withdrawAmount)
                                withdrawAmount = ""
                            },
                            enabled = !state.isWalletBusy && !state.walletUserBlocked && selectedMethod.isNotBlank(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("wallet_withdraw_submit")
                        ) {
                            if (state.isWalletBusy) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text(
                                    text = "উইথড্র রিকোয়েস্ট পাঠান",
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }

                        // Withdraw History
                        if (state.walletWithdrawHistory.isNotEmpty()) {
                            Text(
                                text = "Recent Withdraw History",
                                color = palette.primaryText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            state.walletWithdrawHistory.forEach { item ->
                                val statusColor = when (item.status.uppercase()) {
                                    "APPROVED" -> Color(0xFF10B981)
                                    "REJECTED" -> Color(0xFFEF4444)
                                    else -> Color(0xFFF59E0B)
                                }
                                Surface(
                                    color = palette.inputBackground,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, palette.inputBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${item.paymentMethod} • ${item.accountNumber}",
                                                color = palette.primaryText,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "৳ ${String.format(Locale.US, "%.2f", item.amount)}",
                                                color = palette.secondaryText,
                                                fontSize = 11.5.sp
                                            )
                                        }
                                        Surface(
                                            color = statusColor.copy(alpha = 0.16f),
                                            shape = RoundedCornerShape(7.dp)
                                        ) {
                                            Text(
                                                text = item.status,
                                                color = statusColor,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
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
    }
}

@Composable
fun WalletStartupAuthScreen(
    state: MainUiState,
    onLoginOrRegister: (String, String, Boolean) -> Unit,
    onOpenTelegram: () -> Unit = {}
) {
    val palette = LocalRcPalette.current
    var isSignUpMode by remember { mutableStateOf(false) }
    var usernameInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFA020617))
            .clickable(enabled = true, onClick = {})
            .padding(20.dp)
            .testTag("wallet_startup_auth_screen"),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp),
            shape = RoundedCornerShape(22.dp),
            color = palette.dialogBackground,
            border = BorderStroke(1.3.dp, Color(0xFF10B981).copy(alpha = 0.5f)),
            tonalElevation = 10.dp,
            shadowElevation = 18.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF064E3B)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = "Login Required",
                            tint = Color(0xFF34D399),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (state.agentName.isNotBlank()) "${state.agentName} • অ্যাকাউন্ট লগইন" else "ইউজার লগইন / সাইনআপ",
                            color = palette.primaryText,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "অ্যাপ ব্যবহার করতে আপনার ইউজার অ্যাকাউন্টে লগইন অথবা সাইনআপ করুন (লগআউট না করা পর্যন্ত লগইন থাকবে)।",
                            color = palette.secondaryText,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp
                        )
                    }
                }

                if (state.walletStatusMsg.isNotBlank()) {
                    Surface(
                        color = if (state.walletStatusMsg.startsWith("❌")) Color(0xFFEF4444).copy(alpha = 0.16f)
                        else Color(0xFF10B981).copy(alpha = 0.16f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = state.walletStatusMsg,
                            color = palette.primaryText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { isSignUpMode = false },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (!isSignUpMode) Color(0xFF059669) else palette.inputBackground,
                            contentColor = if (!isSignUpMode) Color.White else palette.primaryText
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("startup_tab_login")
                    ) {
                        Text("Login", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = { isSignUpMode = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isSignUpMode) Color(0xFF0284C7) else palette.inputBackground,
                            contentColor = if (isSignUpMode) Color.White else palette.primaryText
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("startup_tab_signup")
                    ) {
                        Text("Sign Up", fontWeight = FontWeight.Bold)
                    }
                }

                OutlinedTextField(
                    value = usernameInput,
                    onValueChange = { usernameInput = it },
                    label = { Text("Username") },
                    placeholder = { Text("যেমন: rahim01") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("startup_username_input")
                )

                OutlinedTextField(
                    value = passwordInput,
                    onValueChange = { passwordInput = it },
                    label = { Text("Password") },
                    placeholder = { Text("কমপক্ষে ৪ অক্ষর") },
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(
                            onClick = { showPassword = !showPassword },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = "Toggle password visibility"
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("startup_password_input")
                )

                Button(
                    onClick = { onLoginOrRegister(usernameInput, passwordInput, isSignUpMode) },
                    enabled = !state.isWalletBusy,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("startup_auth_submit")
                ) {
                    if (state.isWalletBusy) {
                        CircularProgressIndicator(
                            color = Color.White,
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(
                            text = if (isSignUpMode) "Sign Up & Open App" else "Login & Open App",
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }

                if (state.telegramChannelUrl.isNotBlank()) {
                    OutlinedButton(
                        onClick = onOpenTelegram,
                        shape = RoundedCornerShape(11.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("startup_telegram_button")
                    ) {
                        Text("Join Telegram Channel", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun AppUpdatePromptDialog(
    updateDoc: AppUpdateDoc,
    downloadState: UpdateDownloadState,
    onStartUpdate: () -> Unit,
    onInstallReady: () -> Unit,
    onDismissLater: () -> Unit
) {
    val palette = LocalRcPalette.current
    Dialog(
        onDismissRequest = { if (!updateDoc.mandatory) onDismissLater() },
        properties = DialogProperties(
            dismissOnBackPress = !updateDoc.mandatory,
            dismissOnClickOutside = !updateDoc.mandatory,
            usePlatformDefaultWidth = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 440.dp)
                .testTag("dialog_app_update"),
            shape = RoundedCornerShape(22.dp),
            color = palette.dialogBackground,
            border = BorderStroke(1.3.dp, Color(0xFF0EA5E9).copy(alpha = 0.6f)),
            tonalElevation = 10.dp,
            shadowElevation = 18.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF0F2537)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SystemUpdate,
                            contentDescription = "App Update Available",
                            tint = Color(0xFF38BDF8),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "নতুন আপডেট পাওয়া গেছে (v${updateDoc.versionName.ifBlank { updateDoc.versionCode.toString() }})",
                            color = palette.primaryText,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "Apps টা Update আসছে দয়া করে Update batton এ চাপুন এবং update করুন",
                            color = palette.secondaryText,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp
                        )
                    }
                }

                if (updateDoc.notes.isNotBlank()) {
                    Surface(
                        color = palette.inputBackground,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, palette.inputBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = updateDoc.notes,
                            color = palette.primaryText,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                when (downloadState) {
                    is UpdateDownloadState.Downloading -> {
                        val frac = (downloadState.progressPercent.coerceIn(0, 100)) / 100f
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            LinearProgressIndicator(
                                progress = { frac },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                            Text(
                                text = "⏳ আপডেট ডাউনলোড হচ্ছে: ${downloadState.progressPercent}%",
                                color = Color(0xFF38BDF8),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    is UpdateDownloadState.ReadyToInstall -> {
                        Text(
                            text = "✅ আপডেট ফাইল ডাউনলোড সম্পন্ন! ইনস্টল করতে নিচের বাটনে চাপুন।",
                            color = Color(0xFF10B981),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    is UpdateDownloadState.Error -> {
                        Text(
                            text = "❌ ${downloadState.message}",
                            color = Color(0xFFEF4444),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    UpdateDownloadState.Idle -> Unit
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!updateDoc.mandatory) {
                        OutlinedButton(
                            onClick = onDismissLater,
                            shape = RoundedCornerShape(11.dp),
                            modifier = Modifier
                                .weight(0.8f)
                                .height(48.dp)
                                .testTag("btn_update_later")
                        ) {
                            Text("Later", fontWeight = FontWeight.Bold)
                        }
                    }
                    Button(
                        onClick = {
                            if (downloadState is UpdateDownloadState.ReadyToInstall) {
                                onInstallReady()
                            } else {
                                onStartUpdate()
                            }
                        },
                        enabled = downloadState !is UpdateDownloadState.Downloading,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                        shape = RoundedCornerShape(11.dp),
                        modifier = Modifier
                            .weight(1.4f)
                            .height(48.dp)
                            .testTag("btn_update_now")
                    ) {
                        Text(
                            text = when (downloadState) {
                                is UpdateDownloadState.Downloading -> "Downloading..."
                                is UpdateDownloadState.ReadyToInstall -> "Install Update"
                                is UpdateDownloadState.Error -> "Retry Update"
                                UpdateDownloadState.Idle -> "Update"
                            },
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}


