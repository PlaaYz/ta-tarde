package dev.tatarde.sono

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.tatarde.sono.checkin.Notifications
import dev.tatarde.sono.checkin.Scheduler
import dev.tatarde.sono.data.CheckinEntity
import dev.tatarde.sono.data.NightRow
import dev.tatarde.sono.data.Prefs
import dev.tatarde.sono.data.Repository
import dev.tatarde.sono.domain.ClassifySample
import dev.tatarde.sono.domain.Insights
import dev.tatarde.sono.domain.Patterns
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = Repository(app)
    val prefs = Prefs(app)

    val nights: StateFlow<List<NightRow>> =
        repo.nights().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val checkins: StateFlow<Map<String, CheckinEntity>> =
        repo.checkins().stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val patterns: StateFlow<Patterns?> = nights
        .map { rows -> Insights.compute(rows.map { it.toSummary() }, ZoneId.systemDefault()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Classify samples around the latest night, for the chart. */
    val lastNightSamples: StateFlow<List<ClassifySample>> = nights
        .map { it.firstOrNull()?.span }
        .flatMapLatest { span ->
            if (span == null) flowOf(emptyList())
            else repo.samplesBetween(span.start - HOUR, span.end + HOUR)
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val checkinTime = MutableStateFlow(prefs.checkinHour to prefs.checkinMinute)

    fun saveCheckin(c: CheckinEntity) = viewModelScope.launch {
        repo.saveCheckin(c)
        Notifications.cancel(getApplication())
    }

    fun editNight(date: LocalDate, start: Long, end: Long) = viewModelScope.launch { repo.editNight(date, start, end) }

    fun wipe() = viewModelScope.launch { repo.wipe() }

    fun setCheckinTime(h: Int, m: Int) {
        prefs.checkinHour = h
        prefs.checkinMinute = m
        checkinTime.value = h to m
        Scheduler.schedule(getApplication(), reset = true)
    }

    private companion object {
        const val HOUR = 3_600_000L
    }
}
