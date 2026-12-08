package dev.tatarde.habitos

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.tatarde.habitos.data.HabitDb
import dev.tatarde.habitos.data.HabitEntity
import dev.tatarde.habitos.data.MarkEntity
import dev.tatarde.habitos.data.Prefs
import dev.tatarde.habitos.domain.HabitType
import dev.tatarde.habitos.domain.StreakInfo
import dev.tatarde.habitos.domain.Streaks
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class HabitUi(
    val id: Long,
    val name: String,
    val type: HabitType,
    val start: LocalDate,
    val marks: Set<LocalDate>,
    val streak: StreakInfo,
) {
    val markedToday: Boolean get() = LocalDate.now() in marks
}

class HabitsViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = HabitDb.get(app).dao()
    val prefs = Prefs(app)

    /** Bumped when the app comes back to the front, so "today" rolls over after midnight. */
    private val today = MutableStateFlow(LocalDate.now())

    val habits: StateFlow<List<HabitUi>> =
        combine(dao.observeActive(), dao.observeMarks(), today) { hs, ms, t ->
            val byHabit = ms.groupBy({ it.habitId }, { LocalDate.parse(it.date) })
            hs.map { h ->
                val type = HabitType.valueOf(h.type)
                val start = LocalDate.parse(h.start)
                val marks = byHabit[h.id].orEmpty().toSet()
                val streak = if (type == HabitType.BUILD) Streaks.build(marks, t) else Streaks.quit(marks, start, t)
                HabitUi(h.id, h.name, type, start, marks, streak)
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val reminder = MutableStateFlow(prefs.hour to prefs.minute)

    fun refreshDay() { today.value = LocalDate.now() }

    fun add(name: String, type: HabitType) = viewModelScope.launch {
        dao.insert(HabitEntity(name = name.trim(), type = type.name, start = LocalDate.now().toString()))
    }

    fun rename(h: HabitUi, name: String) = viewModelScope.launch {
        dao.update(HabitEntity(h.id, name.trim(), h.type.name, h.start.toString()))
    }

    fun archive(h: HabitUi) = viewModelScope.launch {
        dao.update(HabitEntity(h.id, h.name, h.type.name, h.start.toString(), archived = true))
    }

    fun delete(h: HabitUi) = viewModelScope.launch {
        dao.deleteMarks(h.id)
        dao.delete(h.id)
    }

    /** Toggles the mark on [date]; future days are ignored. */
    fun toggle(h: HabitUi, date: LocalDate) = viewModelScope.launch {
        if (date.isAfter(LocalDate.now())) return@launch
        if (date in h.marks) dao.unmark(h.id, date.toString()) else dao.mark(MarkEntity(h.id, date.toString()))
    }

    fun setReminder(hour: Int, minute: Int) {
        prefs.hour = hour
        prefs.minute = minute
        reminder.value = hour to minute
        Reminder.schedule(getApplication(), reset = true)
    }
}
