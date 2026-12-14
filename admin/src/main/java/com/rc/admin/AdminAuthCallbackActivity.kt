package com.rc.admin

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import com.rc.admin.data.AdminOAuthBridge

class AdminAuthCallbackActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleOAuthRedirectIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleOAuthRedirectIntent(intent)
    }

    private fun handleOAuthRedirectIntent(intent: Intent?) {
        AdminOAuthBridge.handleCallbackIntent(applicationContext, intent)
        val mainIntent = Intent(this, AdminMainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        startActivity(mainIntent)
        finish()
    }
}
