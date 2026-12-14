package com.example.service

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.example.OtpForegroundService
import com.example.data.DefaultNameBank
import com.example.data.TotpHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.Random
import kotlin.math.abs

class FloatingOverlayManager(private val context: Context) {

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val overlayScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private data class BubbleHolder(
        val key: String,
        val view: View,
        val badgeView: TextView,
        val labelView: TextView,
        val params: WindowManager.LayoutParams
    )

    private val activeBubbles = LinkedHashMap<String, BubbleHolder>()
    private var sheetOverlayView: View? = null
    private var phoneLockOverlayView: View? = null
    private val activePhoneShields = mutableListOf<View>()
    @Volatile
    private var phoneLockDesired: Boolean = false
    private var pendingShowPhoneLockRunnable: Runnable? = null
    private var pendingDismissPhoneLockRunnable: Runnable? = null
    private var isAppInForeground: Boolean = true
    @Volatile
    private var isRequestingNumber: Boolean = false
    @Volatile
    private var isTogglingProxy: Boolean = false

    init {
        activeInstance = this
    }

    fun setAppInForeground(inForeground: Boolean) {
        isAppInForeground = inForeground
        syncOverlays()
    }

    fun syncOverlays() {
        mainHandler.post {
            syncOverlaysOnMain()
        }
    }

    fun destroyAll() {
        if (activeInstance === this) {
            activeInstance = null
        }
        overlayScope.cancel()
        phoneLockDesired = false
        pendingShowPhoneLockRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingShowPhoneLockRunnable = null
        pendingDismissPhoneLockRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingDismissPhoneLockRunnable = null
        mainHandler.post {
            removeAllBubbles()
            dismissSheetOverlay()
            removeAllPhoneShieldsSync()
        }
    }

    private fun syncOverlaysOnMain() {
        val canDraw = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)
        if (!FbLiteAccessibilityService.isAutomationRunning.value || isAppInForeground || !canDraw) {
            dismissPhoneLockOverlay()
        }
        if (isAppInForeground || !canDraw) {
            removeAllBubbles()
            dismissSheetOverlay()
            return
        }

        val autoLiteLabel = when (val st = FbLiteAccessibilityService.statusText.value.ifBlank { "Auto" }) {
            "Auto Create", "Auto Lite" -> "Auto"
            else -> st
        }
        val proxyState = com.example.data.AppProxyEngine.runtimeState.value
        val proxyActive = proxyState.isConnected || proxyState.isEnabled
        val proxyLabel = when {
            proxyActive -> "PX ON"
            isTogglingProxy || proxyState.isAutoResolving -> "PX..."
            else -> "PX OFF"
        }
        val proxyAccent = when {
            proxyActive -> 0xFF10B981.toInt()
            isTogglingProxy || proxyState.isAutoResolving -> 0xFFF59E0B.toInt()
            else -> 0xFFEF4444.toInt()
        }
        val desired = listOf(
            BubbleSpec(
                key = KEY_FIRST_NAME,
                badgeText = "F",
                label = "F.Name",
                accentColor = 0xFF0EA5E9.toInt(),
                slotIndex = 0,
                enabled = sp.getBoolean(PREF_BUBBLE_FIRST_NAME, false)
            ),
            BubbleSpec(
                key = KEY_LAST_NAME,
                badgeText = "L",
                label = "L.Name",
                accentColor = 0xFF8B5CF6.toInt(),
                slotIndex = 1,
                enabled = sp.getBoolean(PREF_BUBBLE_LAST_NAME, false)
            ),
            BubbleSpec(
                key = KEY_GEN,
                badgeText = "2F",
                label = "Gen",
                accentColor = 0xFF10B981.toInt(),
                slotIndex = 2,
                enabled = sp.getBoolean(PREF_BUBBLE_GEN, false)
            ),
            BubbleSpec(
                key = KEY_SHEET,
                badgeText = "S",
                label = "Sheet",
                accentColor = 0xFFF59E0B.toInt(),
                slotIndex = 3,
                enabled = sp.getBoolean(PREF_BUBBLE_SHEET, false)
            ),
            BubbleSpec(
                key = KEY_NUMBER,
                badgeText = "#",
                label = if (isRequestingNumber) {
                    if (ExternalNumberAllocator.isCheckEnabled(context)) "Chk..." else "Get..."
                } else "Number",
                accentColor = 0xFFEC4899.toInt(),
                slotIndex = 4,
                enabled = sp.getBoolean(PREF_BUBBLE_NUMBER, false)
            ),
            BubbleSpec(
                key = KEY_AUTO_LITE,
                badgeText = "FB",
                label = autoLiteLabel,
                accentColor = if (FbLiteAccessibilityService.isAutomationRunning.value) 0xFF10B981.toInt() else 0xFF2563EB.toInt(),
                slotIndex = 5,
                enabled = sp.getBoolean(PREF_BUBBLE_AUTO_LITE, false)
            ),
            BubbleSpec(
                key = KEY_PROXY,
                badgeText = "PX",
                label = proxyLabel,
                accentColor = proxyAccent,
                slotIndex = 6,
                enabled = sp.getBoolean(PREF_BUBBLE_PROXY, false)
            )
        )

        desired.forEach { spec ->
            val existing = activeBubbles[spec.key]
            if (spec.enabled && existing == null) {
                addBubble(spec)
            } else if (!spec.enabled && existing != null) {
                removeBubble(spec.key)
                if (spec.key == KEY_SHEET) {
                    dismissSheetOverlay()
                }
            } else if (spec.enabled && existing != null && (spec.key == KEY_AUTO_LITE || spec.key == KEY_PROXY)) {
                existing.labelView.text = spec.label
                (existing.badgeView.background as? GradientDrawable)?.setColor(spec.accentColor)
                (existing.view.background as? GradientDrawable)?.setStroke(
                    dp(1.5f),
                    (spec.accentColor and 0x00FFFFFF) or 0xE6000000.toInt()
                )
            }
        }
    }

    private fun overlayWindowType(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun addBubble(spec: BubbleSpec) {
        val dm = context.resources.displayMetrics
        val screenW = dm.widthPixels.coerceAtLeast(dp(320))
        val screenH = dm.heightPixels.coerceAtLeast(dp(480))

        val defaultX = (screenW - dp(94)).coerceAtLeast(dp(6))
        val defaultY = (dp(150) + spec.slotIndex * dp(40)).coerceIn(0, (screenH - dp(44)).coerceAtLeast(0))

        val savedX = sp.getInt("overlay_pos_x_${spec.key}", defaultX).coerceIn(0, (screenW - dp(72)).coerceAtLeast(0))
        val savedY = sp.getInt("overlay_pos_y_${spec.key}", defaultY).coerceIn(0, (screenH - dp(40)).coerceAtLeast(0))

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = savedX
            y = savedY
        }

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(34)
            setPadding(dp(6), dp(4), dp(9), dp(4))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dpF(17f)
                setColor(0xEB0F172A.toInt())
                setStroke(dp(1.2f), (spec.accentColor and 0x00FFFFFF) or 0xE6000000.toInt())
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                elevation = dpF(6f)
            }
        }

        val badge = TextView(context).apply {
            text = spec.badgeText
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(spec.accentColor)
            }
            val size = dp(20)
            layoutParams = LinearLayout.LayoutParams(size, size).apply {
                marginEnd = dp(5)
            }
        }

        val labelView = TextView(context).apply {
            text = spec.label
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            typeface = Typeface.DEFAULT_BOLD
            maxLines = 1
        }

        container.addView(badge)
        container.addView(labelView)

        val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
        val tapSlop = maxOf(touchSlop, dp(14))
        var downRawX = 0f
        var downRawY = 0f
        var startX = 0
        var startY = 0
        var isDragging = false

        container.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    startX = params.x
                    startY = params.y
                    isDragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY
                    if (!isDragging && (abs(dx) > tapSlop || abs(dy) > tapSlop)) {
                        isDragging = true
                    }
                    if (isDragging) {
                        val metrics = context.resources.displayMetrics
                        val maxX = (metrics.widthPixels - v.width.coerceAtLeast(dp(90))).coerceAtLeast(0)
                        val maxY = (metrics.heightPixels - v.height.coerceAtLeast(dp(48))).coerceAtLeast(0)
                        params.x = (startX + dx.toInt()).coerceIn(0, maxX)
                        params.y = (startY + dy.toInt()).coerceIn(0, maxY)
                        try {
                            windowManager.updateViewLayout(v, params)
                        } catch (_: Throwable) {}
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (isDragging) {
                        sp.edit()
                            .putInt("overlay_pos_x_${spec.key}", params.x)
                            .putInt("overlay_pos_y_${spec.key}", params.y)
                            .apply()
                    } else {
                        onBubbleTapped(spec.key, v, params)
                    }
                    true
                }
                else -> false
            }
        }

        try {
            windowManager.addView(container, params)
            activeBubbles[spec.key] = BubbleHolder(spec.key, container, badge, labelView, params)
        } catch (_: Throwable) {}
    }

    private fun removeBubble(key: String) {
        val holder = activeBubbles.remove(key) ?: return
        try {
            windowManager.removeViewImmediate(holder.view)
        } catch (_: Throwable) {
            try {
                windowManager.removeView(holder.view)
            } catch (_: Throwable) {}
        }
    }

    private fun removeAllBubbles() {
        val keys = activeBubbles.keys.toList()
        keys.forEach { removeBubble(it) }
    }

    private fun onBubbleTapped(key: String, view: View, params: WindowManager.LayoutParams) {
        if (key == KEY_SHEET) {
            toggleSheetOverlay()
            return
        }
        if (key == KEY_NUMBER) {
            handleNumberTap()
            return
        }
        if (key == KEY_AUTO_LITE) {
            handleAutoLiteTap()
            return
        }
        if (key == KEY_PROXY) {
            handleProxyTap()
            return
        }

        var gainedTempFocus = false
        try {
            params.flags = params.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
            windowManager.updateViewLayout(view, params)
            view.requestFocus()
            gainedTempFocus = true
        } catch (_: Throwable) {}

        val delayMs = if (gainedTempFocus) 75L else 0L
        mainHandler.postDelayed({
            try {
                when (key) {
                    KEY_FIRST_NAME -> handleFirstNameTap()
                    KEY_LAST_NAME -> handleLastNameTap()
                    KEY_GEN -> handleGenTap()
                }
            } finally {
                if (activeBubbles.containsKey(key)) {
                    try {
                        params.flags = params.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        windowManager.updateViewLayout(view, params)
                    } catch (_: Throwable) {}
                }
            }
        }, delayMs)
    }

    private fun writeClipboardWithTempFocus(bubbleKey: String, clipLabel: String, value: String) {
        if (value.isEmpty()) return
        val holder = activeBubbles[bubbleKey]
        if (holder == null) {
            writeClipboard(clipLabel, value)
            return
        }
        var gainedTempFocus = false
        try {
            holder.params.flags = holder.params.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
            windowManager.updateViewLayout(holder.view, holder.params)
            holder.view.requestFocus()
            gainedTempFocus = true
        } catch (_: Throwable) {}

        val delayMs = if (gainedTempFocus) 75L else 0L
        mainHandler.postDelayed({
            try {
                writeClipboard(clipLabel, value)
            } finally {
                if (activeBubbles.containsKey(bubbleKey)) {
                    try {
                        holder.params.flags = holder.params.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        windowManager.updateViewLayout(holder.view, holder.params)
                    } catch (_: Throwable) {}
                }
            }
        }, delayMs)
    }

    private fun writeClipboard(label: String, value: String): Boolean {
        if (value.isEmpty()) return false
        return com.example.data.copyToClipboard(context, label, value, showToast = false)
    }

    fun copyViaTempFocus(
        label: String,
        value: String,
        showToastMsg: Boolean = false,
        onDone: ((Boolean) -> Unit)? = null
    ) {
        if (value.isEmpty()) {
            onDone?.invoke(false)
            return
        }
        mainHandler.post {
            if (writeClipboard(label, value)) {
                if (showToastMsg) {
                    Toast.makeText(context, "✅ Copied: $value", Toast.LENGTH_SHORT).show()
                }
                onDone?.invoke(true)
                return@post
            }
            val firstBubble = activeBubbles.values.firstOrNull()
            if (firstBubble != null) {
                var gained = false
                try {
                    firstBubble.params.flags = firstBubble.params.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
                    windowManager.updateViewLayout(firstBubble.view, firstBubble.params)
                    firstBubble.view.requestFocus()
                    gained = true
                } catch (_: Throwable) {}
                val delayMs = if (gained) 80L else 0L
                mainHandler.postDelayed({
                    var copied = false
                    try {
                        copied = writeClipboard(label, value)
                    } finally {
                        if (activeBubbles.containsKey(firstBubble.key)) {
                            try {
                                firstBubble.params.flags = firstBubble.params.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                                windowManager.updateViewLayout(firstBubble.view, firstBubble.params)
                            } catch (_: Throwable) {}
                        }
                    }
                    if (copied && showToastMsg) {
                        Toast.makeText(context, "✅ Copied: $value", Toast.LENGTH_SHORT).show()
                    }
                    onDone?.invoke(copied)
                }, delayMs)
            } else {
                copyUsingTransientOverlayView(context, label, value, showToastMsg, onDone)
            }
        }
    }

    private fun readClipboardText(): String {
        return try {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            if (clipboard?.hasPrimaryClip() == true) {
                clipboard.primaryClip?.getItemAt(0)?.text?.toString() ?: ""
            } else {
                ""
            }
        } catch (_: Throwable) {
            ""
        }
    }

    private fun showToast(msg: String) {
        mainHandler.post {
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }

    private fun handleFirstNameTap() {
        val gender = sp.getString("auto_create_gender_v1", "male") ?: "male"
        val persistentRange = sp.getString("persistent_range_input", "") ?: ""
        val idx = sp.getInt("bubble_name_idx", 0)
        val triple = DefaultNameBank.getName(gender, idx, persistentRange)
        sp.edit()
            .putInt("bubble_current_pair_idx", idx)
            .putInt("bubble_name_idx", idx + 1)
            .apply()
        writeClipboard("First Name", triple.first)
        showToast("First Name Copied: ${triple.first}")
    }

    private fun handleLastNameTap() {
        val gender = sp.getString("auto_create_gender_v1", "male") ?: "male"
        val persistentRange = sp.getString("persistent_range_input", "") ?: ""
        val pairIdx = sp.getInt("bubble_current_pair_idx", sp.getInt("bubble_name_idx", 0))
        val triple = DefaultNameBank.getName(gender, pairIdx, persistentRange)
        writeClipboard("Last Name", triple.second)
        showToast("Last Name Copied: ${triple.second}")
    }

    private fun handleGenTap() {
        val clipSecret = readClipboardText().replace(Regex("[\\s\\-]"), "").trim().uppercase()
        val isClipValidSecret = clipSecret.length >= 16 && clipSecret.matches(Regex("^[A-Z2-7]+=*$"))
        val storedSecret = (sp.getString(PREF_LAST_2FA_SECRET, "") ?: "")
            .replace(Regex("[\\s\\-]"), "")
            .trim()
            .uppercase()

        val activeSecret = when {
            isClipValidSecret -> clipSecret
            storedSecret.length >= 16 -> storedSecret
            else -> ""
        }

        if (activeSecret.isNotEmpty()) {
            try {
                val code = TotpHelper.generateTOTP(activeSecret)
                writeClipboard("2FA Code", code)
                showToast("Auth 2FA: $code")
                return
            } catch (_: Throwable) {}
        }

        val rndCode = String.format(Locale.US, "%06d", Random().nextInt(1000000))
        writeClipboard("Auth Code", rndCode)
        showToast("Auth Code: $rndCode")
    }

    private fun updateNumberBubbleLabel(text: String) {
        mainHandler.post {
            activeBubbles[KEY_NUMBER]?.labelView?.text = text
        }
    }

    private fun handleNumberTap() {
        if (isRequestingNumber) {
            showToast("⏳ নাম্বার রিকোয়েস্ট চলছে...")
            return
        }
        val route = ExternalNumberAllocator.resolveEffectiveRoute(context, ExternalNumberAllocator.getRawRange(context))
        val targetRid = route.targetRid
        if (targetRid.isEmpty()) {
            showToast("❌ অনুগ্রহ করে রেঞ্জ কোড লিখুন!")
            return
        }
        val apiKey = ExternalNumberAllocator.getApiKey(context, route.provider)
        if (apiKey.isEmpty() && !com.example.data.AgentLockManager.getConfig(context).isLocked) {
            showToast("⚠️ অনুগ্রহ করে Menu থেকে ${route.provider.displayName} API Key সেট করুন!")
            return
        }

        val isCheckEnabled = ExternalNumberAllocator.isCheckEnabled(context)
        isRequestingNumber = true
        updateNumberBubbleLabel(if (isCheckEnabled) "Chk..." else "Get...")
        if (!OtpForegroundService.hasBubbleNumberHandler()) {
            showToast(if (isCheckEnabled) "🔍 Checking & Getting ($targetRid)..." else "⏳ Requesting ($targetRid)...")
        }

        overlayScope.launch {
            try {
                when (val outcome = ExternalNumberAllocator.requestNumber(context)) {
                    is ExternalNumberOutcome.Success -> {
                        writeClipboardWithTempFocus(KEY_NUMBER, "FB_NUMBER", outcome.number)
                        if (!OtpForegroundService.hasBubbleNumberHandler()) {
                            val label = if (outcome.isCheckedFresh) "✅ Fresh: +${outcome.number}" else "✅ Number: +${outcome.number}"
                            showToast(label)
                        }
                    }
                    is ExternalNumberOutcome.Failure -> {
                        if (!OtpForegroundService.hasBubbleNumberHandler()) {
                            showToast(outcome.message)
                        }
                    }
                }
            } finally {
                isRequestingNumber = false
                updateNumberBubbleLabel("Number")
            }
        }
    }

    private fun handleAutoLiteTap() {
        if (!PermissionStatusHelper.isAccessibilityServiceEnabled(context)) {
            showToast("⚠️ Accessibility থেকে 'RC Tools Auto Create' চালু করুন!")
            try {
                val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            } catch (_: Throwable) {}
            return
        }
        val toggled = FbLiteAccessibilityService.toggleAutomation(context)
        if (!toggled) {
            showToast("⚠️ Accessibility Service সংযুক্ত হচ্ছে, আবার চাপ দিন")
        } else {
            val isNowRunning = FbLiteAccessibilityService.isAutomationRunning.value
            activeBubbles[KEY_AUTO_LITE]?.let { holder ->
                holder.labelView.text = when (val st = FbLiteAccessibilityService.statusText.value.ifBlank { "Auto" }) {
                    "Auto Create", "Auto Lite" -> "Auto"
                    else -> st
                }
                val accent = if (isNowRunning) 0xFF10B981.toInt() else 0xFF2563EB.toInt()
                (holder.badgeView.background as? GradientDrawable)?.setColor(accent)
                (holder.view.background as? GradientDrawable)?.setStroke(
                    dp(1.5f),
                    (accent and 0x00FFFFFF) or 0xE6000000.toInt()
                )
            }
        }
    }

    private fun handleProxyTap() {
        val current = com.example.data.AppProxyEngine.runtimeState.value
        if (current.isConnected || current.isEnabled) {
            com.example.data.AppProxyEngine.stop(context)
            showToast("🔌 Proxy: OFF")
            syncOverlays()
            return
        }
        if (isTogglingProxy || current.isAutoResolving) {
            showToast("⏳ Proxy কানেক্ট হচ্ছে...")
            return
        }
        val savedCandidate = current.activeProfile.takeIf { it.isValid }
            ?: current.savedProfiles.firstOrNull { it.isValid }
        if (savedCandidate != null) {
            val started = com.example.data.AppProxyEngine.start(context, savedCandidate, persist = true)
            if (started) {
                if (!FbLiteVpnService.isPermissionGranted(context)) {
                    showToast("🛡️ Proxy ON (অ্যাপ VPN-এর জন্য Permission দিন)")
                } else {
                    showToast("🛡️ Proxy ON: ${savedCandidate.host}:${savedCandidate.port}")
                }
            } else {
                showToast("❌ Proxy চালু করা যায়নি")
            }
            syncOverlays()
            return
        }

        isTogglingProxy = true
        activeBubbles[KEY_PROXY]?.let { holder ->
            holder.labelView.text = "PX..."
            (holder.badgeView.background as? GradientDrawable)?.setColor(0xFFF59E0B.toInt())
            (holder.view.background as? GradientDrawable)?.setStroke(dp(1.2f), 0xE6F59E0B.toInt())
        }
        showToast("🛡️ Connecting Proxy...")
        val phone = sp.getString("last_allocated_number_v1", "") ?: ""
        overlayScope.launch {
            try {
                val res = withTimeoutOrNull(8500L) {
                    com.example.data.AppProxyEngine.connectBestProxyForAgree(
                        context = context,
                        phoneNumber = phone,
                        fallbackCountryIso = ""
                    )
                }
                if (res?.connected == true) {
                    if (!FbLiteVpnService.isPermissionGranted(context)) {
                        showToast("🛡️ Proxy ON (অ্যাপ VPN-এর জন্য Permission দিন)")
                    } else {
                        showToast("🛡️ Proxy ON: ${res.flag} ${res.countryName}")
                    }
                } else {
                    showToast(res?.message?.ifBlank { "⚠️ কোনো Live Proxy পাওয়া যায়নি" } ?: "⚠️ Proxy কানেক্ট হয়নি")
                }
            } finally {
                isTogglingProxy = false
                syncOverlays()
            }
        }
    }

    private fun toggleSheetOverlay() {
        if (sheetOverlayView != null) {
            dismissSheetOverlay()
        } else {
            showSheetOverlay()
        }
    }

    private fun parseCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            if (ch == '"') {
                if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                    cur.append('"')
                    i++
                } else {
                    inQuotes = !inQuotes
                }
            } else if (ch == ',' && !inQuotes) {
                result.add(cur.toString().trim())
                cur.setLength(0)
            } else {
                cur.append(ch)
            }
            i++
        }
        result.add(cur.toString().trim())
        return result
    }

    private fun loadSheetModel(): Pair<Int, MutableList<MutableList<String>>> {
        val savedCols = sp.getInt(PREF_SHEET_COL_COUNT, 5).coerceAtLeast(1)
        val raw = sp.getString(PREF_SAVED_SHEET, "") ?: ""
        val parsed = mutableListOf<List<String>>()
        if (raw.isNotBlank()) {
            raw.trim().split("\n").filter { it.isNotBlank() }.forEach { line ->
                parsed.add(parseCsvLine(line))
            }
        }
        val maxParsedCols = parsed.maxOfOrNull { it.size } ?: 0
        val effectiveCols = maxOf(savedCols, maxParsedCols).coerceAtLeast(1)
        val rows = mutableListOf<MutableList<String>>()
        parsed.forEach { cols ->
            rows.add(MutableList(effectiveCols) { idx -> cols.getOrElse(idx) { "" } })
        }
        while (rows.size < 6) {
            rows.add(MutableList(effectiveCols) { "" })
        }
        return effectiveCols to rows
    }

    private fun saveSheetRows(rows: List<List<String>>, colCount: Int) {
        val safeCols = colCount.coerceAtLeast(1)
        val sb = StringBuilder()
        for (row in rows) {
            if (row.any { it.isNotBlank() }) {
                val formatted = (0 until safeCols).map { idx ->
                    val cell = row.getOrElse(idx) { "" }.trim().replace("\"", "\"\"")
                    if (cell.isEmpty()) "" else "\"$cell\""
                }
                sb.append(formatted.joinToString(",")).append("\n")
            }
        }
        sp.edit()
            .putString(PREF_SAVED_SHEET, sb.toString())
            .putInt(PREF_SHEET_COL_COUNT, safeCols)
            .apply()
        showToast("✅ Sheet Saved Successfully!")
    }

    private fun excelColumnLabel(index: Int): String {
        var n = index
        val sb = StringBuilder()
        while (n >= 0) {
            sb.insert(0, ('A' + (n % 26)))
            n = (n / 26) - 1
        }
        return sb.toString()
    }

    private fun showSheetOverlay() {
        val canDraw = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)
        if (!canDraw || sheetOverlayView != null) return

        val dm = context.resources.displayMetrics
        val sheetHeight = (dm.heightPixels * 0.54f).toInt().coerceAtLeast(dp(260))

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            sheetHeight,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM
            @Suppress("DEPRECATION")
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }

        val (initialCols, rowsData) = loadSheetModel()
        var colCount = initialCols
        val rowEditsList = mutableListOf<MutableList<EditText>>()

        val rootCard = object : LinearLayout(context) {
            override fun dispatchKeyEvent(event: KeyEvent?): Boolean {
                if (event?.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
                    dismissSheetOverlay()
                    return true
                }
                return super.dispatchKeyEvent(event)
            }
        }.apply {
            orientation = LinearLayout.VERTICAL
            isFocusableInTouchMode = true
            setPadding(dp(10), dp(10), dp(10), dp(10))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadii = floatArrayOf(dpF(20f), dpF(20f), dpF(20f), dpF(20f), 0f, 0f, 0f, 0f)
                setColor(0xFF0F172A.toInt())
                setStroke(dp(1.2f), 0x8C38BDF8.toInt())
            }
        }

        val topBar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(8)
            }
        }

        val titleCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val titleTv = TextView(context).apply {
            text = "📊 Sheet (A - ${excelColumnLabel(colCount - 1)})"
            setTextColor(0xFFF8FAFC.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.DEFAULT_BOLD
            maxLines = 1
        }
        val subTitleTv = TextView(context).apply {
            text = "${rowsData.size} Rows • $colCount Cols"
            setTextColor(0xFF94A3B8.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            maxLines = 1
        }
        titleCol.addView(titleTv)
        titleCol.addView(subTitleTv)
        topBar.addView(titleCol)

        fun updateSheetHeaderLabels() {
            titleTv.text = "📊 Sheet (A - ${excelColumnLabel(colCount - 1)})"
            subTitleTv.text = "${rowsData.size} Rows • $colCount Cols"
        }

        fun makeActionButton(label: String, bgColor: Int, textColor: Int = Color.WHITE): Button {
            return Button(context).apply {
                text = label
                isAllCaps = false
                setTextColor(textColor)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                typeface = Typeface.DEFAULT_BOLD
                minHeight = 0
                minimumHeight = 0
                minWidth = 0
                minimumWidth = 0
                setPadding(dp(9), dp(5), dp(9), dp(5))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dpF(9f)
                    setColor(bgColor)
                }
            }
        }

        val addColBtn = makeActionButton("+ Col", 0xFF7C3AED.toInt()).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                dp(34)
            ).apply { marginEnd = dp(5) }
        }
        val addRowBtn = makeActionButton("+ Row", 0xFF0284C7.toInt()).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                dp(34)
            ).apply { marginEnd = dp(5) }
        }
        val saveBtn = makeActionButton("SAVE", 0xFF059669.toInt()).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                dp(34)
            ).apply { marginEnd = dp(5) }
        }
        val closeBtn = makeActionButton("✕", 0xFF28151E.toInt(), 0xFFEF4444.toInt()).apply {
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
        }

        topBar.addView(addColBtn)
        topBar.addView(addRowBtn)
        topBar.addView(saveBtn)
        topBar.addView(closeBtn)
        rootCard.addView(topBar)

        val gridWrapper = FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            setPadding(dp(4), dp(4), dp(4), dp(4))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dpF(12f)
                setColor(0xFF111827.toInt())
                setStroke(dp(1f), 0xFF1E293B.toInt())
            }
        }

        val hScroll = HorizontalScrollView(context).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            isFillViewport = true
        }

        val gridColumn = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        val headerRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(6), dp(4), dp(6))
            setBackgroundColor(0xFF0B1324.toInt())
        }

        val vScroll = ScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                0,
                1f
            )
        }

        val rowsContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(4), dp(6), dp(4), dp(6))
        }

        val addMoreRowsBtn = makeActionButton("+ Add 3 More Rows", 0xFF132238.toInt(), 0xFF38BDF8.toInt()).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                dp(36)
            ).apply {
                topMargin = dp(4)
            }
        }

        fun syncCurrentEditsIntoModel() {
            rowEditsList.forEachIndexed { rIdx, editList ->
                if (rIdx < rowsData.size) {
                    val targetRow = rowsData[rIdx]
                    while (targetRow.size < colCount) targetRow.add("")
                    for (c in 0 until minOf(colCount, editList.size)) {
                        targetRow[c] = editList[c].text?.toString() ?: ""
                    }
                }
            }
        }

        lateinit var rebuildGridUi: () -> Unit

        fun addOneColumn() {
            syncCurrentEditsIntoModel()
            colCount++
            rowsData.forEach { row ->
                while (row.size < colCount) row.add("")
            }
            rebuildGridUi()
            hScroll.post { hScroll.fullScroll(View.FOCUS_RIGHT) }
        }

        fun removeOrClearColumn(colIdx: Int) {
            syncCurrentEditsIntoModel()
            if (colCount > 1) {
                rowsData.forEach { row ->
                    if (colIdx < row.size) row.removeAt(colIdx)
                }
                colCount--
            } else {
                rowsData.forEach { row ->
                    if (row.isNotEmpty()) row[0] = ""
                }
            }
            rebuildGridUi()
        }

        rebuildGridUi = {
            headerRow.removeAllViews()
            val cornerTv = TextView(context).apply {
                text = "#"
                setTextColor(0xFF94A3B8.toInt())
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(dp(36), LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = dp(5)
                }
            }
            headerRow.addView(cornerTv)

            for (cIdx in 0 until colCount) {
                val colPill = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(8), dp(4), dp(6), dp(4))
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = dpF(6f)
                        setColor(0x2438BDF8)
                        setStroke(dp(0.8f), 0x7338BDF8)
                    }
                    layoutParams = LinearLayout.LayoutParams(dp(148), LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                        marginEnd = dp(5)
                    }
                }
                val nameTv = TextView(context).apply {
                    text = excelColumnLabel(cIdx)
                    setTextColor(0xFF38BDF8.toInt())
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                    typeface = Typeface.DEFAULT_BOLD
                    gravity = Gravity.CENTER
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                }
                val removeColTv = TextView(context).apply {
                    text = "✕"
                    setTextColor(0xFFF87171.toInt())
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                    typeface = Typeface.DEFAULT_BOLD
                    gravity = Gravity.CENTER
                    setPadding(dp(6), dp(2), dp(6), dp(2))
                    setOnClickListener { removeOrClearColumn(cIdx) }
                }
                colPill.addView(nameTv)
                colPill.addView(removeColTv)
                headerRow.addView(colPill)
            }

            val headerAddColBtn = TextView(context).apply {
                text = "+"
                setTextColor(0xFFC4B5FD.toInt())
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dpF(6f)
                    setColor(0x337C3AED)
                    setStroke(dp(0.8f), 0x80A78BFA.toInt())
                }
                layoutParams = LinearLayout.LayoutParams(dp(34), dp(28))
                setOnClickListener { addOneColumn() }
            }
            headerRow.addView(headerAddColBtn)

            rowsContainer.removeAllViews()
            rowEditsList.clear()

            rowsData.forEachIndexed { rowIndex, rowValues ->
                while (rowValues.size < colCount) rowValues.add("")
                val rowLine = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        bottomMargin = dp(6)
                    }
                }

                val numBox = TextView(context).apply {
                    text = "${rowIndex + 1}"
                    setTextColor(0xFF94A3B8.toInt())
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                    typeface = Typeface.DEFAULT_BOLD
                    gravity = Gravity.CENTER
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = dpF(7f)
                        setColor(0xFF0F172A.toInt())
                        setStroke(dp(0.8f), 0xFF1E293B.toInt())
                    }
                    layoutParams = LinearLayout.LayoutParams(dp(36), dp(40)).apply {
                        marginEnd = dp(5)
                    }
                }
                rowLine.addView(numBox)

                val editsForRow = MutableList(colCount) { colIndex ->
                    val cellVal = rowValues.getOrElse(colIndex) { "" }
                    EditText(context).apply {
                        setText(cellVal)
                        hint = "----------"
                        setHintTextColor(0x6694A3B8)
                        setTextColor(0xFFF8FAFC.toInt())
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                        typeface = Typeface.MONOSPACE
                        isSingleLine = true
                        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                        setPadding(dp(8), dp(4), dp(8), dp(4))
                        background = GradientDrawable().apply {
                            shape = GradientDrawable.RECTANGLE
                            cornerRadius = dpF(7f)
                            setColor(0xFF090F1E.toInt())
                            setStroke(dp(1f), if (cellVal.isNotEmpty()) 0xA638BDF8.toInt() else 0xFF283548.toInt())
                        }
                        layoutParams = LinearLayout.LayoutParams(dp(148), dp(40)).apply {
                            marginEnd = dp(5)
                        }
                    }.also { rowLine.addView(it) }
                }
                rowEditsList.add(editsForRow)

                val delBtn = TextView(context).apply {
                    text = "✕"
                    setTextColor(0xFFF87171.toInt())
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                    typeface = Typeface.DEFAULT_BOLD
                    gravity = Gravity.CENTER
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = dpF(7f)
                        setColor(0x337F1D1D)
                    }
                    layoutParams = LinearLayout.LayoutParams(dp(34), dp(40))
                    setOnClickListener {
                        syncCurrentEditsIntoModel()
                        if (rowsData.size > 1) {
                            rowsData.removeAt(rowIndex)
                        } else {
                            rowsData[0] = MutableList(colCount) { "" }
                        }
                        rebuildGridUi()
                    }
                }
                rowLine.addView(delBtn)
                rowsContainer.addView(rowLine)
            }

            rowsContainer.addView(addMoreRowsBtn)
            updateSheetHeaderLabels()
        }

        addColBtn.setOnClickListener { addOneColumn() }

        addRowBtn.setOnClickListener {
            syncCurrentEditsIntoModel()
            rowsData.add(MutableList(colCount) { "" })
            rebuildGridUi()
            vScroll.post { vScroll.fullScroll(View.FOCUS_DOWN) }
        }

        addMoreRowsBtn.setOnClickListener {
            syncCurrentEditsIntoModel()
            repeat(3) { rowsData.add(MutableList(colCount) { "" }) }
            rebuildGridUi()
            vScroll.post { vScroll.fullScroll(View.FOCUS_DOWN) }
        }

        saveBtn.setOnClickListener {
            syncCurrentEditsIntoModel()
            saveSheetRows(rowsData, colCount)
            dismissSheetOverlay()
        }

        closeBtn.setOnClickListener {
            dismissSheetOverlay()
        }

        gridColumn.addView(headerRow)
        rebuildGridUi()
        vScroll.addView(rowsContainer)
        gridColumn.addView(vScroll)
        hScroll.addView(gridColumn)
        gridWrapper.addView(hScroll)
        rootCard.addView(gridWrapper)

        try {
            windowManager.addView(rootCard, params)
            sheetOverlayView = rootCard
        } catch (_: Throwable) {}
    }

    private fun dismissSheetOverlay() {
        val view = sheetOverlayView ?: return
        sheetOverlayView = null
        try {
            windowManager.removeViewImmediate(view)
        } catch (_: Throwable) {
            try {
                windowManager.removeView(view)
            } catch (_: Throwable) {}
        }
    }

    private fun removeAllPhoneShieldsSync() {
        val toRemove = ArrayList<View>(activePhoneShields.size + 1)
        phoneLockOverlayView?.let { toRemove.add(it) }
        toRemove.addAll(activePhoneShields)
        phoneLockOverlayView = null
        activePhoneShields.clear()
        for (v in toRemove.distinct()) {
            try {
                windowManager.removeViewImmediate(v)
            } catch (_: Throwable) {
                try {
                    windowManager.removeView(v)
                } catch (_: Throwable) {}
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    fun showPhoneLockOverlay(left: Int, top: Int, width: Int, height: Int) {
        phoneLockDesired = true
        pendingShowPhoneLockRunnable?.let { mainHandler.removeCallbacks(it) }
        val r = Runnable {
            if (!phoneLockDesired || isAppInForeground || !FbLiteAccessibilityService.isAutomationRunning.value) {
                removeAllPhoneShieldsSync()
                return@Runnable
            }
            val canDraw = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)
            if (!canDraw || width <= 40 || height <= 24) {
                removeAllPhoneShieldsSync()
                return@Runnable
            }

            val existing = phoneLockOverlayView
            if (existing != null && activePhoneShields.size == 1) {
                val p = existing.layoutParams as? WindowManager.LayoutParams
                if (p != null && p.x == left && p.y == top && p.width == width && p.height == height) {
                    return@Runnable
                }
            }
            removeAllPhoneShieldsSync()

            val params = WindowManager.LayoutParams(
                width,
                height.coerceAtLeast(dp(50)),
                overlayWindowType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = left
                y = top
            }

            val shield = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(10), dp(6), dp(10), dp(6))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dpF(10f)
                    setColor(0xFF0B1220.toInt())
                    setStroke(dp(1.5f), 0xFF38BDF8.toInt())
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    elevation = dpF(10f)
                }
                isClickable = true
                isFocusable = false
                setOnClickListener { }
                setOnTouchListener { _, _ -> true }
            }

            val title = TextView(context).apply {
                text = "🔒 Auto Number Shield Active"
                setTextColor(0xFF38BDF8.toInt())
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                maxLines = 1
            }
            val sub = TextView(context).apply {
                text = "Manual input disabled • Auto filling"
                setTextColor(0xFF94A3B8.toInt())
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                gravity = Gravity.CENTER
                maxLines = 1
            }
            shield.addView(title)
            shield.addView(sub)

            try {
                windowManager.addView(shield, params)
                phoneLockOverlayView = shield
                activePhoneShields.add(shield)
            } catch (_: Throwable) {}
        }
        pendingShowPhoneLockRunnable = r
        mainHandler.post(r)
    }

    fun dismissPhoneLockOverlay() {
        phoneLockDesired = false
        pendingShowPhoneLockRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingShowPhoneLockRunnable = null
        pendingDismissPhoneLockRunnable?.let { mainHandler.removeCallbacks(it) }
        val r = Runnable {
            removeAllPhoneShieldsSync()
        }
        pendingDismissPhoneLockRunnable = r
        if (Looper.myLooper() == Looper.getMainLooper()) {
            r.run()
        } else {
            mainHandler.postAtFrontOfQueue(r)
        }
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            context.resources.displayMetrics
        ).toInt()
    }

    private fun dp(value: Float): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value,
            context.resources.displayMetrics
        ).toInt()
    }

    private fun dpF(value: Float): Float {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value,
            context.resources.displayMetrics
        )
    }

    private data class BubbleSpec(
        val key: String,
        val badgeText: String,
        val label: String,
        val accentColor: Int,
        val slotIndex: Int,
        val enabled: Boolean
    )

    companion object {
        private const val PREF_NAME = "FBToolSecretStore"
        private const val PREF_SAVED_SHEET = "saved_excel_sheet_data_v12"
        private const val PREF_SHEET_COL_COUNT = "saved_excel_sheet_col_count_v1"
        private const val PREF_LAST_2FA_SECRET = "last_saved_2fa_secret_key"
        private const val PREF_BUBBLE_FIRST_NAME = "shortcut_bubble_firstname_v1"
        private const val PREF_BUBBLE_LAST_NAME = "shortcut_bubble_lastname_v1"
        private const val PREF_BUBBLE_GEN = "shortcut_bubble_gen_v1"
        private const val PREF_BUBBLE_SHEET = "shortcut_bubble_sheet_v1"
        private const val PREF_BUBBLE_NUMBER = "shortcut_bubble_number_v1"
        private const val PREF_BUBBLE_AUTO_LITE = "shortcut_bubble_autolite_v1"
        private const val PREF_BUBBLE_PROXY = "shortcut_bubble_proxy_v1"

        private const val KEY_FIRST_NAME = "firstname"
        private const val KEY_LAST_NAME = "lastname"
        private const val KEY_GEN = "gen"
        private const val KEY_SHEET = "sheet"
        private const val KEY_NUMBER = "number"
        private const val KEY_AUTO_LITE = "autolite"
        private const val KEY_PROXY = "proxy"

        @Volatile
        private var activeInstance: FloatingOverlayManager? = null

        fun notifyAutoLiteStateChanged(context: Context) {
            OtpForegroundService.syncBubbles(context)
        }

        fun notifyProxyStateChanged(context: Context) {
            val inst = activeInstance
            if (inst != null) {
                inst.syncOverlays()
            } else {
                val enabled = context.applicationContext
                    .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                    .getBoolean(PREF_BUBBLE_PROXY, false)
                if (enabled) {
                    OtpForegroundService.syncBubbles(context.applicationContext)
                }
            }
        }

        fun showPhoneInputLock(context: Context, left: Int, top: Int, width: Int, height: Int) {
            val inst = activeInstance
            if (inst != null) {
                inst.showPhoneLockOverlay(left, top, width, height)
            } else {
                OtpForegroundService.showPhoneLockOverlay(context, left, top, width, height)
            }
        }

        fun hidePhoneInputLock(context: Context) {
            val inst = activeInstance
            if (inst != null) {
                inst.dismissPhoneLockOverlay()
            } else {
                OtpForegroundService.hidePhoneLockOverlay(context)
            }
        }

        fun copyTextFromBackground(
            context: Context,
            label: String,
            value: String,
            showToastMsg: Boolean = false,
            onDone: ((Boolean) -> Unit)? = null
        ) {
            if (value.isEmpty()) {
                onDone?.invoke(false)
                return
            }
            val appCtx = context.applicationContext
            val inst = activeInstance
            if (inst != null) {
                inst.copyViaTempFocus(label, value, showToastMsg, onDone)
            } else {
                Handler(Looper.getMainLooper()).post {
                    if (com.example.data.copyToClipboard(appCtx, label, value, showToast = false)) {
                        if (showToastMsg) {
                            Toast.makeText(appCtx, "✅ Copied: $value", Toast.LENGTH_SHORT).show()
                        }
                        onDone?.invoke(true)
                    } else {
                        copyUsingTransientOverlayView(appCtx, label, value, showToastMsg, onDone)
                    }
                }
            }
        }

        private fun copyUsingTransientOverlayView(
            context: Context,
            label: String,
            value: String,
            showToastMsg: Boolean,
            onDone: ((Boolean) -> Unit)?
        ) {
            val canDraw = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)
            if (!canDraw) {
                onDone?.invoke(false)
                return
            }
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            if (wm == null) {
                onDone?.invoke(false)
                return
            }
            val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            }
            val params = WindowManager.LayoutParams(
                1,
                1,
                type,
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = 0
                y = 0
            }
            val focusProxy = View(context).apply {
                isFocusable = true
                isFocusableInTouchMode = true
            }
            var attached = false
            try {
                wm.addView(focusProxy, params)
                focusProxy.requestFocus()
                attached = true
            } catch (_: Throwable) {}

            if (!attached) {
                onDone?.invoke(false)
                return
            }

            Handler(Looper.getMainLooper()).postDelayed({
                val copied = try {
                    com.example.data.copyToClipboard(context, label, value, showToast = false)
                } finally {
                    try {
                        wm.removeViewImmediate(focusProxy)
                    } catch (_: Throwable) {
                        try { wm.removeView(focusProxy) } catch (_: Throwable) {}
                    }
                }
                if (copied && showToastMsg) {
                    Toast.makeText(context, "✅ Copied: $value", Toast.LENGTH_SHORT).show()
                }
                onDone?.invoke(copied)
            }, 90L)
        }
    }
}
