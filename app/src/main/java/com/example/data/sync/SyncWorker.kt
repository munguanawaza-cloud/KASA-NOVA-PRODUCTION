package com.example.data.sync

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.example.core.CrashReporter
import com.example.data.local.KasaDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Background sync worker that monitors network status and uploads
 * pending sales, invoices, and installments to Firebase Firestore
 * as soon as internet connectivity is available (Offline-First).
 */
object SyncWorker {
    private const val TAG = "SyncWorker"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var syncJob: Job? = null
    private var isNetworkRegistered = false

    fun init(context: Context) {
        val appContext = context.applicationContext
        if (isNetworkRegistered) return

        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()

        try {
            cm.registerNetworkCallback(request, object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    CrashReporter.logBreadcrumb(TAG, "Network restored -> triggering SyncWorker")
                    enqueueSync(appContext)
                }

                override fun onLost(network: Network) {
                    CrashReporter.logBreadcrumb(TAG, "Network lost -> offline mode active")
                }
            })
            isNetworkRegistered = true
        } catch (e: Exception) {
            CrashReporter.logBreadcrumb(TAG, "Failed to register network callback: ${e.message}")
        }
    }

    fun enqueueSync(context: Context) {
        val appContext = context.applicationContext
        syncJob?.cancel()
        syncJob = scope.launch {
            try {
                val db = KasaDatabase.getInstance(appContext)
                val syncManager = FirebaseSyncManager(appContext, db)
                if (syncManager.isOnline()) {
                    CrashReporter.logBreadcrumb(TAG, "Syncing pending sales & data to Firestore...")
                    syncManager.syncPendingSales()
                }
            } catch (e: Exception) {
                CrashReporter.logBreadcrumb(TAG, "SyncWorker error: ${e.message}")
            }
        }
    }
}
