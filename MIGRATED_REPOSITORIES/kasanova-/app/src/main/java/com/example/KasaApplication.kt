package com.example

import android.app.Application
import android.util.Log
import com.example.core.CrashReporter
import com.google.firebase.FirebaseApp
import java.io.File

class KasaApplication : Application() {
    override fun onCreate() {
        super.onCreate()

        // FirebaseInitProvider normally initializes Firebase before Application.onCreate().
        // Keep an explicit guarded fallback for environments where provider initialization
        // is unavailable, and do not access Firebase services before this point.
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
