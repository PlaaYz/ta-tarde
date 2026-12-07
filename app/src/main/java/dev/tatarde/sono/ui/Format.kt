package dev.tatarde.sono.ui

import dev.tatarde.sono.domain.NightSource
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ptBR = Locale.forLanguageTag("pt-BR")
private val hm = DateTimeFormatter.ofPattern("HH:mm")
private val dayFmt = DateTimeFormatter.ofPattern("EEE, dd/MM", ptBR)

fun zone(): ZoneId = ZoneId.systemDefault()

fun timeOf(ts: Long): String = Instant.ofEpochMilli(ts).atZone(zone()).format(hm)

fun localTimeOf(ts: Long): LocalTime = Instant.ofEpochMilli(ts).atZone(zone()).toLocalTime()

fun dayLabel(d: LocalDate): String {
    val today = LocalDate.now()
    return when (d) {
        today -> "Hoje"
        today.minusDays(1) -> "Ontem"
        else -> d.format(dayFmt).replaceFirstChar { it.uppercase() }
    }
}

fun duration(min: Int): String {
    val h = min / 60
    val m = min % 60
    return if (m == 0) "${h}h" else "${h}h${"%02d".format(m)}"
}

fun decimal(v: Double): String = "%.1f".format(ptBR, v)

fun sourceLabel(s: NightSource): String = when (s) {
    NightSource.API -> "detectado"
    NightSource.DERIVED -> "estimado"
    NightSource.MANUAL -> "editado"
}

/**
 * Turns the two times he picked for the night ending on [night] into timestamps.
 * Bedtime from 14:00 on is the evening before; wake time is on [night] itself.
 */
fun nightTimes(night: LocalDate, bed: LocalTime, wake: LocalTime): Pair<Long, Long> {
    val bedDate = if (bed.hour >= 14) night.minusDays(1) else night
    val start = LocalDateTime.of(bedDate, bed).atZone(zone()).toInstant().toEpochMilli()
    var end = LocalDateTime.of(night, wake).atZone(zone()).toInstant().toEpochMilli()
    if (end <= start) end += 24 * 3_600_000L
    return start to end
}
