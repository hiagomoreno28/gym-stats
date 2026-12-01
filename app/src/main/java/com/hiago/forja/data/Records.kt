package com.hiago.forja.data

import com.hiago.forja.e1rm

enum class RecordType(val label: String) {
    WEIGHT("Maior carga"),
    ONE_RM("1RM estimado"),
    SET_VOLUME("Melhor série (volume)"),
}

/** Recorde batido: valor novo e o anterior. */
data class RecordHit(val type: RecordType, val value: Double, val previous: Double)

object Records {
    /** Recordes que a série [s] bate em relação a [bests]. Sem histórico, não conta como recorde. */
    fun hits(s: WorkoutSet, bests: Bests): List<RecordHit> {
        if (s.isWarmup || !s.done || s.reps <= 0 || s.weightKg <= 0.0) return emptyList()
        val out = mutableListOf<RecordHit>()
        bests.maxKg?.let { if (s.weightKg > it + 1e-6) out += RecordHit(RecordType.WEIGHT, s.weightKg, it) }
        bests.max1rm?.let { val v = e1rm(s.weightKg, s.reps); if (v > it + 0.05) out += RecordHit(RecordType.ONE_RM, v, it) }
        bests.maxVol?.let { val v = s.weightKg * s.reps; if (v > it + 1e-6) out += RecordHit(RecordType.SET_VOLUME, v, it) }
        return out
    }
}
