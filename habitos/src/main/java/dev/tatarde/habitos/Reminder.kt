package dev.tatarde.habitos

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dev.tatarde.habitos.data.HabitDb
import dev.tatarde.habitos.data.Prefs
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

object Reminder {
    private const val WORK = "habit_reminder"
    private const val CHANNEL = "reminder"

    fun schedule(ctx: Context, reset: Boolean = false) {
        val p = Prefs(ctx)
        val now = LocalDateTime.now()
        var next = now.withHour(p.hour).withMinute(p.minute).withSecond(0).withNano(0)
        if (!next.isAfter(now)) next = next.plusDays(1)
        val req = PeriodicWorkRequestBuilder<ReminderWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(Duration.between(now, next).toMinutes(), TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(
            WORK,
            if (reset) ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE else ExistingPeriodicWorkPolicy.KEEP,
            req,
        )
    }

    fun createChannel(ctx: Context) {
        ctx.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "Lembrete do dia", NotificationManager.IMPORTANCE_DEFAULT),
        )
    }

    fun show(ctx: Context, pending: List<String>) {
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) return
        createChannel(ctx)
        val open = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle(if (pending.size == 1) "Falta 1 hábito hoje" else "Faltam ${pending.size} hábitos hoje")
            .setContentText(pending.joinToString(", "))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(ctx).notify(1, n)
    }
}

class ReminderWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val p = Prefs(applicationContext)
        // Doze can push the job late; past midnight the day is over, stay quiet
        if (LocalTime.now().isBefore(LocalTime.of(p.hour, p.minute))) return Result.success()
        val dao = HabitDb.get(applicationContext).dao()
        val today = LocalDate.now().toString()
        val pending = dao.activeBuild().filter { dao.hasMark(it.id, today) == 0 }.map { it.name }
        if (pending.isNotEmpty()) Reminder.show(applicationContext, pending)
        return Result.success()
    }
}
