package com.hiago.forja

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.hiago.forja.data.Exercise
import com.hiago.forja.data.HevyCsvImporter
import com.hiago.forja.data.Routine
import com.hiago.forja.data.RoutineExercise
import com.hiago.forja.data.SetType
import com.hiago.forja.data.RecordHit
import com.hiago.forja.data.RecordType
import com.hiago.forja.data.Records
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import com.hiago.forja.data.Workout
import com.hiago.forja.data.WorkoutSet
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.collectLatest
import com.hiago.forja.timer.RestTimer
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val forja = app as ForjaApp
    private val db = forja.db
    val dao = db.dao()

    val exercises = dao.exercises().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val routines = dao.routines().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val activeWorkout = dao.activeWorkout().stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val summaries = dao.workoutSummaries().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val workoutDays = dao.finishedStartTimes().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val goalSettings = com.hiago.forja.goals.Goals.settings
    fun updateGoals(s: com.hiago.forja.goals.Goals.Settings) = com.hiago.forja.goals.Goals.update(getApplication(), s)
    val bodyLogs = dao.bodyLogs().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    fun saveBodyLog(b: com.hiago.forja.data.BodyLog) = viewModelScope.launch {
        if (b.id == 0L) dao.insertBodyLog(b) else dao.updateBodyLog(b)
    }
    fun deleteBodyLog(id: Long) = viewModelScope.launch { dao.deleteBodyLog(id) }
    val setPoints = dao.allSetPoints().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // ---------------- Timer de descanso ----------------
    // O timer de verdade fica em RestTimer (alarme do sistema + notificação); aqui só mostramos.
    private val ctx get() = getApplication<Application>()
    private val _restRemaining = MutableStateFlow<Int?>(null)
    val restRemaining: StateFlow<Int?> = _restRemaining.asStateFlow()
    val restDefault: StateFlow<Int> = RestTimer.defaultSeconds

    init {
        viewModelScope.launch {
            RestTimer.endAt.collectLatest { end ->
                if (end == null) { _restRemaining.value = null; return@collectLatest }
                while (true) {
                    val left = ((end - System.currentTimeMillis()) + 999) / 1000
                    if (left <= 0) {
                        _restRemaining.value = null
                        RestTimer.expireIfDue(ctx)
                        break
                    }
                    _restRemaining.value = left.toInt()
                    delay(250)
                }
            }
        }
        // mantém a notificação do treino em dia com o treino ativo
        viewModelScope.launch {
            dao.activeWorkout().collect { w -> RestTimer.setWorkout(ctx, w?.title, w?.startTime ?: 0L) }
        }
    }

    fun startRest(seconds: Int = RestTimer.defaultSeconds.value) = RestTimer.start(ctx, seconds)
    fun adjustRest(deltaSeconds: Int) = RestTimer.adjust(ctx, deltaSeconds)
    fun skipRest() = RestTimer.skip(ctx)

    // ---------------- Treinos ----------------
    fun startEmptyWorkout(onStarted: (Long) -> Unit) = viewModelScope.launch {
        val id = dao.insertWorkout(Workout(title = defaultTitle(), startTime = System.currentTimeMillis()))
        onStarted(id)
    }

    /** Botão do widget: continua o treino aberto ou começa um novo. Nunca abre dois treinos ao mesmo tempo. */
    fun handleWidget(action: String, id: Long, open: (Long) -> Unit) = viewModelScope.launch {
        val active = dao.activeWorkoutOnce()
        if (active != null) { open(active.id); return@launch }
        when (action) {
            com.hiago.forja.widget.ForjaWidget.ACTION_ROUTINE -> {
                val r = dao.routineOnce(id)
                if (r != null) startFromRoutine(r, open) else startEmptyWorkout(open)
            }
            com.hiago.forja.widget.ForjaWidget.ACTION_EMPTY -> startEmptyWorkout(open)
            else -> {} // treino já terminou: fica na tela inicial
        }
    }

    fun startFromRoutine(routine: Routine, onStarted: (Long) -> Unit, weights: Map<Long, Double> = emptyMap()) = viewModelScope.launch {
        val id = db.withTransaction {
            val wid = dao.insertWorkout(Workout(title = routine.name, startTime = System.currentTimeMillis(), routineId = routine.id))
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
        onStarted(id)
    }

    /** Começa um treino novo repetindo um treino do histórico. */
    fun repeatWorkout(source: Workout, onStarted: (Long) -> Unit) = viewModelScope.launch {
        val id = db.withTransaction {
            val wid = dao.insertWorkout(Workout(title = source.title, startTime = System.currentTimeMillis(), routineId = source.routineId))
            val copies = dao.setsForWorkoutOnce(source.id).map { it.copy(id = 0, workoutId = wid, done = false) }
            dao.insertSets(copies)
            wid
        }
        onStarted(id)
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

    fun addExercisesToWorkout(workout: Workout, exerciseIds: List<Long>) = viewModelScope.launch {
        db.withTransaction {
            var order = dao.maxExerciseOrder(workout.id) + 1
            for (exId in exerciseIds) {
                val last = dao.lastSetsFor(exId, workout.id)
                val count = if (last.isEmpty()) 3 else last.size
                dao.insertSets(prefilled(workout.id, exId, order++, count, last, done = workout.endTime != null))
            }
        }
    }

    fun addSet(workout: Workout, exerciseId: Long, order: Int) = viewModelScope.launch {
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

    fun setWeight(id: Long, kg: Double) = viewModelScope.launch { dao.setWeight(id, kg) }
    fun setReps(id: Long, reps: Int) = viewModelScope.launch { dao.setReps(id, reps) }
    fun setSetType(id: Long, type: String) = viewModelScope.launch { dao.setType(id, type) }

    /** Copia carga e reps (ex.: da coluna "Anterior") para a série. */
    fun copyIntoSet(id: Long, kg: Double, reps: Int) = viewModelScope.launch {
        dao.setWeight(id, kg)
        dao.setReps(id, reps)
    }

    fun setExerciseRest(exerciseId: Long, seconds: Int?) = viewModelScope.launch {
        dao.exerciseOnce(exerciseId)?.let { dao.updateExercise(it.copy(restSeconds = seconds)) }
    }

    fun setExerciseNote(exerciseId: Long, note: String) = viewModelScope.launch {
        dao.exerciseOnce(exerciseId)?.let { dao.updateExercise(it.copy(note = note.trim())) }
    }
    fun deleteSet(id: Long) = viewModelScope.launch { dao.deleteSet(id) }

    /** Recorde batido numa série, para o aviso na tela de treino. */
    data class PrEvent(val exerciseName: String, val hits: List<RecordHit>)
    private val _prEvents = MutableSharedFlow<PrEvent>(extraBufferCapacity = 8)
    val prEvents: SharedFlow<PrEvent> = _prEvents.asSharedFlow()

    fun toggleDone(set: WorkoutSet, restSeconds: Int?, workoutActive: Boolean, exerciseName: String = "", workoutStart: Long = 0L) = viewModelScope.launch {
        val nowDone = !set.done
        var reps = set.reps
        if (nowDone && set.reps == 0) {
            // sem reps digitadas: usa a meta da rotina (primeiro número da faixa)
            Regex("\\d+").find(set.targetReps)?.value?.toIntOrNull()?.let { dao.setReps(set.id, it); reps = it }
        }
        dao.setDone(set.id, nowDone)
        if (nowDone && workoutActive) {
            val hits = Records.hits(set.copy(done = true, reps = reps), dao.bestsBefore(set.exerciseId, workoutStart))
            if (hits.isNotEmpty()) {
                _prEvents.tryEmit(PrEvent(exerciseName, hits))
                celebrate()
            }
        }
        val seconds = restSeconds ?: RestTimer.defaultSeconds.value
        if (nowDone && workoutActive && seconds > 0) startRest(seconds)
    }

    fun removeExercise(workoutId: Long, order: Int) = viewModelScope.launch {
        db.withTransaction {
            dao.deleteExerciseFromWorkout(workoutId, order)
            // reordena para não deixar buracos
            val sets = dao.setsForWorkoutOnce(workoutId)
            val orders = sets.map { it.exerciseOrder }.distinct().sorted()
            dao.updateSets(sets.map { it.copy(exerciseOrder = orders.indexOf(it.exerciseOrder)) })
        }
    }

    fun moveExercise(workoutId: Long, order: Int, delta: Int) = viewModelScope.launch {
        db.withTransaction {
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
    }

    @Suppress("DEPRECATION")
    private fun celebrate() {
        val v = ctx.getSystemService(android.os.Vibrator::class.java) ?: return
        v.vibrate(android.os.VibrationEffect.createWaveform(longArrayOf(0, 80, 80, 80, 80, 250), -1))
    }

    // ---------------- Resumo do treino ----------------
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

    suspend fun buildReport(workoutId: Long): WorkoutReport? {
        val w = dao.workoutOnce(workoutId) ?: return null
        val all = dao.allDoneSetsOnce().filter { it.set.workoutId == w.id }
        val work = all.filter { !it.set.isWarmup }
        val exercises = all.groupBy { it.set.exerciseOrder }.toSortedMap().values.map { list ->
            val first = list.first()
            val normal = list.filter { !it.set.isWarmup }
            val bests = dao.bestsBefore(first.set.exerciseId, w.startTime)
            // melhor valor de cada tipo neste treino, comparado com o histórico
            val records = RecordType.entries.mapNotNull { type ->
                normal.flatMap { Records.hits(it.set, bests) }.filter { it.type == type }.maxByOrNull { it.value }
            }
            val best = normal.maxByOrNull { com.hiago.forja.e1rm(it.set.weightKg, it.set.reps) }
            ExerciseReport(
                first.set.exerciseId, first.exerciseName, first.muscleGroup, normal.size,
                best?.let { "${fmtKg(it.set.weightKg)} kg × ${it.set.reps}" } ?: "–", records,
            )
        }
        val prev = dao.previousSimilar(w.startTime, w.id, w.routineId, w.title)
        val prevSets = prev?.let { p -> dao.setsForWorkoutOnce(p.id).filter { it.done && !it.isWarmup } }
        return WorkoutReport(
            workout = w,
            durationMs = ((w.endTime ?: System.currentTimeMillis()) - w.startTime).coerceAtLeast(0),
            volume = work.sumOf { it.set.weightKg * it.set.reps },
            sets = work.size,
            exercises = exercises,
            previous = prev,
            prevDurationMs = prev?.let { ((it.endTime ?: it.startTime) - it.startTime).coerceAtLeast(0) },
            prevVolume = prevSets?.sumOf { it.weightKg * it.reps },
            prevSets = prevSets?.size,
        )
    }

    fun updateWorkout(w: Workout) = viewModelScope.launch { dao.updateWorkout(w) }

    fun finishWorkout(w: Workout, onDone: () -> Unit) = viewModelScope.launch {
        dao.deleteUndoneSets(w.id)
        dao.updateWorkout(w.copy(endTime = System.currentTimeMillis()))
        skipRest()
        onDone()
    }

    fun deleteWorkout(id: Long, onDone: () -> Unit = {}) = viewModelScope.launch {
        dao.deleteWorkout(id)
        skipRest()
        onDone()
    }

    fun saveWorkoutAsRoutine(w: Workout, onDone: (Long) -> Unit) = viewModelScope.launch {
        val rid = db.withTransaction {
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
        onDone(rid)
    }

    private fun defaultTitle(): String {
        val h = java.time.LocalTime.now().hour
        return when (h) {
            in 5..11 -> "Treino da manhã"
            in 12..17 -> "Treino da tarde"
            else -> "Treino da noite"
        }
    }

    // ---------------- Exercícios ----------------
    fun createExercise(name: String, group: String, onCreated: (Long) -> Unit = {}) = viewModelScope.launch {
        val clean = name.trim()
        if (clean.isEmpty()) return@launch
        val existing = dao.exerciseByName(clean)
        val id = existing?.id ?: dao.insertExercise(Exercise(name = clean, muscleGroup = group, isCustom = true))
        onCreated(id)
    }

    fun updateExercise(e: Exercise) = viewModelScope.launch {
        // nome é único; se já existir outro com o mesmo nome, ignora (use "Juntar" para unir)
        runCatching { dao.updateExercise(e) }
    }
    fun deleteExercise(e: Exercise, onDone: () -> Unit) = viewModelScope.launch { dao.deleteExercise(e); onDone() }

    /** Junta o exercício [from] dentro de [to] (útil depois de importar do Hevy). */
    fun mergeExercise(from: Exercise, to: Exercise, onDone: () -> Unit) = viewModelScope.launch {
        db.withTransaction {
            dao.moveSets(from.id, to.id)
            dao.moveRoutineItems(from.id, to.id)
            dao.deleteExercise(from)
        }
        onDone()
    }

    // ---------------- Rotinas ----------------
    // ---------------- Gerador de rotinas ----------------
    suspend fun generatorKnown(): List<com.hiago.forja.generator.RoutineGenerator.Known> {
        val usage = dao.exerciseUsage().associate { it.id to it.n }
        return dao.allExercisesOnce().map { com.hiago.forja.generator.RoutineGenerator.Known(it.id, it.name, usage[it.id] ?: 0) }
    }

    fun saveGenerated(
        days: List<com.hiago.forja.generator.RoutineGenerator.Day>,
        input: com.hiago.forja.generator.RoutineGenerator.Input,
        onDone: (Int) -> Unit,
    ) = viewModelScope.launch {
        // plano novo: rotinas novas (as do plano antigo continuam salvas na tela Treino)
        val ids = writePlanRoutines(days, emptyList())
        savePlan(ids, input, System.currentTimeMillis())
        onDone(days.size)
    }

    private fun savePlan(ids: List<Long>, input: com.hiago.forja.generator.RoutineGenerator.Input, start: Long) {
        val split = com.hiago.forja.generator.RoutineGenerator.splitsFor(input.days).let { it[input.split.coerceIn(0, it.size - 1)] }
        com.hiago.forja.trainer.TrainerStore.save(
            getApplication(),
            com.hiago.forja.trainer.TrainerStore.Plan(ids, split.label, input.goal.label, input.days, start, input = input),
        )
    }

    /** Grava os dias gerados. Reaproveita as rotinas de [reuse] (mesmo id, conteúdo novo) e apaga as que sobrarem. */
    private suspend fun writePlanRoutines(
        days: List<com.hiago.forja.generator.RoutineGenerator.Day>,
        reuse: List<Long>,
    ): List<Long> {
        val ids = mutableListOf<Long>()
        db.withTransaction {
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
                        dao.allExercisesOnce().firstOrNull { it.id == exId }?.let { e -> if (e.restSeconds != r) dao.updateExercise(e.copy(restSeconds = r)) }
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
        }
        return ids
    }

    /** Muda as configurações do plano e gera de novo, mantendo as mesmas rotinas e a data de início. */
    fun updatePlanSettings(input: com.hiago.forja.generator.RoutineGenerator.Input, onDone: () -> Unit = {}) = viewModelScope.launch {
        val plan = com.hiago.forja.trainer.TrainerStore.plan.value
        val days = com.hiago.forja.generator.RoutineGenerator.generate(input, generatorKnown())
        val ids = writePlanRoutines(days, plan?.routineIds ?: emptyList())
        savePlan(ids, input, plan?.startedAt ?: System.currentTimeMillis())
        onDone()
    }

    fun restartPlan() {
        val p = com.hiago.forja.trainer.TrainerStore.plan.value ?: return
        com.hiago.forja.trainer.TrainerStore.save(getApplication(), p.copy(startedAt = System.currentTimeMillis()))
    }

    fun reorderPlan(ids: List<Long>) {
        val p = com.hiago.forja.trainer.TrainerStore.plan.value ?: return
        com.hiago.forja.trainer.TrainerStore.save(getApplication(), p.copy(routineIds = ids))
    }

    /** Exclui o plano e as rotinas dele. */
    fun deletePlan() = viewModelScope.launch {
        val p = com.hiago.forja.trainer.TrainerStore.plan.value ?: return@launch
        p.routineIds.forEach { id -> dao.routineOnce(id)?.let { dao.deleteRoutine(it) } }
        com.hiago.forja.trainer.TrainerStore.save(getApplication(), null)
    }

    // ---------------- Trainer ----------------
    val trainerPlan = com.hiago.forja.trainer.TrainerStore.plan

    fun endPlan() = com.hiago.forja.trainer.TrainerStore.save(getApplication(), null)

    data class PlanExercise(
        val exerciseId: Long, val name: String, val group: String, val sets: Int, val range: String,
        val suggestion: com.hiago.forja.trainer.Progression.Suggestion,
    )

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

    data class PlanDay(val routine: Routine, val items: List<PlanDayItem>)
    data class PlanDayItem(val exerciseId: Long, val name: String, val group: String, val sets: Int, val range: String)

    suspend fun trainerOverview(plan: com.hiago.forja.trainer.TrainerStore.Plan): TrainerOverview {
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
        val weekStart = com.hiago.forja.weekStart(java.time.LocalDate.now())
            .atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val doneWeek = inPlan.filter { it.startTime >= weekStart }.mapNotNull { it.routineId }.toSet()
        val planned = mutableMapOf<String, Int>()
        routines.forEach { r ->
            dao.routineItemsOnce(r.id).forEach { item ->
                val g = exercises[item.exerciseId]?.muscleGroup ?: "Outros"
                planned[g] = (planned[g] ?: 0) + item.targetSets
            }
        }
        val nextEx = next?.let { r ->
            dao.routineItemsOnce(r.id).mapNotNull { item ->
                val e = exercises[item.exerciseId] ?: return@mapNotNull null
                if (e.muscleGroup == "Cardio") return@mapNotNull null
                PlanExercise(
                    e.id, e.name, e.muscleGroup, item.targetSets, item.repRange,
                    com.hiago.forja.trainer.Progression.suggest(e.name, item.repRange, dao.lastSetsFor(e.id, -1)),
                )
            }
        } ?: emptyList()
        val planDays = routines.map { r ->
            PlanDay(r, dao.routineItemsOnce(r.id).mapNotNull { item ->
                val e = exercises[item.exerciseId] ?: return@mapNotNull null
                PlanDayItem(e.id, e.name, e.muscleGroup, item.targetSets, item.repRange)
            })
        }
        return TrainerOverview(routines, next, doneWeek, nextEx, planned, inPlan.size, planDays)
    }

    /** Começa a rotina já com as cargas sugeridas pelo Trainer. */
    fun startWithSuggestions(routine: Routine, weights: Map<Long, Double>, onStarted: (Long) -> Unit) =
        startFromRoutine(routine, onStarted, weights)

    fun createRoutine(onCreated: (Long) -> Unit) = viewModelScope.launch {
        onCreated(dao.insertRoutine(Routine(name = "Nova rotina")))
    }

    fun updateRoutine(r: Routine) = viewModelScope.launch { dao.updateRoutine(r) }
    fun deleteRoutine(r: Routine, onDone: () -> Unit) = viewModelScope.launch { dao.deleteRoutine(r); onDone() }

    fun addRoutineItems(routineId: Long, exerciseIds: List<Long>) = viewModelScope.launch {
        var pos = dao.routineItemsOnce(routineId).size
        exerciseIds.forEach { dao.insertRoutineItem(RoutineExercise(routineId = routineId, exerciseId = it, position = pos++)) }
    }

    fun removeRoutineItem(routineId: Long, itemId: Long) = viewModelScope.launch {
        dao.deleteRoutineItem(itemId)
        dao.updateRoutineItems(dao.routineItemsOnce(routineId).mapIndexed { i, it -> it.copy(position = i) })
    }

    fun moveRoutineItem(routineId: Long, index: Int, delta: Int) = viewModelScope.launch {
        val items = dao.routineItemsOnce(routineId).toMutableList()
        val target = index + delta
        if (target !in items.indices) return@launch
        val tmp = items[index]; items[index] = items[target]; items[target] = tmp
        dao.updateRoutineItems(items.mapIndexed { i, it -> it.copy(position = i) })
    }

    fun updateRoutineItem(item: RoutineExercise) = viewModelScope.launch {
        dao.updateRoutineItems(listOf(item.copy(targetSets = item.targetSets.coerceIn(1, 20), warmupSets = item.warmupSets.coerceIn(0, 10))))
    }

    // ---------------- Importar / exportar ----------------
    fun importHevy(uri: Uri, onResult: (String) -> Unit) = viewModelScope.launch {
        val msg = runCatching {
            val input = getApplication<Application>().contentResolver.openInputStream(uri)
                ?: error("Não consegui abrir o arquivo.")
            val r = HevyCsvImporter(db).import(input)
            buildString {
                append("Importados ${r.workouts} treinos e ${r.sets} séries.")
                if (r.newExercises > 0) append(" ${r.newExercises} exercícios novos foram criados.")
                if (r.skipped > 0) append(" ${r.skipped} treinos já existiam e foram ignorados.")
            }
        }.getOrElse { "Erro ao importar: ${it.message}" }
        onResult(msg)
    }

    /** Exporta no mesmo formato do Hevy, para poder reimportar depois. */
    fun exportCsv(uri: Uri, onResult: (String) -> Unit) = viewModelScope.launch {
        val msg = runCatching {
            val fmt = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.ENGLISH)
            fun d(ms: Long) = fmt.format(Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()))
            fun q(s: String) = "\"" + s.replace("\"", "\"\"") + "\""
            val workouts = dao.finishedWorkoutsOnce().associateBy { it.id }
            val sets = dao.allDoneSetsOnce()
            val sb = StringBuilder("title,start_time,end_time,description,exercise_title,set_index,set_type,weight_kg,reps\n")
            for (s in sets) {
                val w = workouts[s.set.workoutId] ?: continue
                sb.append(listOf(
                    q(w.title), q(d(w.startTime)), q(d(w.endTime ?: w.startTime)), q(w.notes), q(s.exerciseName),
                    s.set.setIndex.toString(), q(when (s.set.setType) { SetType.DROP -> "dropset"; else -> s.set.setType }),
                    fmtKg(s.set.weightKg), s.set.reps.toString(),
                ).joinToString(",")).append('\n')
            }
            getApplication<Application>().contentResolver.openOutputStream(uri)?.use {
                it.write(sb.toString().toByteArray(Charsets.UTF_8))
            } ?: error("Não consegui criar o arquivo.")
            "Backup salvo com ${workouts.size} treinos."
        }.getOrElse { "Erro ao exportar: ${it.message}" }
        onResult(msg)
    }
}
