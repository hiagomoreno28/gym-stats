package com.hiago.forja.repo

import android.content.Context
import androidx.room.withTransaction
import com.hiago.forja.data.Exercise
import com.hiago.forja.data.ForjaDatabase
import com.hiago.forja.data.Routine
import com.hiago.forja.data.RoutineExercise
import com.hiago.forja.generator.RoutineGenerator
import com.hiago.forja.trainer.Progression
import com.hiago.forja.trainer.TrainerStore
import com.hiago.forja.weekStart
import java.time.LocalDate
import java.time.ZoneId

data class PlanExercise(
    val exerciseId: Long, val name: String, val group: String, val sets: Int, val range: String,
    val suggestion: Progression.Suggestion,
)

data class PlanDay(val routine: Routine, val items: List<PlanDayItem>)
data class PlanDayItem(val exerciseId: Long, val name: String, val group: String, val sets: Int, val range: String)

data class TrainerOverview(
    val routines: List<Routine>,
    val next: Routine?,
    val doneThisWeek: Set<Long>,
    val nextExercises: List<PlanExercise>,
    /** grupo -> séries planejadas por semana */
    val plannedSets: Map<String, Int>,
    val workoutsDone: Int,
    val days: List<PlanDay> = emptyList(),
)

/** Plano do Trainer: gerar as rotinas, guardar as configurações e montar a visão geral. */
class PlanRepository(
    private val db: ForjaDatabase,
    private val context: Context,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val dao = db.dao()
    val plan get() = TrainerStore.plan

    suspend fun generatorKnown(): List<RoutineGenerator.Known> {
        val usage = dao.exerciseUsage().associate { it.id to it.n }
        return dao.allExercisesOnce().map { RoutineGenerator.Known(it.id, it.name, usage[it.id] ?: 0) }
    }

    /** Plano novo: rotinas novas (as do plano antigo continuam salvas na tela Treino). */
    suspend fun saveGenerated(days: List<RoutineGenerator.Day>, input: RoutineGenerator.Input) {
        val ids = writePlanRoutines(days, emptyList())
        savePlan(ids, input, clock())
    }

    /** Muda as configurações do plano e gera de novo, mantendo as mesmas rotinas e a data de início. */
    suspend fun updateSettings(input: RoutineGenerator.Input) {
        val current = plan.value
        val days = RoutineGenerator.generate(input, generatorKnown())
        val ids = writePlanRoutines(days, current?.routineIds ?: emptyList())
        savePlan(ids, input, current?.startedAt ?: clock())
    }

    fun restart() {
        val p = plan.value ?: return
        TrainerStore.save(context, p.copy(startedAt = clock()))
    }

    fun reorder(ids: List<Long>) {
        val p = plan.value ?: return
        TrainerStore.save(context, p.copy(routineIds = ids))
    }

    /** Encerra o plano, mas mantém as rotinas. */
    fun end() = TrainerStore.save(context, null)

    /** Exclui o plano e as rotinas dele. */
    suspend fun delete() {
        val p = plan.value ?: return
        db.withTransaction { p.routineIds.forEach { id -> dao.routineOnce(id)?.let { dao.deleteRoutine(it) } } }
        TrainerStore.save(context, null)
    }

    private fun savePlan(ids: List<Long>, input: RoutineGenerator.Input, start: Long) {
        val split = RoutineGenerator.splitsFor(input.days).let { it[input.split.coerceIn(0, it.size - 1)] }
        TrainerStore.save(context, TrainerStore.Plan(ids, split.label, input.goal.label, input.days, start, input = input))
    }

    /** Grava os dias gerados. Reaproveita as rotinas de [reuse] (mesmo id, conteúdo novo) e apaga as que sobrarem. */
    private suspend fun writePlanRoutines(days: List<RoutineGenerator.Day>, reuse: List<Long>): List<Long> = db.withTransaction {
        val ids = mutableListOf<Long>()
        days.forEachIndexed { di, d ->
            val old = reuse.getOrNull(di)?.let { dao.routineOnce(it) }
            val rid = if (old != null) {
                dao.updateRoutine(old.copy(name = d.name, notes = d.tip))
                dao.routineItemsOnce(old.id).forEach { dao.deleteRoutineItem(it.id) }
                old.id
            } else dao.insertRoutine(Routine(name = d.name, notes = d.tip))
            ids += rid
            d.items.forEachIndexed { pos, item ->
                val c = item.choice
                val exId = c.existingId
                    ?: dao.exerciseByName(c.name)?.id
                    ?: dao.insertExercise(Exercise(name = c.name, muscleGroup = c.group, isCustom = true))
                item.restSeconds?.let { r ->
                    dao.exerciseOnce(exId)?.let { e -> if (e.restSeconds != r) dao.updateExercise(e.copy(restSeconds = r)) }
                }
                dao.insertRoutineItem(
                    RoutineExercise(
                        routineId = rid, exerciseId = exId, position = pos,
                        targetSets = item.sets, warmupSets = item.warmup, repRange = item.reps,
                        warmupRange = if (item.warmup > 0) "8-10" else "",
                    ),
                )
            }
        }
        reuse.drop(days.size).forEach { id -> dao.routineOnce(id)?.let { dao.deleteRoutine(it) } }
        ids
    }

    suspend fun overview(plan: TrainerStore.Plan): TrainerOverview {
        val all = dao.allRoutinesOnce().associateBy { it.id }
        val routines = plan.routineIds.mapNotNull { all[it] }
        val exercises = dao.allExercisesOnce().associateBy { it.id }
        val workouts = dao.allWorkoutsOnce().filter { it.endTime != null && it.startTime >= plan.startedAt }
        val planIds = routines.map { it.id }.toSet()
        val inPlan = workouts.filter { it.routineId in planIds }
        val last = inPlan.maxByOrNull { it.startTime }
        val next = if (routines.isEmpty()) null else {
            val i = routines.indexOfFirst { it.id == last?.routineId }
            routines[(i + 1) % routines.size]
        }
        val weekStart = weekStart(LocalDate.now()).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val doneWeek = inPlan.filter { it.startTime >= weekStart }.mapNotNull { it.routineId }.toSet()
        val itemsByRoutine = routines.associate { it.id to dao.routineItemsOnce(it.id) }
        val planned = mutableMapOf<String, Int>()
        itemsByRoutine.values.flatten().forEach { item ->
            val g = exercises[item.exerciseId]?.muscleGroup ?: "Outros"
            planned[g] = (planned[g] ?: 0) + item.targetSets
        }
        val nextEx = next?.let { r ->
            itemsByRoutine[r.id].orEmpty().mapNotNull { item ->
                val e = exercises[item.exerciseId] ?: return@mapNotNull null
                if (e.muscleGroup == "Cardio") return@mapNotNull null
                PlanExercise(
                    e.id, e.name, e.muscleGroup, item.targetSets, item.repRange,
                    Progression.suggest(e.name, item.repRange, dao.lastSetsFor(e.id, -1)),
                )
            }
        } ?: emptyList()
        val planDays = routines.map { r ->
            PlanDay(r, itemsByRoutine[r.id].orEmpty().mapNotNull { item ->
                val e = exercises[item.exerciseId] ?: return@mapNotNull null
                PlanDayItem(e.id, e.name, e.muscleGroup, item.targetSets, item.repRange)
            })
        }
        return TrainerOverview(routines, next, doneWeek, nextEx, planned, inPlan.size, planDays)
    }
}
