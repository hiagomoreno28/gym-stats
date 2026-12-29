package com.hiago.forja.repo

import androidx.room.withTransaction
import com.hiago.forja.data.ForjaDatabase
import com.hiago.forja.data.RecordHit
import com.hiago.forja.data.RecordType
import com.hiago.forja.data.Records
import com.hiago.forja.data.Routine
import com.hiago.forja.data.RoutineExercise
import com.hiago.forja.data.SetType
import com.hiago.forja.data.Workout
import com.hiago.forja.data.WorkoutSet
import com.hiago.forja.e1rm
import com.hiago.forja.fmtKg

data class ExerciseReport(val exerciseId: Long, val name: String, val group: String, val sets: Int, val bestSet: String, val records: List<RecordHit>)

data class WorkoutReport(
    val workout: Workout,
    val durationMs: Long,
    val volume: Double,
    val sets: Int,
    val exercises: List<ExerciseReport>,
    val previous: Workout?,
    val prevDurationMs: Long?,
    val prevVolume: Double?,
    val prevSets: Int?,
) {
    val recordCount get() = exercises.sumOf { it.records.size }
}

/** Treinos: começar, preencher séries, reordenar, finalizar e montar o resumo. */
class WorkoutRepository(private val db: ForjaDatabase, private val clock: () -> Long = System::currentTimeMillis) {
    private val dao = db.dao()

    suspend fun startEmpty(title: String): Long =
        dao.insertWorkout(Workout(title = title, startTime = clock()))

    /**
     * Começa um treino a partir da rotina. Cargas e reps vêm da última vez que cada exercício foi feito;
     * [weights] (sugestões do Trainer) substitui a carga das séries normais.
     */
    suspend fun startFromRoutine(routine: Routine, weights: Map<Long, Double> = emptyMap()): Long = db.withTransaction {
        val wid = dao.insertWorkout(Workout(title = routine.name, startTime = clock(), routineId = routine.id))
        dao.routineItemsOnce(routine.id).forEachIndexed { order, item ->
            val last = dao.lastSetsFor(item.exerciseId, wid)
            val lastWarm = last.filter { it.isWarmup }
            val lastWork = last.filter { !it.isWarmup }
            val sets = mutableListOf<WorkoutSet>()
            repeat(item.warmupSets) { i ->
                val ref = lastWarm.getOrNull(i) ?: lastWarm.lastOrNull()
                sets += WorkoutSet(
                    workoutId = wid, exerciseId = item.exerciseId, exerciseOrder = order, setIndex = sets.size,
                    weightKg = ref?.weightKg ?: 0.0,
                    reps = if (item.warmupRange.isBlank()) ref?.reps ?: 0 else 0,
                    isWarmup = true, setType = SetType.WARMUP, targetReps = item.warmupRange,
                )
            }
            repeat(item.targetSets.coerceAtLeast(1)) { i ->
                val ref = lastWork.getOrNull(i) ?: lastWork.lastOrNull()
                val type = ref?.setType?.takeIf { it != SetType.WARMUP } ?: SetType.NORMAL
                sets += WorkoutSet(
                    workoutId = wid, exerciseId = item.exerciseId, exerciseOrder = order, setIndex = sets.size,
                    weightKg = weights[item.exerciseId]?.takeIf { it > 0 && type == SetType.NORMAL } ?: ref?.weightKg ?: 0.0,
                    reps = if (item.repRange.isBlank()) ref?.reps ?: 0 else 0,
                    setType = type, targetReps = item.repRange,
                )
            }
            dao.insertSets(sets)
        }
        wid
    }

    /** Treino novo repetindo um treino do histórico. */
    suspend fun repeat(source: Workout): Long = db.withTransaction {
        val wid = dao.insertWorkout(Workout(title = source.title, startTime = clock(), routineId = source.routineId))
        dao.insertSets(dao.setsForWorkoutOnce(source.id).map { it.copy(id = 0, workoutId = wid, done = false) })
        wid
    }

    suspend fun addExercises(workout: Workout, exerciseIds: List<Long>) = db.withTransaction {
        var order = dao.maxExerciseOrder(workout.id) + 1
        for (exId in exerciseIds) {
            val last = dao.lastSetsFor(exId, workout.id)
            val count = if (last.isEmpty()) 3 else last.size
            dao.insertSets(prefilled(workout.id, exId, order++, count, last, done = workout.endTime != null))
        }
    }

    private fun prefilled(workoutId: Long, exerciseId: Long, order: Int, count: Int, last: List<WorkoutSet>, done: Boolean) =
        (0 until count).map { i ->
            val ref = last.getOrNull(i) ?: last.lastOrNull()
            WorkoutSet(
                workoutId = workoutId, exerciseId = exerciseId, exerciseOrder = order, setIndex = i,
                weightKg = ref?.weightKg ?: 0.0, reps = ref?.reps ?: 0, isWarmup = ref?.isWarmup ?: false, done = done,
                setType = ref?.setType ?: SetType.NORMAL,
            )
        }

    suspend fun addSet(workout: Workout, exerciseId: Long, order: Int) {
        val existing = dao.setsForWorkoutOnce(workout.id).filter { it.exerciseOrder == order }
        val ref = existing.lastOrNull()
        dao.insertSet(
            WorkoutSet(
                workoutId = workout.id, exerciseId = exerciseId, exerciseOrder = order,
                setIndex = (existing.maxOfOrNull { it.setIndex } ?: -1) + 1,
                weightKg = ref?.weightKg ?: 0.0, reps = ref?.reps ?: 0,
                done = workout.endTime != null,
                targetReps = existing.lastOrNull { !it.isWarmup }?.targetReps ?: "",
            )
        )
    }

    suspend fun setWeight(id: Long, kg: Double) = dao.setWeight(id, kg)
    suspend fun setReps(id: Long, reps: Int) = dao.setReps(id, reps)
    suspend fun setSetType(id: Long, type: String) = dao.setType(id, type)
    /** Apaga a série e devolve como ela era, para poder desfazer. */
    suspend fun deleteSet(id: Long): WorkoutSet? {
        val s = dao.setOnce(id) ?: return null
        dao.deleteSet(id)
        return s
    }

    suspend fun restoreSet(s: WorkoutSet) { dao.insertSet(s) }

    suspend fun copyIntoSet(id: Long, kg: Double, reps: Int) = db.withTransaction {
        dao.setWeight(id, kg)
        dao.setReps(id, reps)
    }

    /**
     * Marca ou desmarca a série. Sem reps digitadas, usa a meta da rotina (primeiro número da faixa).
     * Devolve os recordes batidos (só quando marca uma série num treino em andamento).
     */
    suspend fun toggleDone(set: WorkoutSet, workoutActive: Boolean, workoutStart: Long): List<RecordHit> {
        val nowDone = !set.done
        var reps = set.reps
        if (nowDone && set.reps == 0) {
            Regex("\\d+").find(set.targetReps)?.value?.toIntOrNull()?.let { dao.setReps(set.id, it); reps = it }
        }
        dao.setDone(set.id, nowDone)
        if (!nowDone || !workoutActive) return emptyList()
        return Records.hits(set.copy(done = true, reps = reps), dao.bestsBefore(set.exerciseId, workoutStart))
    }

    /** Tira o exercício do treino e devolve as séries que tinha, para poder desfazer. */
    suspend fun removeExercise(workoutId: Long, order: Int): List<WorkoutSet> = db.withTransaction {
        val removed = dao.setsForWorkoutOnce(workoutId).filter { it.exerciseOrder == order }
        dao.deleteExerciseFromWorkout(workoutId, order)
        // reordena para não deixar buracos
        val sets = dao.setsForWorkoutOnce(workoutId)
        val orders = sets.map { it.exerciseOrder }.distinct().sorted()
        dao.updateSets(sets.map { it.copy(exerciseOrder = orders.indexOf(it.exerciseOrder)) })
        removed
    }

    /** Devolve o exercício removido para a mesma posição, mantendo o que foi mexido depois nos outros. */
    suspend fun restoreExercise(workoutId: Long, removed: List<WorkoutSet>) {
        if (removed.isEmpty()) return
        db.withTransaction {
            val order = removed.first().exerciseOrder
            dao.shiftExerciseOrders(workoutId, order)
            dao.insertSets(removed)
        }
    }

    /** O que havia antes de [replaceExercise], para poder desfazer. */
    data class ReplacedExercise(val workoutId: Long, val exerciseId: Long, val sets: List<WorkoutSet>)

    /**
     * Troca o exercício da posição [order] por [newExerciseId], com as mesmas séries, tipos e metas de reps.
     * Séries feitas mantêm carga e reps. As que faltam vêm com o que foi feito da última vez no exercício novo
     * (ou vazias, porque a carga do exercício antigo não serve para outro).
     *
     * Com [keepDone], as séries já feitas continuam no exercício antigo e só as que faltam vão para o novo,
     * que entra logo abaixo.
     */
    suspend fun replaceExercise(workoutId: Long, order: Int, newExerciseId: Long, keepDone: Boolean = false): ReplacedExercise? = db.withTransaction {
        val old = dao.setsForWorkoutOnce(workoutId).filter { it.exerciseOrder == order }
        val oldId = old.firstOrNull()?.exerciseId
        if (oldId == null || oldId == newExerciseId) return@withTransaction null
        val last = dao.lastSetsFor(newExerciseId, workoutId)
        val lastWarm = last.filter { it.isWarmup }
        val lastWork = last.filter { !it.isWarmup }
        var warm = 0
        var work = 0
        val split = keepDone && old.any { it.done } && old.any { !it.done }
        val moving = if (split) old.filter { !it.done } else old
        if (split) dao.shiftExerciseOrders(workoutId, order + 1)
        dao.updateSets(moving.mapIndexed { i, s ->
            val refs = if (s.isWarmup) lastWarm else lastWork
            val ref = refs.getOrNull(if (s.isWarmup) warm++ else work++) ?: refs.lastOrNull()
            val moved = s.copy(exerciseId = newExerciseId, exerciseOrder = if (split) order + 1 else order, setIndex = i)
            if (s.done) moved
            else moved.copy(weightKg = ref?.weightKg ?: 0.0, reps = if (s.targetReps.isBlank()) ref?.reps ?: 0 else 0)
        })
        ReplacedExercise(workoutId, oldId, old)
    }

    /** Desfaz [replaceExercise], mantendo as séries marcadas ou adicionadas depois da troca. */
    suspend fun undoReplace(r: ReplacedExercise) = db.withTransaction {
        val all = dao.setsForWorkoutOnce(r.workoutId)
        val before = r.sets.associateBy { it.id }
        val orders = all.filter { it.id in before }.map { it.exerciseOrder }.toSet()
        if (orders.isEmpty()) return@withTransaction
        val target = orders.min()
        val (block, others) = all.partition { it.exerciseOrder in orders }
        val restored = block.map { s ->
            val old = before[s.id]
            if (old == null || s.done != old.done) s.copy(exerciseId = r.exerciseId, setIndex = old?.setIndex ?: s.setIndex) else old
        }.sortedWith(compareBy({ it.id !in before }, { it.setIndex }))
            .mapIndexed { i, s -> s.copy(exerciseOrder = target, setIndex = i) }
        // junta os dois blocos num só sem deixar buraco na ordem
        val left = (others.map { it.exerciseOrder } + target).distinct().sorted()
        dao.updateSets((restored + others).map { it.copy(exerciseOrder = left.indexOf(it.exerciseOrder)) })
    }

    suspend fun moveExercise(workoutId: Long, order: Int, delta: Int) = db.withTransaction {
        val sets = dao.setsForWorkoutOnce(workoutId)
        val target = order + delta
        if (sets.none { it.exerciseOrder == target }) return@withTransaction
        dao.updateSets(sets.mapNotNull {
            when (it.exerciseOrder) {
                order -> it.copy(exerciseOrder = target)
                target -> it.copy(exerciseOrder = order)
                else -> null
            }
        })
    }

    suspend fun update(w: Workout) = dao.updateWorkout(w)

    /** Finaliza: descarta as séries não marcadas e grava o horário de fim. */
    suspend fun finish(w: Workout) = db.withTransaction {
        dao.deleteUndoneSets(w.id)
        dao.updateWorkout(w.copy(endTime = clock()))
    }

    data class DeletedWorkout(val workout: Workout, val sets: List<WorkoutSet>)

    /** Exclui o treino e devolve o que tinha, para poder desfazer. */
    suspend fun delete(id: Long): DeletedWorkout? = db.withTransaction {
        val w = dao.workoutOnce(id) ?: return@withTransaction null
        val sets = dao.setsForWorkoutOnce(id)
        dao.deleteWorkout(id)
        DeletedWorkout(w, sets)
    }

    /** Desfaz [delete]. Não devolve um treino em andamento se outro já foi começado. */
    suspend fun restore(d: DeletedWorkout): Boolean = db.withTransaction {
        if (d.workout.endTime == null && dao.activeWorkoutOnce() != null) return@withTransaction false
        dao.insertWorkout(d.workout)
        dao.insertSets(d.sets)
        true
    }

    suspend fun saveAsRoutine(w: Workout): Long = db.withTransaction {
        val rid = dao.insertRoutine(Routine(name = w.title))
        dao.setsForWorkoutOnce(w.id).groupBy { it.exerciseOrder }.toSortedMap().values.forEachIndexed { i, sets ->
            val warm = sets.count { it.isWarmup }
            dao.insertRoutineItem(
                RoutineExercise(
                    routineId = rid, exerciseId = sets.first().exerciseId, position = i,
                    targetSets = (sets.size - warm).coerceAtLeast(1), warmupSets = warm,
                    repRange = sets.firstOrNull { !it.isWarmup }?.targetReps ?: "",
                    warmupRange = sets.firstOrNull { it.isWarmup }?.targetReps ?: "",
                )
            )
        }
        rid
    }

    suspend fun buildReport(workoutId: Long): WorkoutReport? {
        val w = dao.workoutOnce(workoutId) ?: return null
        val all = dao.doneSetsForWorkoutOnce(w.id)
        val work = all.filter { !it.set.isWarmup }
        val exercises = all.groupBy { it.set.exerciseOrder }.toSortedMap().values.map { list ->
            val first = list.first()
            val normal = list.filter { !it.set.isWarmup }
            val bests = dao.bestsBefore(first.set.exerciseId, w.startTime)
            // melhor valor de cada tipo neste treino, comparado com o histórico
            val hits = normal.flatMap { Records.hits(it.set, bests) }
            val records = RecordType.entries.mapNotNull { type -> hits.filter { it.type == type }.maxByOrNull { it.value } }
            val best = normal.maxByOrNull { e1rm(it.set.weightKg, it.set.reps) }
            ExerciseReport(
                first.set.exerciseId, first.exerciseName, first.muscleGroup, normal.size,
                best?.let { "${fmtKg(it.set.weightKg)} kg × ${it.set.reps}" } ?: "–", records,
            )
        }
        val prev = dao.previousSimilar(w.startTime, w.id, w.routineId, w.title)
        val prevSets = prev?.let { p -> dao.setsForWorkoutOnce(p.id).filter { it.done && !it.isWarmup } }
        return WorkoutReport(
            workout = w,
            durationMs = ((w.endTime ?: clock()) - w.startTime).coerceAtLeast(0),
            volume = work.sumOf { it.set.weightKg * it.set.reps },
            sets = work.size,
            exercises = exercises,
            previous = prev,
            prevDurationMs = prev?.let { ((it.endTime ?: it.startTime) - it.startTime).coerceAtLeast(0) },
            prevVolume = prevSets?.sumOf { it.weightKg * it.reps },
            prevSets = prevSets?.size,
        )
    }
}
