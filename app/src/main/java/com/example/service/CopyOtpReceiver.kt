package com.example

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.example.data.OtpManager
import com.example.service.FloatingOverlayManager

class CopyOtpReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val code = intent?.getStringExtra(EXTRA_OTP_CODE)?.trim() ?: return
        if (code.isEmpty()) return
        val pendingResult = goAsync()
        FloatingOverlayManager.copyTextFromBackground(
            context = context,
            label = "OTP_CODE",
            value = code,
            showToastMsg = false
        ) { copied ->
            try {
                if (copied) {
                    OtpManager.clearPendingAutoCopyOtp(context, code)
                    Toast.makeText(context, "✅ OTP Copied: $code", Toast.LENGTH_SHORT).show()
                }
            } finally {
                try { pendingResult.finish() } catch (_: Throwable) {}
            }
        }
    }

    companion object {
        const val EXTRA_OTP_CODE = "extra_otp_code"
    }
}
