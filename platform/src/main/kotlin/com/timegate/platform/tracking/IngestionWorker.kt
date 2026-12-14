package com.timegate.platform.tracking

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.timegate.engine.ingest.IngestUsage
import java.util.concurrent.TimeUnit

/** Implemented by the Application, so this module needs no dependency injection library. */
interface IngestionHost {
    val ingestUsage: IngestUsage
}

class IngestionWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        (applicationContext as IngestionHost).ingestUsage()
        return Result.success()
    }

    companion object {
        private const val PERIODIC = "usage-ingestion"
        private const val NOW = "usage-ingestion-now"
        private const val PERIOD_MINUTES = 15L

        /** Safe to call repeatedly: keeps the periodic job and runs one ingestion now. */
        fun schedule(context: Context) {
            val work = WorkManager.getInstance(context)
            work.enqueueUniquePeriodicWork(
                PERIODIC,
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<IngestionWorker>(PERIOD_MINUTES, TimeUnit.MINUTES).build(),
            )
            work.enqueueUniqueWork(NOW, ExistingWorkPolicy.KEEP, OneTimeWorkRequestBuilder<IngestionWorker>().build())
        }
    }
}
