package com.pacely.app.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.pacely.app.data.repository.StepRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.util.concurrent.TimeUnit

/**
 * Reads the hardware step counter every ~15 min so daily totals stay correct
 * (and roll over at midnight) even when the app is not open.
 */
@HiltWorker
class StepSyncWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val steps: StepRepository,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        if (!steps.hasStepSensor) return Result.success()
        runCatching { steps.syncOnce() }
        return Result.success()
    }

    companion object {
        private const val NAME = "step-sync"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<StepSyncWorker>(15, TimeUnit.MINUTES).build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
