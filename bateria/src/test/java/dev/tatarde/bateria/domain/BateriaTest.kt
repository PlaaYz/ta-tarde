package dev.tatarde.bateria.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BateriaTest {
    private val m = 60_000L
    private val h = 60 * m

    @Test
    fun foregroundSessionInsideWindow() {
        val ev = listOf(Ev(10 * m, "a", EvType.FG_START, "A1"), Ev(25 * m, "a", EvType.FG_STOP, "A1"))
        assertEquals(15 * m, Usage.aggregate(ev, 0, h, true).apps.getValue("a").fgMs)
    }

    @Test
    fun stopWithoutStartCountsFromWindowStart() {
        val ev = listOf(Ev(20 * m, "a", EvType.FG_STOP, "A1"))
        assertEquals(20 * m, Usage.aggregate(ev, 0, h, true).apps.getValue("a").fgMs)
    }

    @Test
    fun startWithoutStopRunsToWindowEnd() {
        val ev = listOf(Ev(50 * m, "a", EvType.BG_START, "S"))
        assertEquals(10 * m, Usage.aggregate(ev, 0, h, false).apps.getValue("a").bgMs)
    }

    @Test
    fun parallelSessionsOfOneAppCountedOnce() {
        val ev = listOf(
            Ev(0, "a", EvType.BG_START, "S1"),
            Ev(10 * m, "a", EvType.BG_START, "S2"),
            Ev(20 * m, "a", EvType.BG_STOP, "S1"),
            Ev(30 * m, "a", EvType.BG_STOP, "S2"),
        )
        assertEquals(30 * m, Usage.aggregate(ev, 0, h, true).apps.getValue("a").bgMs)
    }

    @Test
    fun screenOnTimeAndBackgroundWhileOff() {
        val ev = listOf(
            Ev(0, "a", EvType.BG_START, "S"),
            Ev(20 * m, "android", EvType.SCREEN_OFF),
            Ev(40 * m, "android", EvType.SCREEN_ON),
            Ev(50 * m, "a", EvType.BG_STOP, "S"),
        )
        val w = Usage.aggregate(ev, 0, h, true)
        assertEquals(40 * m, w.screenOnMs)
        val a = w.apps.getValue("a")
        assertEquals(50 * m, a.bgMs)
        assertEquals(20 * m, a.bgScreenOffMs)
    }

    @Test
    fun noScreenEventsUsesInitialState() {
        assertEquals(0L, Usage.aggregate(emptyList(), 0, h, false).screenOnMs)
        assertEquals(h, Usage.aggregate(emptyList(), 0, h, true).screenOnMs)
    }

    @Test
    fun eventsOutsideWindowIgnored() {
        val ev = listOf(Ev(-5 * m, "a", EvType.FG_START, "A"), Ev(2 * h, "a", EvType.FG_STOP, "A"))
        assertTrue(Usage.aggregate(ev, 0, h, true).apps.isEmpty())
    }

    @Test
    fun ratesSplitByScreenAndSkipCharging() {
        val iv = listOf(
            Interval(0, h, 100, 98, false, 0),            // off: 2%/h
            Interval(h, 2 * h, 98, 96, false, 0),         // off
            Interval(2 * h, 3 * h, 96, 86, false, h),     // on: 10%/h
            Interval(3 * h, 4 * h, 86, 95, true, h),      // charging, ignored
            Interval(4 * h, 5 * h, 95, 90, false, h / 2), // mixed, ignored
        )
        val r = Drain.rates(iv)
        assertEquals(2.0, r.screenOffPerHour!!, 0.001)
        assertEquals(10.0, r.screenOnPerHour!!, 0.001)
    }

    @Test
    fun ratesNeedHalfAnHour() {
        assertNull(Drain.rates(listOf(Interval(0, 10 * m, 50, 49, false, 0))).screenOffPerHour)
    }

    @Test
    fun nightReport() {
        val iv = listOf(
            Interval(0, 3 * h, 80, 77, false, 0),
            Interval(3 * h, 7 * h, 77, 73, false, 0),
            Interval(9 * h, 10 * h, 73, 60, false, h), // after the window
        )
        val n = Drain.night(iv, 0, 7 * h)!!
        assertEquals(7, n.drop)
        assertEquals(7.0, n.hours, 0.001)
        assertEquals(false, n.chargedMeanwhile)
    }
}
