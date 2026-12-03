package com.example

import android.app.Application
import android.util.Log
import com.example.core.CrashReporter
import com.example.core.configureAppCheck
import com.google.firebase.FirebaseApp
import java.io.File

class KasaApplication : Application() {
    override fun onCreate() {
        super.onCreate()

        // App Check MUST be installed before any Firebase product SDK is touched.
        // FirebaseInitProvider may have created the FirebaseApp already; the
        // provider factory is still installed here before app services start.
        configureAppCheck(this)

        val firebaseApp = runCatching {
            FirebaseApp.getApps(this).firstOrNull() ?: FirebaseApp.initializeApp(this)
        }.onFailure { error ->
            Log.e("KasaApplication", "Firebase initialization failed", error)
        }.getOrNull()

        if (firebaseApp == null) {
            Log.e(
                "KasaApplication",
                "Firebase is not configured. Firebase-backed features (AI, Auth, Firestore) are unavailable."
            )
        } else {
            Log.i("KasaApplication", "Firebase initialized for project: ${firebaseApp.options.projectId}")
        }

        // Initialize Firebase-dependent services only after App Check is configured.
        CrashReporter.init(this)
        com.example.data.sync.SyncWorker.init(this)

        val crashFile = File(filesDir, "crash.txt")
        val currentHandler = Thread.getDefaultUncaughtExceptionHandler()
        if (currentHandler !is CrashApplicationHandler) {
            Thread.setDefaultUncaughtExceptionHandler(CrashApplicationHandler(crashFile, currentHandler))
        }
    }
}

private class CrashApplicationHandler(
    private val crashFile: File,
    private val previousHandler: Thread.UncaughtExceptionHandler?
) : Thread.UncaughtExceptionHandler {
    override fun uncaughtException(thread: Thread, throwable: Throwable) {
        runCatching {
            android.util.Log.e("CrashApplicationHandler", "Uncaught exception", throwable)
            com.google.firebase.crashlytics.FirebaseCrashlytics.getInstance().recordException(throwable)
            crashFile.writeText(android.util.Log.getStackTraceString(throwable))
        }
        if (previousHandler != null) {
            previousHandler.uncaughtException(thread, throwable)
        } else {
            android.os.Process.killProcess(android.os.Process.myPid())
        }
    }
}
