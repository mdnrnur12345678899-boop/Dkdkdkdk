package com.rc.admin

import android.app.Application
import com.google.firebase.FirebaseApp

class AdminApp : Application() {
    override fun onCreate() {
        super.onCreate()
        if (FirebaseApp.getApps(this).isEmpty()) {
            FirebaseApp.initializeApp(this)
        }
    }
}
