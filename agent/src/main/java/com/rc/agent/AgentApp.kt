package com.rc.agent

import android.app.Application
import com.google.firebase.FirebaseApp
import com.rc.agent.data.IntegrityGuard

class AgentApp : Application() {
    override fun onCreate() {
        super.onCreate()
        IntegrityGuard.verifyQuickOrCrash(this)
        try {
            FirebaseApp.initializeApp(this)
        } catch (_: Throwable) {}
    }
}
