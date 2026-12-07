package dev.tatarde.sono.domain

import java.time.LocalDate

/** One Sleep API classify sample: confidence 0–100 that he is asleep, motion and light 1–6. */
data class ClassifySample(val ts: Long, val confidence: Int, val motion: Int, val light: Int)

/** Priority order: a higher ordinal wins in [NightAssembler.merge]. */
enum class NightSource { DERIVED, API, MANUAL }

data class NightSpan(val start: Long, val end: Long, val source: NightSource) {
    val durationMin: Int get() = ((end - start) / 60_000L).toInt()
}

enum class Habit(val label: String) {
    CAFFEINE("Café depois das 16h"),
    ALCOHOL("Álcool"),
    SCREEN("Tela na cama"),
    EXERCISE("Exercício"),
    NAP("Cochilo"),
}

data class NightSummary(
    val date: LocalDate,
    val start: Long,
    val end: Long,
    val rating: Int?,
    val habits: Map<Habit, Boolean>,
) {
    val durationMin: Int get() = ((end - start) / 60_000L).toInt()
}

data class HabitEffect(
    val habit: Habit,
    val withAvg: Double,
    val withoutAvg: Double,
    val withN: Int,
    val withoutN: Int,
)

data class Patterns(
    val nights: Int,
    val avgDurationMin: Int,
    val bedtimeSpreadMin: Int,
    val effects: List<HabitEffect>,
)
