package com.hiago.forja

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

val PtBr: Locale = Locale("pt", "BR")

/** Carga para mostrar na tela, com vírgula: 77,5. */
fun fmtKg(kg: Double): String = fmtKgPonto(kg).replace('.', ',')

/** Carga para arquivos (CSV), com ponto: 77.5. */
fun fmtKgPonto(kg: Double): String =
    if (kg % 1.0 == 0.0) kg.toLong().toString() else String.format(Locale.US, "%.1f", kg).trimEnd('0').trimEnd('.')

fun fmtVolume(kg: Double): String = when {
    kg >= 1_000_000 -> String.format(PtBr, "%.1f t", kg / 1000)
    kg >= 10_000 -> String.format(PtBr, "%.1f t", kg / 1000)
    else -> String.format(PtBr, "%,.0f kg", kg)
}

fun fmtDuration(ms: Long): String {
    val totalMin = (ms / 60_000).coerceAtLeast(0)
    val h = totalMin / 60
    val m = totalMin % 60
    return if (h > 0) "${h}h ${m.toString().padStart(2, '0')}min" else "${m}min"
}

fun fmtClock(seconds: Long): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

fun Long.toLocalDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDate()

private val dayFmt = DateTimeFormatter.ofPattern("EEE, d 'de' MMM", PtBr)
private val dayYearFmt = DateTimeFormatter.ofPattern("EEE, d 'de' MMM 'de' yyyy", PtBr)
private val noWeekdayFmt = DateTimeFormatter.ofPattern("d 'de' MMM", PtBr)
private val oldFmt = DateTimeFormatter.ofPattern("d/MM/yy", PtBr)
private val shortFmt = DateTimeFormatter.ofPattern("d/MM", PtBr)
private val timeFmt = DateTimeFormatter.ofPattern("HH:mm", PtBr)

/** Data curta para listas: "Qui, 17 de dez"; com o ano só quando não é o atual. */
fun fmtDay(ms: Long): String {
    val d = ms.toLocalDate()
    val f = if (d.year == LocalDate.now().year) dayFmt else dayYearFmt
    return f.format(d).replace(".", "").replaceFirstChar { it.uppercase() }
}

/** Sem o dia da semana, para espaços pequenos: "17 de dez", ou "17/12/25" quando não é deste ano. */
fun fmtDayMonth(ms: Long): String {
    val d = ms.toLocalDate()
    return if (d.year == LocalDate.now().year) noWeekdayFmt.format(d).replace(".", "") else oldFmt.format(d)
}

fun fmtShort(date: LocalDate): String = shortFmt.format(date)
fun fmtTime(ms: Long): String = timeFmt.format(Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()))

fun weekStart(date: LocalDate): LocalDate = date.minusDays((date.dayOfWeek.value - DayOfWeek.MONDAY.value).toLong())

/** 1RM estimado (fórmula de Epley). */
fun e1rm(kg: Double, reps: Int): Double = when {
    reps <= 0 -> 0.0
    reps == 1 -> kg
    else -> kg * (1 + reps / 30.0)
}
