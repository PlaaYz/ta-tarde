package dev.tatarde.bateria.data

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.PowerManager
import android.os.Process
import dev.tatarde.bateria.domain.Ev
import dev.tatarde.bateria.domain.EvType
import dev.tatarde.bateria.domain.Usage
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Reads the battery and folds the usage events since the last reading into one stored interval. */
object Sampler {
    const val RETENTION_DAYS = 14L
    private const val MIN_GAP_MS = 5 * 60_000L
    private val lock = Mutex()

    fun hasUsageAccess(ctx: Context): Boolean {
        val ops = ctx.getSystemService(AppOpsManager::class.java)
        return ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName) ==
            AppOpsManager.MODE_ALLOWED
    }

    data class Reading(val level: Int, val charging: Boolean, val screenOn: Boolean)

    fun read(ctx: Context): Reading {
        val bm = ctx.getSystemService(BatteryManager::class.java)
        val level = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        // sticky broadcast: no receiver is registered, this only reads the last value
        val st = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val plugged = (st?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0
        val screen = ctx.getSystemService(PowerManager::class.java).isInteractive
        return Reading(level, plugged, screen)
    }

    suspend fun sample(ctx: Context) = lock.withLock {
        val now = System.currentTimeMillis()
        val r = read(ctx)
        val prefs = ctx.getSharedPreferences("sampler", Context.MODE_PRIVATE)
        val lastTs = prefs.getLong("ts", 0)

        if (lastTs > 0 && now - lastTs < MIN_GAP_MS) return@withLock
        if (lastTs > 0) {
            val lastLevel = prefs.getInt("level", r.level)
            val lastScreen = prefs.getBoolean("screen", false)
            val lastCharging = prefs.getBoolean("charging", false)

            val use = if (hasUsageAccess(ctx)) Usage.aggregate(events(ctx, lastTs, now), lastTs, now, lastScreen)
            else null
            val screenOnMs = use?.screenOnMs ?: if (lastScreen) now - lastTs else 0L
            val charging = lastCharging || r.charging || r.level > lastLevel

            val dao = BatteryDb.get(ctx).dao()
            dao.insert(IntervalEntity(lastTs, now, lastLevel, r.level, charging, screenOnMs))
            use?.apps?.let { apps ->
                dao.insertApps(apps.map { (p, u) -> AppUseEntity(lastTs, p, u.fgMs, u.bgMs, u.bgScreenOffMs) })
            }
            val cutoff = now - RETENTION_DAYS * 86_400_000L
            dao.pruneIntervals(cutoff)
            dao.pruneApps(cutoff)
        }
        prefs.edit().putLong("ts", now).putInt("level", r.level)
            .putBoolean("screen", r.screenOn).putBoolean("charging", r.charging).apply()
    }

    private fun events(ctx: Context, from: Long, to: Long): List<Ev> {
        val usm = ctx.getSystemService(UsageStatsManager::class.java)
        val it = usm.queryEvents(from, to)
        val e = UsageEvents.Event()
        val out = ArrayList<Ev>()
        while (it.hasNextEvent()) {
            it.getNextEvent(e)
            val type = when (e.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> EvType.FG_START
                UsageEvents.Event.ACTIVITY_PAUSED -> EvType.FG_STOP
                UsageEvents.Event.FOREGROUND_SERVICE_START -> EvType.BG_START
                UsageEvents.Event.FOREGROUND_SERVICE_STOP -> EvType.BG_STOP
                UsageEvents.Event.SCREEN_INTERACTIVE -> EvType.SCREEN_ON
                UsageEvents.Event.SCREEN_NON_INTERACTIVE -> EvType.SCREEN_OFF
                else -> null
            } ?: continue
            out += Ev(e.timeStamp, e.packageName ?: "android", type, e.className ?: "")
        }
        return out
    }
}
