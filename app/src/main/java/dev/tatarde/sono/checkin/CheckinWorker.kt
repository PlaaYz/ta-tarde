package dev.tatarde.sono.checkin

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dev.tatarde.sono.data.Prefs
import dev.tatarde.sono.data.Repository
import java.time.LocalDate
import java.time.LocalTime

class CheckinWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val repo = Repository(applicationContext)
        repo.pruneOld()

        // WorkManager can drift under Doze; never notify outside check-in time → 14:00
        val prefs = Prefs(applicationContext)
        val now = LocalTime.now()
        val from = LocalTime.of(prefs.checkinHour, prefs.checkinMinute)
        val inMorning = !now.isBefore(from) && now.isBefore(LocalTime.of(14, 0))

        if (inMorning && !repo.hasCheckin(LocalDate.now())) Notifications.showCheckin(applicationContext)
        return Result.success()
    }
}
