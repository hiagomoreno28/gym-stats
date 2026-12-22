package com.hiago.forja.trainer

import com.hiago.forja.data.SetType
import com.hiago.forja.data.WorkoutSet
import com.hiago.forja.fmtKg

/**
 * Progressão dupla: primeiro sobe as repetições dentro da faixa; quando todas as séries
 * batem o topo da faixa, sobe a carga e volta para o começo da faixa.
 */
object Progression {
    enum class Kind { UP, MORE_REPS, HOLD, DOWN, NEW }

    data class Suggestion(val kind: Kind, val weightKg: Double, val reps: Int, val last: String, val text: String)

    fun parseRange(range: String, fallback: IntRange = 8..12): IntRange {
        val nums = Regex("\\d+").findAll(range).map { it.value.toInt() }.toList()
        return when {
            nums.size >= 2 -> minOf(nums[0], nums[1])..maxOf(nums[0], nums[1])
            nums.size == 1 -> nums[0]..nums[0]
            else -> fallback
        }
    }

    /** Degrau de carga: halteres e máquinas leves sobem menos. */
    private fun step(weight: Double, name: String): Double {
        val n = com.hiago.forja.data.MuscleGuess.normalize(name)
        val light = listOf("lateral", "frontal", "rosca", "curl", "triceps", "crucifixo", "fly", "voador", "crossover", "face pull", "panturrilha", "abdominal")
            .any { n.contains(it) }
        return when {
            weight <= 0.0 -> 0.0
            light || weight < 20 -> 1.0
            weight < 60 -> 2.0
            else -> 2.5
        }
    }

    private fun round(w: Double, step: Double) = if (step <= 0.0) w else Math.round(w / 0.5) * 0.5

    fun suggest(exerciseName: String, range: String, last: List<WorkoutSet>): Suggestion {
        val r = parseRange(range)
        val work = last.filter { it.setType != SetType.WARMUP && !it.isWarmup && it.setType != SetType.DROP && it.reps > 0 }
        if (work.isEmpty()) return Suggestion(Kind.NEW, 0.0, r.first, "Sem histórico", "Comece com uma carga que dá ${r.first}-${r.last} reps com folga de 2")
        val top = work.maxOf { it.weightKg }
        val atTop = work.filter { it.weightKg == top }
        val lastText = atTop.joinToString(", ") { it.reps.toString() }.let { if (top > 0) "${fmtKg(top)} kg × $it" else "$it reps" }
        val minReps = atTop.minOf { it.reps }
        val inc = step(top, exerciseName)
        return when {
            top <= 0.0 -> {
                // peso do corpo: só sobe repetições
                Suggestion(Kind.MORE_REPS, 0.0, minReps + 1, lastText, "Tente ${minReps + 1} reps em todas as séries")
            }
            minReps >= r.last -> {
                val w = round(top + inc, inc)
                Suggestion(Kind.UP, w, r.first, lastText, "Subir para ${fmtKg(w)} kg × ${r.first}")
            }
            minReps < r.first - 2 -> {
                val w = round(top * 0.92, inc)
                Suggestion(Kind.DOWN, w, r.first, lastText, "Pesou: ${fmtKg(w)} kg × ${r.first} para voltar à faixa")
            }
            minReps < r.first -> Suggestion(Kind.HOLD, top, r.first, lastText, "Manter ${fmtKg(top)} kg e chegar a ${r.first} reps")
            else -> Suggestion(Kind.MORE_REPS, top, (minReps + 1).coerceAtMost(r.last), lastText, "${fmtKg(top)} kg × ${(minReps + 1).coerceAtMost(r.last)} (uma rep a mais)")
        }
    }
}
