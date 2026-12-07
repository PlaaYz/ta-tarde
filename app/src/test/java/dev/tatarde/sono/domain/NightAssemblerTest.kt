package dev.tatarde.sono.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class NightAssemblerTest {
    private val zone = ZoneId.of("America/Sao_Paulo")

    private fun t(day: Int, h: Int, m: Int = 0): Long =
        LocalDateTime.of(2026, 12, day, h, m).atZone(zone).toInstant().toEpochMilli()

    /** samples every 10 min from [from] (inclusive) to [to] (exclusive) with given confidence */
    private fun run(from: Long, to: Long, conf: Int): List<ClassifySample> =
        generateSequence(from) { it + 10 * 60_000L }.takeWhile { it < to }
            .map { ClassifySample(it, conf, 1, 1) }.toList()

    @Test
    fun continuousSleepIsOneNight() {
        val s = run(t(7, 22), t(7, 23), 10) + run(t(7, 23), t(8, 7), 95) + run(t(8, 7), t(8, 8), 5)
        val nights = NightAssembler.derive(s, zone)
        assertEquals(1, nights.size)
        assertEquals(t(7, 23), nights[0].start)
        assertEquals(t(8, 7), nights[0].end)
        assertEquals(NightSource.DERIVED, nights[0].source)
    }

    @Test
    fun gapUnderAnHourIsSameNight() {
        val s = run(t(7, 23), t(8, 3), 90) + run(t(8, 3), t(8, 3, 20), 30) + run(t(8, 3, 20), t(8, 7), 90) +
            run(t(8, 7), t(8, 8), 5)
        val nights = NightAssembler.derive(s, zone)
        assertEquals(1, nights.size)
        assertEquals(t(7, 23), nights[0].start)
        assertEquals(t(8, 7), nights[0].end)
    }

    @Test
    fun shortSleepUnder30MinIgnored() {
        val s = run(t(7, 22), t(7, 23), 10) + run(t(7, 23), t(7, 23, 20), 90) + run(t(7, 23, 20), t(8, 1), 10)
        assertTrue(NightAssembler.derive(s, zone).isEmpty())
    }

    @Test
    fun afternoonNapIgnored() {
        val s = run(t(8, 14, 30), t(8, 15), 10) + run(t(8, 15), t(8, 16, 30), 95) + run(t(8, 16, 30), t(8, 17), 10)
        assertTrue(NightAssembler.derive(s, zone).isEmpty())
    }

    @Test
    fun twoSeparateNights() {
        val s = run(t(6, 23), t(7, 7), 90) + run(t(7, 7), t(7, 23), 10) + run(t(7, 23), t(8, 6), 90) +
            run(t(8, 6), t(8, 7), 10)
        val nights = NightAssembler.derive(s, zone)
        assertEquals(2, nights.size)
        assertEquals(LocalDate.of(2026, 12, 7), NightAssembler.nightDate(nights[0], zone))
        assertEquals(LocalDate.of(2026, 12, 8), NightAssembler.nightDate(nights[1], zone))
    }

    @Test
    fun manualBeatsApi() {
        val manual = NightSpan(t(7, 23), t(8, 7), NightSource.MANUAL)
        val api = NightSpan(t(7, 22), t(8, 6), NightSource.API)
        assertEquals(manual, NightAssembler.merge(manual, api))
    }

    @Test
    fun apiBeatsDerived() {
        val derived = NightSpan(t(7, 23), t(8, 7), NightSource.DERIVED)
        val api = NightSpan(t(7, 22), t(8, 6), NightSource.API)
        assertEquals(api, NightAssembler.merge(derived, api))
    }

    @Test
    fun derivedDoesNotReplaceApi() {
        val api = NightSpan(t(7, 22), t(8, 6), NightSource.API)
        val derived = NightSpan(t(7, 23), t(8, 7), NightSource.DERIVED)
        assertEquals(api, NightAssembler.merge(api, derived))
        assertEquals(derived, NightAssembler.merge(null, derived))
    }

    @Test
    fun nightDateIsWakeDate() {
        val span = NightSpan(t(7, 23, 30), t(8, 7), NightSource.API)
        assertEquals(LocalDate.of(2026, 12, 8), NightAssembler.nightDate(span, zone))
        val afterMidnight = NightSpan(t(8, 1, 30), t(8, 9), NightSource.API)
        assertEquals(LocalDate.of(2026, 12, 8), NightAssembler.nightDate(afterMidnight, zone))
    }
}
