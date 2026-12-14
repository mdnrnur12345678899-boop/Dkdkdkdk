package com.example

import android.app.Application
import com.google.firebase.FirebaseApp
import java.io.File

class App : Application() {

    override fun onCreate() {
        com.example.data.IntegrityGuard.verifyQuickOrCrash(this)
        super.onCreate()
        try {
            if (FirebaseApp.getApps(this).isEmpty()) {
                FirebaseApp.initializeApp(this)
            }
        } catch (_: Throwable) {}
        try {
            val dataDir = applicationInfo?.dataDir
            if (!dataDir.isNullOrEmpty()) {
                val webViewDir = File(dataDir, "app_webview")
                if (webViewDir.isDirectory) {
                    listOf("variations_seed", "variations_seed_new", "variations_stamp").forEach { name ->
                        val f = File(webViewDir, name)
                        if (f.exists()) f.delete()
                    }
                }
            }
        } catch (_: Throwable) {}
    }
}
