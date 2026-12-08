package dev.tatarde.common

import java.util.Locale

val ptBR: Locale = Locale.forLanguageTag("pt-BR")

/** 1536 → "1,5 KB"; base 1024, one decimal above KB. */
fun bytes(n: Long): String {
    if (n < 1024) return "$n B"
    val units = listOf("KB", "MB", "GB", "TB")
    var v = n / 1024.0
    var i = 0
    while (v >= 1024 && i < units.lastIndex) { v /= 1024; i++ }
    return if (v >= 100) "%.0f %s".format(ptBR, v, units[i]) else "%.1f %s".format(ptBR, v, units[i])
}

/** 135 → "2h15", 45 → "45 min". */
fun minutes(min: Long): String = when {
    min < 60 -> "$min min"
    min % 60 == 0L -> "${min / 60}h"
    else -> "${min / 60}h${"%02d".format(min % 60)}"
}
