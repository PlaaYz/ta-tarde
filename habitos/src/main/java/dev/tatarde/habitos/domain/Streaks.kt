package dev.tatarde.habitos.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** BUILD = do it every day (mark done). QUIT = stay away from it (mark a slip). */
enum class HabitType { BUILD, QUIT }

data class StreakInfo(val current: Int, val best: Int, val total: Int)

object Streaks {
    /**
     * BUILD: consecutive done days ending today, or ending yesterday while today is still open.
     * [dates] are the days marked done.
     */
    fun build(dates: Set<LocalDate>, today: LocalDate): StreakInfo {
        var d = if (today in dates) today else today.minusDays(1)
        var current = 0
        while (d in dates) { current++; d = d.minusDays(1) }

        var best = 0
        var run = 0
        var prev: LocalDate? = null
        for (x in dates.filter { !it.isAfter(today) }.sorted()) {
            run = if (prev != null && x == prev.plusDays(1)) run + 1 else 1
            best = maxOf(best, run)
            prev = x
        }
        return StreakInfo(current, best, dates.count { !it.isAfter(today) })
    }

    /**
     * QUIT: whole days clean since the last slip (or since [start]). A slip today → 0.
     * [dates] are the days he slipped. total = number of slips.
     */
    fun quit(dates: Set<LocalDate>, start: LocalDate, today: LocalDate): StreakInfo {
        val slips = dates.filter { !it.isAfter(today) && !it.isBefore(start) }.sorted()
        val current = days(slips.lastOrNull() ?: start, today)

        // longest clean stretch: from start to first slip, between slips, last slip to today
        var best = 0
        var from = start
        for (s in slips) {
            best = maxOf(best, days(from, s))
            from = s
        }
        best = maxOf(best, days(from, today))
        return StreakInfo(current, best, slips.size)
    }

    private fun days(a: LocalDate, b: LocalDate) = ChronoUnit.DAYS.between(a, b).toInt().coerceAtLeast(0)
}
