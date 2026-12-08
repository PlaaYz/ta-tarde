package dev.tatarde.habitos.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class StreaksTest {
    private val today = LocalDate.of(2026, 12, 8)
    private fun d(n: Long) = today.minusDays(n)

    @Test
    fun buildCountsRunEndingToday() {
        assertEquals(3, Streaks.build(setOf(d(0), d(1), d(2), d(4)), today).current)
    }

    @Test
    fun buildKeepsYesterdayStreakWhileTodayIsOpen() {
        assertEquals(2, Streaks.build(setOf(d(1), d(2)), today).current)
    }

    @Test
    fun buildBrokenWhenYesterdayMissed() {
        assertEquals(0, Streaks.build(setOf(d(2), d(3)), today).current)
    }

    @Test
    fun buildBestAndTotal() {
        val s = Streaks.build(setOf(d(0), d(5), d(6), d(7), d(8), d(10)), today)
        assertEquals(1, s.current)
        assertEquals(4, s.best)
        assertEquals(6, s.total)
    }

    @Test
    fun buildIgnoresFutureDates() {
        val s = Streaks.build(setOf(today.plusDays(1), d(0)), today)
        assertEquals(1, s.current)
        assertEquals(1, s.total)
    }

    @Test
    fun quitCountsDaysSinceStart() {
        assertEquals(StreakInfo(10, 10, 0), Streaks.quit(emptySet(), d(10), today))
    }

    @Test
    fun quitResetsOnSlip() {
        val s = Streaks.quit(setOf(d(3)), d(20), today)
        assertEquals(3, s.current)
        assertEquals(17, s.best)
        assertEquals(1, s.total)
    }

    @Test
    fun quitSlipTodayIsZero() {
        assertEquals(0, Streaks.quit(setOf(today), d(5), today).current)
    }

    @Test
    fun quitIgnoresSlipsBeforeStart() {
        assertEquals(StreakInfo(5, 5, 0), Streaks.quit(setOf(d(9)), d(5), today))
    }
}
