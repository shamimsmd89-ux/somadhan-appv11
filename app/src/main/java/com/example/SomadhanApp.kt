package com.example

import android.app.Application
import android.util.Log
import com.example.data.repository.FirebaseSyncManager
import com.example.util.OtpService
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class SomadhanApp : Application() {
    override fun onCreate() {
        super.onCreate()
        OtpService.init(this)
        initializeFirebase()
        warmUpFirestoreAuth()
    }

    private fun initializeFirebase() {
        try {
            // With app/google-services.json present, the google-services Gradle
            // plugin generates the resources Firebase needs, and the Firebase
            // Android SDK auto-initializes via its own ContentProvider on
            // process start. Calling initializeApp() here is a safe no-op if
            // that already happened, and guarantees FirebaseApp.getInstance()
            // is ready before any Firestore code (e.g. FirebaseSyncManager)
            // runs, regardless of provider ordering.
            if (FirebaseApp.getApps(this).isEmpty()) {
                FirebaseApp.initializeApp(this)
            }
            val projectId = FirebaseApp.getInstance().options.projectId
            Log.d("SomadhanApp", "FirebaseApp ready (project: $projectId)")
        } catch (e: Throwable) {
            // If this ever fails (e.g. google-services.json missing/misconfigured
            // in a future build), the app falls back to offline-first Room mode
            // instead of crashing.
            Log.w("SomadhanApp", "FirebaseApp initialization failed, running offline-first: ${e.message}")
        }
    }

    // Firestore security rules require an authenticated session for every
    // read/write (see firestore.rules). Kick off anonymous sign-in as early
    // as possible so it's already done by the time any screen touches
    // Firestore. Safe to call every launch — Firebase Auth caches the
    // anonymous session locally, so this is a no-op after the first run.
    private fun warmUpFirestoreAuth() {
        CoroutineScope(Dispatchers.IO).launch {
            FirebaseSyncManager.ensureFirestoreAuthReady()
        }
    }
}
