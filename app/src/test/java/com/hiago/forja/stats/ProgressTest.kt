package com.hiago.forja.stats

import com.hiago.forja.data.RecordType
import com.hiago.forja.data.SetPoint
import com.hiago.forja.e1rm
import com.hiago.forja.stats.Progress.value
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressTest {
    private val day = Progress.DAY_MS
    private val t0 = 1_700_000_000_000L

    /** Uma série do exercício [ex] no treino [w], [d] dias depois de t0. */
    private fun p(w: Long, d: Int, kg: Double, reps: Int, ex: Long = 1, name: String = "Supino", warmup: Boolean = false) =
        SetPoint(w, t0 + d * day, t0 + d * day + 3_600_000, ex, name, "Peito", kg, reps, warmup)

    @Test fun sessoesIgnoramAquecimentoESeriesSemReps() {
        val s = Progress.sessions(listOf(
            p(2, 7, 85.0, 5), p(1, 0, 40.0, 10, warmup = true), p(1, 0, 80.0, 8), p(1, 0, 75.0, 10), p(1, 0, 100.0, 0),
        ))
        assertEquals(listOf(1L, 2L), s.map { it.workoutId })
        val first = s[0]
        assertEquals(2, first.sets)
        assertEquals(80.0, first.bestKg, 0.0)
        assertEquals(80.0 * 8 + 75.0 * 10, first.volume, 1e-9)
        assertEquals(e1rm(80.0, 8), first.best1rm, 1e-9)
        assertEquals(80.0, first.topKg, 0.0)
        assertEquals(8, first.topReps)
        assertEquals(first.volume, first.value(Progress.Metric.VOLUME), 0.0)
    }

    @Test fun recordesComDataSemContarOPrimeiroTreino() {
        val ev = Progress.recordEvents(listOf(
            p(1, 0, 80.0, 8),
            p(2, 7, 80.0, 8),            // igual: nada
            p(3, 14, 82.5, 6),           // carga sim; 1RM 99 < 101,3 não; volume 495 < 640 não
            p(4, 21, 82.5, 9), p(4, 21, 70.0, 12), // 1RM e volume sim; carga igual não
            p(5, 28, 200.0, 5, warmup = true),     // aquecimento não conta
        ))
        assertEquals(
            listOf(3L to RecordType.WEIGHT, 4L to RecordType.ONE_RM, 4L to RecordType.SET_VOLUME),
            ev.map { it.workoutId to it.type },
        )
        val w = ev.first()
        assertEquals(82.5, w.value, 0.0)
        assertEquals(80.0, w.previous, 0.0)
        assertEquals(t0 + 14 * day, w.date)
    }

    @Test fun melhoresMarcasComAPrimeiraData() {
        val b = Progress.bests(listOf(p(1, 0, 80.0, 8), p(2, 7, 80.0, 5), p(3, 14, 70.0, 12))).single()
        assertEquals(80.0, b.bestKg, 0.0)
        assertEquals(t0, b.bestKgDate) // empate: vale a primeira vez
        assertEquals(e1rm(80.0, 8), b.best1rm, 1e-9)
        assertEquals(t0, b.best1rmDate)
        assertEquals(70.0 * 12, b.bestSetVolume, 1e-9)
        assertEquals("70 × 12", b.bestSetText)
        assertEquals(t0 + 14 * day, b.bestSetDate)
        assertEquals(3, b.sessions)
        assertEquals(t0 + 14 * day, b.lastDate)
    }

    @Test fun estagnado() {
        // recorde no dia 0, depois 4 treinos sem passar, último há 2 dias
        val pts = listOf(p(1, 0, 100.0, 5)) + (1..4).map { p(1L + it, it * 7, 100.0, 4) }
        val now = t0 + 30 * day
        val s = Progress.stall(1, "Supino", Progress.sessions(pts), now)
        assertNotNull(s)
        s!!
        assertEquals(4, s.sessionsSince)
        assertEquals(4, s.weeks)
        assertEquals(t0, s.sinceDate)
        assertEquals(e1rm(100.0, 5), s.best1rm, 1e-9)
    }

    @Test fun naoEstagnado() {
        val now = t0 + 30 * day
        // ainda evoluindo
        val subindo = (0..4).map { p(1L + it, it * 7, 100.0 + it, 5) }
        assertNull(Progress.stall(1, "Supino", Progress.sessions(subindo), now))
        // poucos treinos depois do recorde
        val poucos = listOf(p(1, 0, 100.0, 5), p(2, 20, 100.0, 4), p(3, 27, 100.0, 4))
        assertNull(Progress.stall(1, "Supino", Progress.sessions(poucos), now))
        // parou de fazer o exercício
        val parado = listOf(p(1, 0, 100.0, 5)) + (1..4).map { p(1L + it, it * 2, 100.0, 4) }
        assertNull(Progress.stall(1, "Supino", Progress.sessions(parado), t0 + 60 * day))
        // peso do corpo fica de fora
        val corpo = (0..5).map { p(1L + it, it * 5, 0.0, 10) }
        assertNull(Progress.stall(1, "Barra", Progress.sessions(corpo), now))
    }

    @Test fun dicaDependeDoQuantoCaiu() {
        val now = t0 + 60 * day
        val caiu = listOf(p(1, 0, 100.0, 5)) + (1..3).map { p(1L + it, 40 + it * 3, 85.0, 5) }
        assertTrue(Progress.stall(1, "Supino", Progress.sessions(caiu), now)!!.tip.startsWith("Caiu"))
        val longo = listOf(p(1, 0, 100.0, 5)) + (1..6).map { p(1L + it, 20 + it * 5, 100.0, 4) }
        assertTrue(Progress.stall(1, "Supino", Progress.sessions(longo), now)!!.tip.startsWith("Muito tempo"))
    }

    @Test fun estagnadosEntreVariosExercicios() {
        val now = t0 + 30 * day
        val a = listOf(p(1, 0, 100.0, 5)) + (1..4).map { p(1L + it, it * 7, 100.0, 4) }
        val b = (0..4).map { p(10L + it, it * 7, 50.0 + it, 8, ex = 2, name = "Remada") }
        assertEquals(listOf(1L), Progress.stalls(a + b, now).map { it.exerciseId })
    }
}
