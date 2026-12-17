package com.hiago.forja.trainer

import com.hiago.forja.data.SetType
import com.hiago.forja.data.WorkoutSet
import com.hiago.forja.trainer.Progression.Kind
import org.junit.Assert.assertEquals
import org.junit.Test

class ProgressionTest {
    private fun sets(kg: Double, vararg reps: Int, type: String = SetType.NORMAL) = reps.mapIndexed { i, r ->
        WorkoutSet(workoutId = 1, exerciseId = 1, exerciseOrder = 0, setIndex = i, weightKg = kg, reps = r, setType = type, isWarmup = type == SetType.WARMUP)
    }

    @Test fun faixa() {
        assertEquals(8..12, Progression.parseRange("8-12"))
        assertEquals(12..12, Progression.parseRange("12"))
        assertEquals(6..10, Progression.parseRange("10 a 6"))
        assertEquals(8..12, Progression.parseRange(""))
    }

    @Test fun semHistorico() {
        assertEquals(Kind.NEW, Progression.suggest("Supino", "8-12", emptyList()).kind)
        // aquecimento não conta como histórico
        assertEquals(Kind.NEW, Progression.suggest("Supino", "8-12", sets(40.0, 10, type = SetType.WARMUP)).kind)
    }

    @Test fun bateuOTopoSobeACarga() {
        val s = Progression.suggest("Supino reto", "8-12", sets(50.0, 12, 12, 12))
        assertEquals(Kind.UP, s.kind)
        assertEquals(52.0, s.weightKg, 1e-9)
        assertEquals(8, s.reps)
    }

    @Test fun cargaPesadaSobe2e5() {
        assertEquals(102.5, Progression.suggest("Agachamento", "5-8", sets(100.0, 8, 8)).weightKg, 1e-9)
    }

    @Test fun dentroDaFaixaSobeUmaRep() {
        val s = Progression.suggest("Supino reto", "8-12", sets(50.0, 10, 9, 9))
        assertEquals(Kind.MORE_REPS, s.kind)
        assertEquals(50.0, s.weightKg, 1e-9)
        assertEquals(10, s.reps)
    }

    @Test fun abaixoDaFaixa() {
        assertEquals(Kind.HOLD, Progression.suggest("Supino reto", "8-12", sets(50.0, 7, 7)).kind)
        val down = Progression.suggest("Supino reto", "8-12", sets(50.0, 5, 4))
        assertEquals(Kind.DOWN, down.kind)
        assertEquals(46.0, down.weightKg, 1e-9)
    }

    @Test fun pesoDoCorpoSoSobeReps() {
        val s = Progression.suggest("Barra fixa", "6-10", sets(0.0, 8, 7))
        assertEquals(Kind.MORE_REPS, s.kind)
        assertEquals(8, s.reps)
    }
}
