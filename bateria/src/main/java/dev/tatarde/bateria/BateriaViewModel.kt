package dev.tatarde.bateria

import android.app.Application
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.tatarde.bateria.data.AppTotal
import dev.tatarde.bateria.data.BatteryDb
import dev.tatarde.bateria.data.Sampler
import dev.tatarde.bateria.domain.Interval
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

data class AppInfo(val label: String, val icon: Drawable?)

@OptIn(ExperimentalCoroutinesApi::class)
class BateriaViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = BatteryDb.get(app).dao()
    private val pm = app.packageManager
    private val day = 86_400_000L

    val now = MutableStateFlow(Sampler.read(app))
    val hasAccess = MutableStateFlow(Sampler.hasUsageAccess(app))

    /** Last 7 days of intervals. */
    val intervals: StateFlow<List<Interval>> =
        dao.observeSince(System.currentTimeMillis() - 7 * day).map { l -> l.map { it.toDomain() } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** true = last 24 h, false = last 7 days */
    val lastDay = MutableStateFlow(true)

    val apps: StateFlow<List<AppTotal>> = lastDay.flatMapLatest { d ->
        val to = System.currentTimeMillis()
        dao.observeApps(to - (if (d) day else 7 * day), to + day)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Last night's window: today 00:00 → 07:00 (or now, if earlier). Before 1 am, the previous night. */
    fun nightWindow(): Pair<Long, Long> {
        val z = ZoneId.systemDefault()
        val t = LocalTime.now()
        val date = if (t.isBefore(LocalTime.of(1, 0))) LocalDate.now().minusDays(1) else LocalDate.now()
        val from = date.atStartOfDay(z).toInstant().toEpochMilli()
        val seven = date.atTime(7, 0).atZone(z).toInstant().toEpochMilli()
        return from to minOf(seven, System.currentTimeMillis())
    }

    fun nightApps(from: Long, to: Long) = dao.observeApps(from, to)

    private val infoCache = HashMap<String, AppInfo>()
    fun info(pkg: String): AppInfo = infoCache.getOrPut(pkg) {
        try {
            val ai = pm.getApplicationInfo(pkg, 0)
            AppInfo(pm.getApplicationLabel(ai).toString(), pm.getApplicationIcon(ai))
        } catch (_: PackageManager.NameNotFoundException) {
            AppInfo(pkg, null)
        }
    }

    fun refresh() {
        val app = getApplication<Application>()
        hasAccess.value = Sampler.hasUsageAccess(app)
        now.value = Sampler.read(app)
        viewModelScope.launch { withContext(Dispatchers.IO) { Sampler.sample(app) } }
    }
}
