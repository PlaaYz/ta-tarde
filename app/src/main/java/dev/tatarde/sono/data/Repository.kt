package dev.tatarde.sono.data

import android.content.Context
import dev.tatarde.sono.domain.ClassifySample
import dev.tatarde.sono.domain.Habit
import dev.tatarde.sono.domain.NightAssembler
import dev.tatarde.sono.domain.NightSource
import dev.tatarde.sono.domain.NightSpan
import dev.tatarde.sono.domain.NightSummary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.ZoneId

class Repository(ctx: Context) {
    private val db = SonoDb.get(ctx)
    private val zone: ZoneId get() = ZoneId.systemDefault()

    suspend fun addClassify(samples: List<ClassifySample>) {
        if (samples.isEmpty()) return
        db.classify().insert(samples.map { ClassifyEventEntity(it.ts, it.confidence, it.motion, it.light) })
    }

    suspend fun addSegment(start: Long, end: Long) {
        if (end > start) upsert(NightSpan(start, end, NightSource.API))
    }

    /** Re-derive the last 36 h from classify samples; only fills nights the API or he hasn't set. */
    suspend fun rebuildDerived(now: Long = System.currentTimeMillis()) {
        val samples = db.classify().between(now - 36 * HOUR, now + HOUR).map { it.toSample() }
        NightAssembler.derive(samples, zone).forEach { upsert(it) }
    }

    suspend fun editNight(date: LocalDate, start: Long, end: Long) {
        if (end > start) db.nights().upsert(NightEntity(date.toString(), start, end, NightSource.MANUAL.name))
    }

    private suspend fun upsert(span: NightSpan) {
        val date = NightAssembler.nightDate(span, zone).toString()
        val existing = db.nights().get(date)?.toSpan()
        val merged = NightAssembler.merge(existing, span)
        if (merged != existing) db.nights().upsert(NightEntity(date, merged.start, merged.end, merged.source.name))
    }

    suspend fun saveCheckin(c: CheckinEntity) = db.checkins().upsert(c)

    suspend fun hasCheckin(date: LocalDate): Boolean = db.checkins().get(date.toString()) != null

    fun nights(): Flow<List<NightRow>> =
        combine(db.nights().observeAll(), db.checkins().observeAll()) { nights, checkins ->
            val byDate = checkins.associateBy { it.date }
            nights.map { n ->
                NightRow(LocalDate.parse(n.date), n.toSpan(), byDate[n.date])
            }
        }

    fun checkins(): Flow<Map<String, CheckinEntity>> = db.checkins().observeAll().map { l -> l.associateBy { it.date } }

    fun samplesBetween(from: Long, to: Long): Flow<List<ClassifySample>> =
        db.classify().observeBetween(from, to).map { l -> l.map { it.toSample() } }

    suspend fun pruneOld(now: Long = System.currentTimeMillis()) =
        db.classify().deleteBefore(now - RETENTION_DAYS * 24 * HOUR)

    suspend fun wipe() {
        db.classify().clear()
        db.nights().clear()
        db.checkins().clear()
    }

    companion object {
        const val RETENTION_DAYS = 60L
        private const val HOUR = 3_600_000L
    }
}

data class NightRow(val date: LocalDate, val span: NightSpan, val checkin: CheckinEntity?) {
    fun toSummary() = NightSummary(date, span.start, span.end, checkin?.rating, checkin?.habits() ?: emptyMap())
}

fun CheckinEntity.habits(): Map<Habit, Boolean> = mapOf(
    Habit.CAFFEINE to caffeine,
    Habit.ALCOHOL to alcohol,
    Habit.SCREEN to screen,
    Habit.EXERCISE to exercise,
    Habit.NAP to nap,
)

private fun ClassifyEventEntity.toSample() = ClassifySample(ts, confidence, motion, light)
private fun NightEntity.toSpan() = NightSpan(start, end, NightSource.valueOf(source))
