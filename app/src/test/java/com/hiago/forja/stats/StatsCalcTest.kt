package com.hiago.forja.stats

import com.hiago.forja.data.ExerciseStat
import com.hiago.forja.data.WorkoutStat
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class StatsCalcTest {
    private fun at(d: LocalDate, hour: Int = 18) = d.atTime(hour, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private fun w(id: Long, d: LocalDate, minutes: Long, volume: Double, sets: Int) =
        WorkoutStat(id, at(d), at(d) + minutes * 60_000, volume, sets)

    // quinta-feira
    private val today = LocalDate.of(2026, 12, 17)
    private val stats = listOf(
        w(1, LocalDate.of(2026, 11, 30), 60, 1000.0, 10), // semana de 30/11
        w(2, LocalDate.of(2026, 12, 8), 50, 2000.0, 12),  // semana de 7/12
        w(3, LocalDate.of(2026, 12, 10), 70, 3000.0, 15), // semana de 7/12
    )

    @Test fun totais() {
        val t = StatsCalc.totals(stats)
        assertEquals(3, t.workouts)
        assertEquals(180 * 60_000L, t.durationMs)
        assertEquals(6000.0, t.volume, 1e-9)
        assertEquals(37, t.sets)
        // treino ainda sem fim não conta duração negativa
        assertEquals(0L, StatsCalc.totals(listOf(WorkoutStat(9, 1000, null, 0.0, 0))).durationMs)
    }

    @Test fun periodo() {
        val from = at(LocalDate.of(2026, 12, 8), 0)
        val to = at(LocalDate.of(2026, 12, 10), 0)
        assertEquals(listOf(2L), StatsCalc.between(stats, from, to).map { it.workoutId })
        assertEquals(listOf(2L, 3L), StatsCalc.between(stats, from).map { it.workoutId })
    }

    @Test fun porSemana() {
        val vol = StatsCalc.volumeByWeek(stats)
        assertEquals(5000.0, vol[LocalDate.of(2026, 12, 7)]!!, 1e-9)
        assertEquals(1000.0, vol[LocalDate.of(2026, 11, 30)]!!, 1e-9)
        assertEquals(2, StatsCalc.workoutsByWeek(stats)[LocalDate.of(2026, 12, 7)])
    }

    @Test fun sequenciaDeSemanas() {
        // semana atual (14/12) sem treino ainda: conta a partir da anterior; 7/12 e 30/11 seguidas = 2
        assertEquals(2, StatsCalc.weekStreak(StatsCalc.workoutsByWeek(stats), today))
        val comHoje = stats + w(4, today, 60, 0.0, 1)
        assertEquals(3, StatsCalc.weekStreak(StatsCalc.workoutsByWeek(comHoje), today))
        // buraco de uma semana quebra a sequência
        assertEquals(0, StatsCalc.weekStreak(StatsCalc.workoutsByWeek(stats.take(1)), today))
    }

    @Test fun musculosEPrincipais() {
        val ex = listOf(
            ExerciseStat(1, "Supino", "Peito", times = 2, sets = 6),
            ExerciseStat(2, "Crucifixo", "Peito", times = 2, sets = 8),
            ExerciseStat(3, "Remada", "Costas", times = 3, sets = 9),
        )
        assertEquals(mapOf("Peito" to 14, "Costas" to 9), StatsCalc.setsByMuscle(ex))
        assertEquals(listOf(3L, 2L, 1L), StatsCalc.topExercises(ex).map { it.exerciseId })
    }
}
