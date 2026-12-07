package dev.tatarde.sono.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

object NightAssembler {
    const val ASLEEP_CONFIDENCE = 75
    const val MIN_SLEEP_MIN = 30
    const val MAX_GAP_MIN = 60

    /** A night's window runs 18:00 → 14:00; shifting by 10h puts the whole window on its end date. */
    private const val WINDOW_SHIFT_MS = 10 * 3_600_000L
    private const val MIN = 60_000L

    fun nightDate(span: NightSpan, zone: ZoneId): LocalDate = windowDate(span.start, zone)

    private fun windowDate(ts: Long, zone: ZoneId): LocalDate =
        Instant.ofEpochMilli(ts + WINDOW_SHIFT_MS).atZone(zone).toLocalDate()

    private fun inWindow(ts: Long, zone: ZoneId): Boolean {
        val h = Instant.ofEpochMilli(ts).atZone(zone).hour
        return h >= 18 || h < 14
    }

    fun derive(samples: List<ClassifySample>, zone: ZoneId): List<NightSpan> {
        val sorted = samples.sortedBy { it.ts }
        // 1. runs of consecutive asleep samples; a run ends at the first awake sample after it
        val runs = mutableListOf<LongArray>()
        var runStart = -1L
        var lastAsleep = -1L
        for (s in sorted) {
            val asleep = s.confidence >= ASLEEP_CONFIDENCE
            if (asleep) {
                if (runStart >= 0 && s.ts - lastAsleep > MAX_GAP_MIN * MIN) {
                    runs += longArrayOf(runStart, lastAsleep)
                    runStart = -1
                }
                if (runStart < 0) runStart = s.ts
                lastAsleep = s.ts
            } else if (runStart >= 0) {
                runs += longArrayOf(runStart, s.ts)
                runStart = -1
            }
        }
        if (runStart >= 0) runs += longArrayOf(runStart, lastAsleep)

        // 2. merge runs separated by short awakenings
        val merged = mutableListOf<LongArray>()
        for (r in runs) {
            val prev = merged.lastOrNull()
            if (prev != null && r[0] - prev[1] <= MAX_GAP_MIN * MIN) prev[1] = maxOf(prev[1], r[1])
            else merged += r.copyOf()
        }

        // 3. keep real sleeps inside the night window, one span per night
        return merged
            .filter { it[1] - it[0] >= MIN_SLEEP_MIN * MIN && inWindow(it[0], zone) }
            .groupBy { windowDate(it[0], zone) }
            .toSortedMap()
            .map { (_, spans) -> NightSpan(spans.minOf { it[0] }, spans.maxOf { it[1] }, NightSource.DERIVED) }
    }

    /** Higher-priority source wins; same source → newer value. Manual edits are never overwritten. */
    fun merge(existing: NightSpan?, incoming: NightSpan): NightSpan =
        if (existing == null || incoming.source >= existing.source) incoming else existing
}
