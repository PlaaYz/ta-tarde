package dev.tatarde.sono.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class InsightsTest {
    private val zone = ZoneId.of("America/Sao_Paulo")

    private fun night(
        day: Int, bedH: Int, bedM: Int, durMin: Int, rating: Int?, habits: Map<Habit, Boolean> = emptyMap(),
    ): NightSummary {
        val bedDay = if (bedH < 12) day else day - 1
        val start = LocalDateTime.of(2026, 11, bedDay, bedH, bedM).atZone(zone).toInstant().toEpochMilli()
        return NightSummary(LocalDate.of(2026, 11, day), start, start + durMin * 60_000L, rating, habits)
    }

    @Test
    fun nullBelowSevenNights() {
        val n = (2..7).map { night(it, 23, 0, 420, 3) }
        assertNull(Insights.compute(n, zone))
    }

    @Test
    fun averageDuration() {
        val n = (2..8).map { night(it, 23, 0, if (it % 2 == 0) 360 else 480, 3) }
        // 4 x 360 + 3 x 480 = 2880 / 7 = 411.4
        assertEquals(411, Insights.compute(n, zone)!!.avgDurationMin)
    }

    @Test
    fun bedtimeSpreadAcrossMidnight() {
        val n = (2..8).map { if (it % 2 == 0) night(it, 23, 30, 420, 3) else night(it, 0, 30, 420, 3) }
        val p = Insights.compute(n, zone)!!
        // 4 at -30, 3 at +30 → mean -4.29, std ≈ 29.7
        assertTrue("spread was ${p.bedtimeSpreadMin}", p.bedtimeSpreadMin in 28..31)
    }

    @Test
    fun habitEffectComputed() {
        val with = (2..4).map { night(it, 23, 0, 420, 2, mapOf(Habit.CAFFEINE to true)) }
        val without = (5..8).map { night(it, 23, 0, 420, 4, mapOf(Habit.CAFFEINE to false)) }
        val e = Insights.compute(with + without, zone)!!.effects.single()
        assertEquals(Habit.CAFFEINE, e.habit)
        assertEquals(2.0, e.withAvg, 0.001)
        assertEquals(4.0, e.withoutAvg, 0.001)
        assertEquals(3, e.withN)
        assertEquals(4, e.withoutN)
    }

    @Test
    fun noComparisonWithoutBothSides() {
        val n = (2..9).map { night(it, 23, 0, 420, 3, mapOf(Habit.SCREEN to true)) }
        assertTrue(Insights.compute(n, zone)!!.effects.isEmpty())
    }

    @Test
    fun unratedNightsExcludedFromEffects() {
        val with = (2..4).map { night(it, 23, 0, 420, 2, mapOf(Habit.NAP to true)) } +
            night(5, 23, 0, 420, null, mapOf(Habit.NAP to true))
        val without = (6..9).map { night(it, 23, 0, 420, 4, mapOf(Habit.NAP to false)) }
        val p = Insights.compute(with + without, zone)
        assertNotNull(p)
        assertEquals(3, p!!.effects.single().withN)
        assertEquals(8, p.nights)
    }
}
