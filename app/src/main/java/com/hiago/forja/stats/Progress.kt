package com.hiago.forja.stats

import com.hiago.forja.data.RecordType
import com.hiago.forja.data.SetPoint
import com.hiago.forja.e1rm

/**
 * Evolução de cada exercício a partir das séries válidas (sem aquecimento) de treinos finalizados:
 * sessões, recordes com data e exercícios estagnados. Tudo puro, para poder testar.
 */
object Progress {
    /** Um treino em que o exercício apareceu. */
    data class Session(
        val workoutId: Long,
        val date: Long,
        val best1rm: Double,
        val bestKg: Double,
        val volume: Double,
        val sets: Int,
        /** série de maior 1RM estimado, ex.: 80 × 8 */
        val topKg: Double,
        val topReps: Int,
    )

    enum class Metric(val label: String) {
        ONE_RM("1RM estimado"),
        WEIGHT("Maior carga"),
        VOLUME("Volume"),
    }

    fun Session.value(m: Metric) = when (m) {
        Metric.ONE_RM -> best1rm
        Metric.WEIGHT -> bestKg
        Metric.VOLUME -> volume
    }

    /** Sessões de UM exercício, em ordem de data. Séries sem reps não contam. */
    fun sessions(points: List<SetPoint>): List<Session> =
        points.filter { !it.isWarmup && it.reps > 0 }
            .groupBy { it.workoutId }
            .map { (wid, list) ->
                val top = list.maxBy { e1rm(it.weightKg, it.reps) }
                Session(
                    workoutId = wid,
                    date = list.first().startTime,
                    best1rm = e1rm(top.weightKg, top.reps),
                    bestKg = list.maxOf { it.weightKg },
                    volume = list.sumOf { it.weightKg * it.reps },
                    sets = list.size,
                    topKg = top.weightKg,
                    topReps = top.reps,
                )
            }
            .sortedBy { it.date }

    /** Recorde batido num treino. [previous] é a melhor marca antes dele. */
    data class PrEvent(
        val exerciseId: Long,
        val exerciseName: String,
        val type: RecordType,
        val value: Double,
        val previous: Double,
        val date: Long,
        val workoutId: Long,
    )

    /** Melhores marcas de um exercício, com a data em que cada uma foi feita. */
    data class Bests(
        val exerciseId: Long,
        val exerciseName: String,
        val muscleGroup: String,
        val bestKg: Double, val bestKgDate: Long,
        val best1rm: Double, val best1rmDate: Long,
        val bestSetVolume: Double, val bestSetText: String, val bestSetDate: Long,
        val sessions: Int,
        val lastDate: Long,
    )

    /**
     * Todos os recordes, do mais antigo ao mais novo. O primeiro treino de cada exercício não conta
     * (sem histórico não há o que bater), igual ao aviso de recorde durante o treino.
     * Por treino, conta no máximo um recorde de cada tipo: o melhor valor daquele dia.
     */
    fun recordEvents(points: List<SetPoint>): List<PrEvent> {
        val out = mutableListOf<PrEvent>()
        for ((exId, list) in points.filter { !it.isWarmup && it.reps > 0 && it.weightKg > 0 }.groupBy { it.exerciseId }) {
            var maxKg: Double? = null
            var max1rm: Double? = null
            var maxVol: Double? = null
            val name = list.first().exerciseName
            for ((wid, day) in list.groupBy { it.workoutId }.entries.sortedBy { it.value.first().startTime }) {
                val date = day.first().startTime
                val kg = day.maxOf { it.weightKg }
                val rm = day.maxOf { e1rm(it.weightKg, it.reps) }
                val vol = day.maxOf { it.weightKg * it.reps }
                maxKg?.let { if (kg > it + 1e-6) out += PrEvent(exId, name, RecordType.WEIGHT, kg, it, date, wid) }
                max1rm?.let { if (rm > it + 0.05) out += PrEvent(exId, name, RecordType.ONE_RM, rm, it, date, wid) }
                maxVol?.let { if (vol > it + 1e-6) out += PrEvent(exId, name, RecordType.SET_VOLUME, vol, it, date, wid) }
                maxKg = maxOf(maxKg ?: kg, kg)
                max1rm = maxOf(max1rm ?: rm, rm)
                maxVol = maxOf(maxVol ?: vol, vol)
            }
        }
        return out.sortedWith(compareBy<PrEvent> { it.date }.thenBy { it.exerciseName }.thenBy { it.type.ordinal })
    }

    /** Melhores marcas por exercício, com data (a primeira vez que a marca foi atingida). */
    fun bests(points: List<SetPoint>): List<Bests> =
        points.filter { !it.isWarmup && it.reps > 0 }.groupBy { it.exerciseId }.map { (exId, list) ->
            val sorted = list.sortedBy { it.startTime }
            val kg = sorted.maxBy { it.weightKg } // maxBy devolve o primeiro em caso de empate
            val rm = sorted.maxBy { e1rm(it.weightKg, it.reps) }
            val vol = sorted.maxBy { it.weightKg * it.reps }
            Bests(
                exerciseId = exId,
                exerciseName = list.first().exerciseName,
                muscleGroup = list.first().muscleGroup,
                bestKg = kg.weightKg, bestKgDate = kg.startTime,
                best1rm = e1rm(rm.weightKg, rm.reps), best1rmDate = rm.startTime,
                bestSetVolume = vol.weightKg * vol.reps, bestSetText = "${com.hiago.forja.fmtKg(vol.weightKg)} × ${vol.reps}", bestSetDate = vol.startTime,
                sessions = list.map { it.workoutId }.distinct().size,
                lastDate = sorted.last().startTime,
            )
        }.sortedByDescending { it.lastDate }

    /** Exercício que parou de evoluir. */
    data class Stall(
        val exerciseId: Long,
        val exerciseName: String,
        /** melhor 1RM estimado, que não foi batido desde [sinceDate] */
        val best1rm: Double,
        val sinceDate: Long,
        /** treinos desde o último recorde */
        val sessionsSince: Int,
        val weeks: Int,
        val tip: String,
    )

    const val DAY_MS = 86_400_000L
    const val STALL_MIN_SESSIONS = 3
    const val STALL_MIN_DAYS = 21
    const val STALL_ACTIVE_DAYS = 21

    /**
     * Estagnado = treinou o exercício pelo menos [STALL_MIN_SESSIONS] vezes depois do último recorde de
     * 1RM estimado, já faz [STALL_MIN_DAYS] dias desse recorde, e continua fazendo o exercício
     * (a última vez foi há menos de [STALL_ACTIVE_DAYS] dias). Exercícios só com peso do corpo ficam de fora.
     */
    fun stall(exerciseId: Long, name: String, sessions: List<Session>, now: Long): Stall? {
        val s = sessions.filter { it.bestKg > 0 }
        if (s.size < STALL_MIN_SESSIONS + 1) return null
        if (now - s.last().date > STALL_ACTIVE_DAYS * DAY_MS) return null
        var best = s.first().best1rm
        var bestIdx = 0
        s.forEachIndexed { i, x -> if (x.best1rm > best + 0.05) { best = x.best1rm; bestIdx = i } }
        val after = s.size - 1 - bestIdx
        val since = s[bestIdx].date
        val days = (now - since) / DAY_MS
        if (after < STALL_MIN_SESSIONS || days < STALL_MIN_DAYS) return null
        val weeks = (days / 7).toInt()
        // quão longe ficou do recorde nas últimas vezes
        val recent = s.takeLast(3).map { it.best1rm }.average()
        val tip = when {
            recent < best * 0.9 ->
                "Caiu mais de 10% do seu melhor. Veja sono, alimentação e descanso entre os treinos; se estiver cansado, faça uma semana leve."
            after >= 6 ->
                "Muito tempo parado. Troque por uma variação (outro equipamento ou pegada) por 4 a 6 semanas e depois volte."
            else ->
                "Faça uma semana de deload: tire uns 10% da carga e uma série, depois volte subindo. Mudar a faixa de repetições também ajuda."
        }
        return Stall(exerciseId, name, best, since, after, weeks, tip)
    }

    /** Estagnados entre todos os exercícios, do mais tempo parado para o menos. */
    fun stalls(points: List<SetPoint>, now: Long): List<Stall> =
        points.groupBy { it.exerciseId }.mapNotNull { (id, list) -> stall(id, list.first().exerciseName, sessions(list), now) }
            .sortedByDescending { now - it.sinceDate }
}
