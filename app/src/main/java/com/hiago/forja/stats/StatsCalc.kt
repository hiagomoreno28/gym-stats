package com.hiago.forja.stats

import com.hiago.forja.data.ExerciseStat
import com.hiago.forja.data.WorkoutStat
import com.hiago.forja.toLocalDate
import com.hiago.forja.weekStart
import java.time.LocalDate

/** Contas das estatísticas, separadas da tela para poderem ser testadas. */
object StatsCalc {
    data class Totals(val workouts: Int, val durationMs: Long, val volume: Double, val sets: Int)

    fun totals(stats: List<WorkoutStat>) = Totals(
        workouts = stats.size,
        durationMs = stats.sumOf { ((it.endTime ?: it.startTime) - it.startTime).coerceAtLeast(0) },
        volume = stats.sumOf { it.volume },
        sets = stats.sumOf { it.sets },
    )

    /** Treinos com início em [from, to). */
    fun between(stats: List<WorkoutStat>, from: Long, to: Long = Long.MAX_VALUE) =
        stats.filter { it.startTime >= from && it.startTime < to }

    fun volumeByWeek(stats: List<WorkoutStat>): Map<LocalDate, Double> =
        stats.groupBy { weekStart(it.startTime.toLocalDate()) }.mapValues { (_, v) -> v.sumOf { it.volume } }

    fun workoutsByWeek(stats: List<WorkoutStat>): Map<LocalDate, Int> =
        stats.groupBy { weekStart(it.startTime.toLocalDate()) }.mapValues { it.value.size }

    /**
     * Semanas seguidas com pelo menos um treino, contando para trás a partir desta semana.
     * Se esta semana ainda não teve treino, começa da anterior (a sequência não quebra no meio da semana).
     */
    fun weekStreak(workoutsByWeek: Map<LocalDate, Int>, today: LocalDate): Int {
        var w = weekStart(today)
        if ((workoutsByWeek[w] ?: 0) == 0) w = w.minusWeeks(1)
        var n = 0
        while ((workoutsByWeek[w] ?: 0) > 0) { n++; w = w.minusWeeks(1) }
        return n
    }

    /** Séries válidas por grupo muscular. */
    fun setsByMuscle(stats: List<ExerciseStat>): Map<String, Int> =
        stats.groupBy { it.muscleGroup }.mapValues { (_, v) -> v.sumOf { it.sets } }

    /** Exercícios mais feitos: primeiro por número de treinos, depois por séries. */
    fun topExercises(stats: List<ExerciseStat>): List<ExerciseStat> =
        stats.sortedWith(compareByDescending<ExerciseStat> { it.times }.thenByDescending { it.sets })
}
