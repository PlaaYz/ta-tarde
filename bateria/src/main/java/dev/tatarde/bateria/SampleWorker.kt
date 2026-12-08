package dev.tatarde.bateria

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dev.tatarde.bateria.data.Sampler
import java.util.concurrent.TimeUnit

/** A few milliseconds of work every 30 min; Doze may stretch the gap at night, which is fine. */
class SampleWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        Sampler.sample(applicationContext)
        return Result.success()
    }

    companion object {
        fun schedule(ctx: Context) {
            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(
                "battery_sample",
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<SampleWorker>(30, TimeUnit.MINUTES).build(),
            )
        }
    }
}
