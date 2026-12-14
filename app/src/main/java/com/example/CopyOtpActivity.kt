package com.example

import android.app.Activity
import android.os.Bundle
import android.widget.Toast
import com.example.data.OtpManager
import com.example.data.copyToClipboard

/**
 * Transparent zero-UI activity used when a notification "Copy OTP" action is tapped on Android 10+
 * without active overlay permission, giving brief window focus so ClipboardManager.setPrimaryClip succeeds.
 */
class CopyOtpActivity : Activity() {

    private var handled = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent?.getStringExtra(CopyOtpReceiver.EXTRA_OTP_CODE).isNullOrBlank()) {
            finish()
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && !handled) {
            handled = true
            performCopyAndFinish()
        }
    }

    override fun onResume() {
        super.onResume()
        window?.decorView?.postDelayed({
            if (!handled) {
                handled = true
                performCopyAndFinish()
            }
        }, 60L)
    }

    private fun performCopyAndFinish() {
        val code = intent?.getStringExtra(CopyOtpReceiver.EXTRA_OTP_CODE)?.trim().orEmpty()
        if (code.isNotEmpty()) {
            val copied = copyToClipboard(this, "OTP_CODE", code, showToast = false)
            if (copied) {
                OtpManager.clearPendingAutoCopyOtp(this, code)
                Toast.makeText(this, "✅ OTP Copied: $code", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "OTP: $code", Toast.LENGTH_SHORT).show()
            }
        }
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }
}
