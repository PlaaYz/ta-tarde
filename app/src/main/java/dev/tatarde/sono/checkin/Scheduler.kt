package dev.tatarde.sono.checkin

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dev.tatarde.sono.data.Prefs
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

object Scheduler {
    private const val WORK = "morning_checkin"

    /** [reset] = true after he changes the time; otherwise keeps the existing schedule. */
    fun schedule(ctx: Context, reset: Boolean = false) {
        val prefs = Prefs(ctx)
        val now = LocalDateTime.now()
        var next = now.withHour(prefs.checkinHour).withMinute(prefs.checkinMinute).withSecond(0).withNano(0)
        if (!next.isAfter(now)) next = next.plusDays(1)
        val delay = Duration.between(now, next).toMinutes()

        val req = PeriodicWorkRequestBuilder<CheckinWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(delay, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(
            WORK,
            if (reset) ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE else ExistingPeriodicWorkPolicy.KEEP,
            req,
        )
    }
}
