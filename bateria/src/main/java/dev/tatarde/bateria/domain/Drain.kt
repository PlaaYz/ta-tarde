package dev.tatarde.bateria.domain

/** One stretch between two battery readings. */
data class Interval(
    val start: Long,
    val end: Long,
    val levelStart: Int,
    val levelEnd: Int,
    val charging: Boolean,
    val screenOnMs: Long,
) {
    val hours: Double get() = (end - start) / 3_600_000.0
    val drop: Int get() = (levelStart - levelEnd).coerceAtLeast(0)
    val screenFraction: Double get() = if (end > start) screenOnMs.toDouble() / (end - start) else 0.0
}

data class Rates(val screenOnPerHour: Double?, val screenOffPerHour: Double?)

data class NightReport(val drop: Int, val hours: Double, val chargedMeanwhile: Boolean)

object Drain {
    /** Mostly-off (< 10 % screen time) and mostly-on (> 70 %) stretches, ignoring charging. */
    fun rates(intervals: List<Interval>): Rates {
        fun rate(l: List<Interval>): Double? {
            val h = l.sumOf { it.hours }
            return if (h < 0.5) null else l.sumOf { it.drop } / h
        }
        val usable = intervals.filter { !it.charging && it.end > it.start }
        return Rates(
            screenOnPerHour = rate(usable.filter { it.screenFraction > 0.7 }),
            screenOffPerHour = rate(usable.filter { it.screenFraction < 0.1 }),
        )
    }

    /** Stretches whose middle falls inside [from, to). Null if there is no data. */
    fun night(intervals: List<Interval>, from: Long, to: Long): NightReport? {
        val inside = intervals.filter { (it.start + it.end) / 2 in from until to }
        if (inside.isEmpty()) return null
        val plugged = inside.any { it.charging }
        val unplugged = inside.filter { !it.charging }
        return NightReport(unplugged.sumOf { it.drop }, unplugged.sumOf { it.hours }, plugged)
    }
}
