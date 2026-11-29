package com.example.data.sync

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.R
import com.example.core.CrashReporter
import com.example.data.local.KasaDatabase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

/**
 * WorkManager CoroutineWorker for Offline-First synchronization with Firebase Firestore.
 * Reads unsynced local Room records via KasaDao.getAllUnsyncedData(), uploads them
 * to the configured Firestore database under authenticated shop/user scoping,
 * marks synced records via KasaDao.markAsSynced(), and retries automatically on failure.
 */
class SyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        lastSyncError = null
        return try {
            val database = KasaDatabase.getInstance(applicationContext)
            val syncManager = FirebaseSyncManager(applicationContext, database)

            // 1. Read unsynced sales & entities from local Room database
            val localData = database.kasaDao().getAllUnsyncedData()

            if (!syncManager.isOnline()) {
                val msg = "Appareil hors ligne (mode Room local)"
                lastSyncError = msg
                return Result.retry()
            }

            if (FirebaseApp.getApps(applicationContext).isEmpty()) {
                FirebaseApp.initializeApp(applicationContext)
            }
            val user = FirebaseAuth.getInstance().currentUser
            if (user == null) {
                val msg = "Connexion Google requise pour synchroniser."
                lastSyncError = msg
                return Result.retry()
            }

            val shopId = syncManager.getActiveShopId()
            if (shopId.isNullOrBlank()) {
                val msg = "Boutique non assignée. En attente d'approbation."
                lastSyncError = msg
                return Result.retry()
            }

            // 2. Upload all unsynced Room tables to Firebase Firestore
            val report = syncManager.syncPendingData().getOrThrow()

            // Ensure any remaining unsynced sales from getAllUnsyncedData() are uploaded & marked synced
            if (localData.isNotEmpty()) {
                val dbId = applicationContext.getString(R.string.firestore_database_id)
                val firestore = FirebaseFirestore.getInstance(dbId)
                for (item in localData) {
                    firestore.collection("shops").document(shopId)
                        .collection("sales").document("sale_${item.id}")
                        .set(
                            mapOf(
                                "userId" to user.uid,
                                "localId" to item.id,
                                "amount" to item.totalPrice,
                                "currency" to if (item.currency in listOf("USD", "CDF")) item.currency else "USD",
                                "customerId" to item.customerId,
                                "productId" to item.productId,
                                "customerName" to item.customerName.take(120),
                                "productName" to item.productName.take(120),
                                "customerSource" to item.customerSource.take(50),
                                "type" to item.type,
                                "quantity" to item.quantity,
                                "totalPrice" to item.totalPrice,
                                "profitAmount" to item.profitAmount,
                                "paidAmount" to item.paidAmount,
                                "remainingAmount" to item.remainingAmount,
                                "dueDate" to item.dueDate,
                                "signaturePath" to item.signaturePath.take(300),
                                "isGiveawayEntry" to item.isGiveawayEntry,
                                "dayKey" to item.dayKey,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                }
                // 3. Mark synced in Room
                database.kasaDao().markAsSynced()
            }

            lastSyncError = null
            Result.success(workDataOf(KEY_SYNCED_COUNT to report.totalSynced))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            lastSyncError = e.localizedMessage ?: "Erreur de synchronisation Firestore"
            CrashReporter.recordNonFatal(TAG, "SyncWorker doWork failed, scheduling retry", e)
            Result.retry()
        }
    }

    companion object {
        private const val TAG = "SyncWorker"
        const val WORK_NAME_AUTO = "kasa_nova_auto_sync"
        const val WORK_NAME_MANUAL = "kasa_nova_manual_sync"
        const val KEY_SYNCED_COUNT = "synced_count"

        @Volatile
        var lastSyncError: String? = null
            private set

        @Volatile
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
                        CrashReporter.logBreadcrumb(TAG, "Network restored -> enqueueing SyncWorker")
                        enqueueSync(appContext)
                    }

                    override fun onLost(network: Network) {
                        CrashReporter.logBreadcrumb(TAG, "Network lost -> offline Room mode active")
                    }
                })
                isNetworkRegistered = true
            } catch (e: Exception) {
                CrashReporter.logBreadcrumb(TAG, "Failed to register network callback: ${e.message}")
            }
        }

        fun enqueueSync(context: Context) {
            runCatching {
                val constraints = Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
                val workRequest = OneTimeWorkRequestBuilder<SyncWorker>()
                    .setConstraints(constraints)
                    .build()
                WorkManager.getInstance(context.applicationContext)
                    .enqueueUniqueWork(WORK_NAME_AUTO, ExistingWorkPolicy.REPLACE, workRequest)
            }.onFailure { err ->
                CrashReporter.logBreadcrumb(TAG, "enqueueSync failed: ${err.message}")
            }
        }

        fun enqueueImmediate(context: Context): OneTimeWorkRequest {
            val workRequest = OneTimeWorkRequestBuilder<SyncWorker>().build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork(WORK_NAME_MANUAL, ExistingWorkPolicy.REPLACE, workRequest)
            return workRequest
        }
    }
}
