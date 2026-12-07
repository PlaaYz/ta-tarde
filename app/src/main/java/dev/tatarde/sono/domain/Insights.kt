package dev.tatarde.sono.domain

import java.time.Instant
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

object Insights {
    const val MIN_NIGHTS = 7
    const val MIN_SIDE = 3

    fun compute(nights: List<NightSummary>, zone: ZoneId): Patterns? {
        if (nights.size < MIN_NIGHTS) return null

        val avgDuration = nights.map { it.durationMin }.average().roundToInt()

        // bedtime as minutes from noon, so 23:30 and 00:30 are 60 min apart
        val bed = nights.map {
            val t = Instant.ofEpochMilli(it.start).atZone(zone)
            ((t.hour * 60 + t.minute) - 720 + 1440) % 1440
        }
        val mean = bed.average()
        val spread = sqrt(bed.sumOf { (it - mean) * (it - mean) } / bed.size).roundToInt()

        val rated = nights.filter { it.rating != null }
        val effects = Habit.entries.mapNotNull { h ->
            val with = rated.filter { it.habits[h] == true }.map { it.rating!! }
            val without = rated.filter { it.habits[h] == false }.map { it.rating!! }
            if (with.size < MIN_SIDE || without.size < MIN_SIDE) null
            else HabitEffect(h, with.average(), without.average(), with.size, without.size)
        }.sortedByDescending { abs(it.withAvg - it.withoutAvg) }

        return Patterns(nights.size, avgDuration, spread, effects)
    }
}
