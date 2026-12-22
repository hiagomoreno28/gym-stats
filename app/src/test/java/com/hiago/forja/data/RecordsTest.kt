package com.hiago.forja.data

import com.hiago.forja.e1rm
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordsTest {
    private fun set(kg: Double, reps: Int, warmup: Boolean = false, done: Boolean = true) =
        WorkoutSet(workoutId = 1, exerciseId = 1, exerciseOrder = 0, setIndex = 0, weightKg = kg, reps = reps, isWarmup = warmup, done = done)

    private val bests = Bests(maxKg = 100.0, max1rm = e1rm(100.0, 5), maxVol = 500.0)

    @Test fun maiorCarga() {
        val hits = Records.hits(set(102.5, 3), bests)
        assertEquals(listOf(RecordType.WEIGHT), hits.map { it.type })
        assertEquals(100.0, hits.single().previous, 1e-9)
    }

    @Test fun todosOsRecordes() {
        assertEquals(RecordType.entries.toSet(), Records.hits(set(105.0, 6), bests).map { it.type }.toSet())
    }

    @Test fun aquecimentoSerieNaoFeitaOuSemHistoricoNaoContam() {
        assertTrue(Records.hits(set(200.0, 5, warmup = true), bests).isEmpty())
        assertTrue(Records.hits(set(200.0, 5, done = false), bests).isEmpty())
        assertTrue(Records.hits(set(200.0, 0), bests).isEmpty())
        assertTrue(Records.hits(set(200.0, 5), Bests(null, null, null)).isEmpty())
    }

    @Test fun igualarNaoERecorde() {
        assertTrue(Records.hits(set(100.0, 5), bests).isEmpty())
    }
}
