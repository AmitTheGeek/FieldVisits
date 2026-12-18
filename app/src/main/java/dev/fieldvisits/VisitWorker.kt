package dev.fieldvisits

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteException
import androidx.work.*
import kotlinx.coroutines.*
import java.util.concurrent.TimeUnit

class FieldApp : Application(), Configuration.Provider {
    override val workManagerConfiguration by lazy { Configuration.Builder().build() }
    val store by lazy { VisitStore(this) }

    override fun onCreate() {
        super.onCreate()
        // Repair any gap between committing a row and WorkManager persisting its job.
        CoroutineScope(Dispatchers.IO).launch {
            try {
                store.pendingIds().forEach(::schedule)
            } catch (e: SQLiteException) {
                android.util.Log.e("FieldVisits", "Cannot read queue", e)
            }
        }
    }

    fun schedule(id: String) {
        val work = OneTimeWorkRequestBuilder<VisitWorker>()
            .setInputData(workDataOf("visit" to id))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(this).enqueueUniqueWork("visit-$id", ExistingWorkPolicy.KEEP, work)
    }
}

class VisitWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val id = inputData.getString("visit") ?: return Result.failure()
        return try {
            when (deliver(id, (applicationContext as FieldApp).store)) {
                Delivery.Done -> Result.success()
                Delivery.Retry -> Result.retry()
            }
        } catch (_: SQLiteException) {
            Result.retry()
        }
    }
}
