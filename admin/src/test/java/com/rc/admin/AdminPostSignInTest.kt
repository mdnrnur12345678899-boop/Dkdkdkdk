package com.rc.admin

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.firestore.FirebaseFirestore
import com.rc.admin.viewmodel.AdminViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AdminPostSignInTest {

    @Test
    fun firebaseOptionsFromResourceIncludesProjectIdAndRequiredFields() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val fromRes = FirebaseOptions.fromResource(context)
        assertNotNull("FirebaseOptions.fromResource must succeed", fromRes)
        assertFalse(
            "FirebaseOptions.fromResource(context).projectId must not be null/blank!",
            fromRes?.projectId.isNullOrBlank()
        )
        assertEquals("gen-lang-client-0844134901", fromRes?.projectId)
        assertFalse(fromRes?.applicationId.isNullOrBlank())
        assertFalse(fromRes?.apiKey.isNullOrBlank())
        assertFalse(fromRes?.gcmSenderId.isNullOrBlank())
        assertFalse(fromRes?.storageBucket.isNullOrBlank())
    }

    @Test
    fun firebaseInitProviderAndFirestoreWorkPostSignIn() {
        val appContext = ApplicationProvider.getApplicationContext<Application>()
        val app = FirebaseApp.getInstance()
        val projectId = app.options.projectId
        assertNotNull("FirebaseApp options.projectId must not be null after startup", projectId)
        assertFalse("FirebaseApp options.projectId must not be blank", projectId.isNullOrBlank())

        val dbId = appContext.getString(R.string.firestore_database_id)
        val firestore = FirebaseFirestore.getInstance(dbId)
        assertNotNull(firestore)

        // Simulate post-Google-Sign-In observation startup in AdminMainActivity
        val viewModel = AdminViewModel(appContext)
        viewModel.startObservingAgents("test_admin_uid_123")
        viewModel.stopObserving()
    }
}
