package com.hiago.forja

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.hiago.forja.data.BodyLog
import com.hiago.forja.data.Exercise
import com.hiago.forja.data.ExerciseStat
import com.hiago.forja.data.RecordHit
import com.hiago.forja.data.Routine
import com.hiago.forja.data.RoutineExercise
import com.hiago.forja.data.Workout
import com.hiago.forja.data.WorkoutSet
import com.hiago.forja.generator.RoutineGenerator
import com.hiago.forja.goals.Goals
import com.hiago.forja.stats.Progress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.hiago.forja.backup.AutoBackup
import com.hiago.forja.repo.BackupRepository
import com.hiago.forja.repo.FullBackup
import com.hiago.forja.repo.ExerciseRepository
import com.hiago.forja.repo.PlanRepository
import com.hiago.forja.repo.RoutineRepository
import com.hiago.forja.repo.TrainerOverview
import com.hiago.forja.repo.WorkoutReport
import com.hiago.forja.repo.WorkoutRepository
import com.hiago.forja.timer.RestTimer
import com.hiago.forja.trainer.TrainerStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Ponte entre as telas e os dados. A lógica de verdade fica nos repositórios em `repo/`
 * (treinos, exercícios, rotinas, plano do Trainer, backup); aqui só se dispara cada ação
 * numa corrotina e se expõem os fluxos que as telas observam.
 */
class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val forja = app as ForjaApp
    private val db = forja.db
    val dao = db.dao()

    private val workoutsRepo = WorkoutRepository(db)
    private val exercisesRepo = ExerciseRepository(db)
    private val routinesRepo = RoutineRepository(db)
    private val planRepo = PlanRepository(db, app)
    private val backupRepo = BackupRepository(db)
    private val fullBackup = FullBackup(db, app)

    val exercises = dao.exercises().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val routines = dao.routines().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val activeWorkout = dao.activeWorkout().stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val summaries = dao.workoutSummaries().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val workoutDays = dao.finishedStartTimes().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val goalSettings = Goals.settings
    fun updateGoals(s: Goals.Settings) = Goals.update(getApplication(), s)

    // ---------------- Corpo ----------------
    val bodyLogs = dao.bodyLogs().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    fun saveBodyLog(b: BodyLog) = viewModelScope.launch {
        if (b.id == 0L) dao.insertBodyLog(b) else dao.updateBodyLog(b)
    }
    fun deleteBodyLog(id: Long) = viewModelScope.launch {
        val old = bodyLogs.value.firstOrNull { it.id == id }
        dao.deleteBodyLog(id)
        if (old != null) offerUndo("Medição apagada") { dao.insertBodyLog(old) }
    }

    // ---------------- Estatísticas (agregadas no banco) ----------------
    val workoutStats = dao.workoutStats().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val exerciseRecords = dao.exerciseRecords().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    fun exerciseStats(from: Long, to: Long): Flow<List<ExerciseStat>> = dao.exerciseStats(from, to)

    /** Recordes com data, melhores marcas e exercícios estagnados. Calculado fora da thread da tela. */
    data class ProgressOverview(
        val events: List<Progress.PrEvent>,
        val bests: List<Progress.Bests>,
        val stalls: List<Progress.Stall>,
    )

    suspend fun progressOverview(now: Long = System.currentTimeMillis()): ProgressOverview {
        val points = dao.workSetPointsOnce()
        return withContext(Dispatchers.Default) {
            ProgressOverview(Progress.recordEvents(points), Progress.bests(points), Progress.stalls(points, now))
        }
    }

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
        onStarted(workoutsRepo.startEmpty(defaultTitle()))
    }

    /** Botão do widget: continua o treino aberto ou começa um novo. Nunca abre dois treinos ao mesmo tempo. */
    fun handleWidget(action: String, id: Long, open: (Long) -> Unit) = viewModelScope.launch {
        val active = dao.activeWorkoutOnce()
        if (active != null) { open(active.id); return@launch }
        when (action) {
            com.hiago.forja.widget.ForjaWidget.ACTION_ROUTINE -> {
                val r = dao.routineOnce(id)
                open(if (r != null) workoutsRepo.startFromRoutine(r) else workoutsRepo.startEmpty(defaultTitle()))
            }
            com.hiago.forja.widget.ForjaWidget.ACTION_EMPTY -> open(workoutsRepo.startEmpty(defaultTitle()))
            else -> {} // treino já terminou: fica na tela inicial
        }
    }

    fun startFromRoutine(routine: Routine, onStarted: (Long) -> Unit, weights: Map<Long, Double> = emptyMap()) = viewModelScope.launch {
        onStarted(workoutsRepo.startFromRoutine(routine, weights))
    }

    /** Começa a rotina já com as cargas sugeridas pelo Trainer. */
    fun startWithSuggestions(routine: Routine, weights: Map<Long, Double>, onStarted: (Long) -> Unit) =
        startFromRoutine(routine, onStarted, weights)

    /** Começa um treino novo repetindo um treino do histórico. */
    fun repeatWorkout(source: Workout, onStarted: (Long) -> Unit) = viewModelScope.launch {
        onStarted(workoutsRepo.repeat(source))
    }

    fun addExercisesToWorkout(workout: Workout, exerciseIds: List<Long>) = viewModelScope.launch {
        workoutsRepo.addExercises(workout, exerciseIds)
    }

    fun addSet(workout: Workout, exerciseId: Long, order: Int) = viewModelScope.launch { workoutsRepo.addSet(workout, exerciseId, order) }
    fun setWeight(id: Long, kg: Double) = viewModelScope.launch { workoutsRepo.setWeight(id, kg) }
    fun setReps(id: Long, reps: Int) = viewModelScope.launch { workoutsRepo.setReps(id, reps) }
    fun setSetType(id: Long, type: String) = viewModelScope.launch { workoutsRepo.setSetType(id, type) }

    /** Copia carga e reps (ex.: da coluna "Anterior") para a série. */
    fun copyIntoSet(id: Long, kg: Double, reps: Int) = viewModelScope.launch { workoutsRepo.copyIntoSet(id, kg, reps) }
    fun deleteSet(id: Long) = viewModelScope.launch {
        val old = workoutsRepo.deleteSet(id) ?: return@launch
        offerUndo("Série removida") { workoutsRepo.restoreSet(old) }
    }

    fun setExerciseRest(exerciseId: Long, seconds: Int?) = viewModelScope.launch { exercisesRepo.setRest(exerciseId, seconds) }
    fun setExerciseNote(exerciseId: Long, note: String) = viewModelScope.launch { exercisesRepo.setNote(exerciseId, note) }

    /** Recorde batido numa série, para o aviso na tela de treino. */
    data class PrEvent(val exerciseName: String, val hits: List<RecordHit>)
    private val _prEvents = MutableSharedFlow<PrEvent>(extraBufferCapacity = 8)
    val prEvents: SharedFlow<PrEvent> = _prEvents.asSharedFlow()

    fun toggleDone(set: WorkoutSet, restSeconds: Int?, workoutActive: Boolean, exerciseName: String = "", workoutStart: Long = 0L) = viewModelScope.launch {
        val hits = workoutsRepo.toggleDone(set, workoutActive, workoutStart)
        if (hits.isNotEmpty()) {
            _prEvents.tryEmit(PrEvent(exerciseName, hits))
            celebrate()
        }
        val seconds = restSeconds ?: RestTimer.defaultSeconds.value
        if (!set.done && workoutActive && seconds > 0) startRest(seconds)
    }

    fun removeExercise(workoutId: Long, order: Int, name: String = "Exercício") = viewModelScope.launch {
        val removed = workoutsRepo.removeExercise(workoutId, order)
        if (removed.isNotEmpty()) offerUndo("$name removido do treino") { workoutsRepo.restoreExercise(workoutId, removed) }
    }
    /** Troca um exercício do treino por outro. [keepDone] deixa as séries já feitas no exercício antigo. */
    fun replaceExercise(workoutId: Long, order: Int, newExerciseId: Long, oldName: String, keepDone: Boolean = false) = viewModelScope.launch {
        val old = workoutsRepo.replaceExercise(workoutId, order, newExerciseId, keepDone) ?: return@launch
        offerUndo("$oldName substituído") { workoutsRepo.undoReplace(old) }
    }
    fun moveExercise(workoutId: Long, order: Int, delta: Int) = viewModelScope.launch { workoutsRepo.moveExercise(workoutId, order, delta) }

    @Suppress("DEPRECATION")
    private fun celebrate() {
        val v = ctx.getSystemService(android.os.Vibrator::class.java) ?: return
        v.vibrate(android.os.VibrationEffect.createWaveform(longArrayOf(0, 80, 80, 80, 80, 250), -1))
    }

    suspend fun buildReport(workoutId: Long): WorkoutReport? = workoutsRepo.buildReport(workoutId)

    fun updateWorkout(w: Workout) = viewModelScope.launch { workoutsRepo.update(w) }

    fun finishWorkout(w: Workout, onDone: () -> Unit) = viewModelScope.launch {
        workoutsRepo.finish(w)
        skipRest()
        onDone()
        forja.appScope.launch { AutoBackup.runIfDue(forja, db) }
    }

    fun deleteWorkout(id: Long, onDone: () -> Unit = {}) = viewModelScope.launch {
        val old = workoutsRepo.delete(id)
        if (old?.workout?.endTime == null) skipRest()
        onDone()
        if (old != null) offerUndo(if (old.workout.endTime == null) "Treino descartado" else "Treino excluído") {
            if (!workoutsRepo.restore(old)) _messages.tryEmit("Não deu para desfazer: já tem outro treino em andamento.")
        }
    }

    fun saveWorkoutAsRoutine(w: Workout, onDone: (Long) -> Unit) = viewModelScope.launch {
        onDone(workoutsRepo.saveAsRoutine(w))
    }

    private fun defaultTitle(): String = when (java.time.LocalTime.now().hour) {
        in 5..11 -> "Treino da manhã"
        in 12..17 -> "Treino da tarde"
        else -> "Treino da noite"
    }

    // ---------------- Exercícios ----------------
    fun createExercise(name: String, group: String, onCreated: (Long) -> Unit = {}) = viewModelScope.launch {
        exercisesRepo.create(name, group)?.let(onCreated)
    }

    fun updateExercise(e: Exercise) = viewModelScope.launch { exercisesRepo.update(e) }
    fun deleteExercise(e: Exercise, onDone: () -> Unit) = viewModelScope.launch {
        val old = exercisesRepo.delete(e)
        onDone()
        offerUndo("${e.name} excluído") {
            if (!exercisesRepo.restore(old)) _messages.tryEmit("Não deu para desfazer: já existe outro exercício com esse nome.")
        }
    }

    /** Junta o exercício [from] dentro de [to] (útil depois de importar do Hevy). */
    fun mergeExercise(from: Exercise, to: Exercise, onDone: () -> Unit) = viewModelScope.launch {
        exercisesRepo.merge(from, to)
        onDone()
    }

    // ---------------- Rotinas ----------------
    fun createRoutine(onCreated: (Long) -> Unit) = viewModelScope.launch { onCreated(routinesRepo.create()) }
    fun updateRoutine(r: Routine) = viewModelScope.launch { routinesRepo.update(r) }
    fun deleteRoutine(r: Routine, onDone: () -> Unit) = viewModelScope.launch {
        val items = routinesRepo.delete(r)
        onDone()
        offerUndo("Rotina ${r.name} excluída") { routinesRepo.restore(r, items) }
    }
    fun addRoutineItems(routineId: Long, exerciseIds: List<Long>) = viewModelScope.launch { routinesRepo.addItems(routineId, exerciseIds) }
    fun removeRoutineItem(routineId: Long, itemId: Long) = viewModelScope.launch { routinesRepo.removeItem(routineId, itemId) }
    fun replaceRoutineItem(routineId: Long, itemId: Long, newExerciseId: Long, oldName: String) = viewModelScope.launch {
        val oldId = routinesRepo.replaceExercise(routineId, itemId, newExerciseId) ?: return@launch
        offerUndo("$oldName substituído") { routinesRepo.replaceExercise(routineId, itemId, oldId) }
    }
    fun moveRoutineItem(routineId: Long, index: Int, delta: Int) = viewModelScope.launch { routinesRepo.moveItem(routineId, index, delta) }
    fun updateRoutineItem(item: RoutineExercise) = viewModelScope.launch { routinesRepo.updateItem(item) }

    // ---------------- Gerador e Trainer ----------------
    val trainerPlan: StateFlow<TrainerStore.Plan?> = planRepo.plan

    suspend fun generatorKnown(): List<RoutineGenerator.Known> = planRepo.generatorKnown()

    fun saveGenerated(days: List<RoutineGenerator.Day>, input: RoutineGenerator.Input, onDone: (Int) -> Unit) = viewModelScope.launch {
        planRepo.saveGenerated(days, input)
        onDone(days.size)
    }

    fun updatePlanSettings(input: RoutineGenerator.Input, onDone: () -> Unit = {}) = viewModelScope.launch {
        planRepo.updateSettings(input)
        onDone()
    }

    fun restartPlan() = planRepo.restart()
    fun reorderPlan(ids: List<Long>) = planRepo.reorder(ids)
    fun deletePlan() = viewModelScope.launch { planRepo.delete() }
    fun endPlan() = planRepo.end()

    suspend fun trainerOverview(plan: TrainerStore.Plan): TrainerOverview = planRepo.overview(plan)

    // ---------------- Desfazer ----------------
    /** Ação que acabou de apagar algo: a tela mostra a mensagem com o botão "Desfazer". */
    class UndoEvent(val message: String, val undo: suspend () -> Unit)
    private val _undo = MutableSharedFlow<UndoEvent>(extraBufferCapacity = 4)
    val undoEvents: SharedFlow<UndoEvent> = _undo.asSharedFlow()
    /** Avisos curtos sem ação. */
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private fun offerUndo(message: String, undo: suspend () -> Unit) { _undo.tryEmit(UndoEvent(message, undo)) }
    fun undo(e: UndoEvent) = viewModelScope.launch { e.undo() }

    // ---------------- Backup completo ----------------
    val autoBackup = AutoBackup.state

    fun exportFull(uri: Uri, onResult: (String) -> Unit) = viewModelScope.launch {
        val msg = runCatching {
            val json = fullBackup.export()
            ctx.contentResolver.openOutputStream(uri, "wt")?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                ?: error("Não consegui criar o arquivo.")
            "Backup completo salvo: ${fullBackup.inspect(json)}."
        }.getOrElse { "Erro ao salvar o backup: ${it.message}" }
        onResult(msg)
    }

    /** Lê o arquivo escolhido e diz o que tem nele, sem gravar nada. */
    suspend fun inspectFull(uri: Uri): Result<FullBackup.Summary> = runCatching {
        fullBackup.inspect(readText(uri))
    }

    fun restoreFull(uri: Uri, onResult: (String) -> Unit) = viewModelScope.launch {
        val msg = runCatching {
            val s = fullBackup.restore(readText(uri))
            Goals.reload(ctx)
            TrainerStore.reload(ctx)
            RestTimer.reloadDefault(ctx)
            // backup feito antes da tradução ainda tem nomes em inglês
            forja.translateNames()
            "Backup restaurado: $s."
        }.getOrElse { "Erro ao restaurar: ${it.message}" }
        onResult(msg)
    }

    private fun readText(uri: Uri): String =
        ctx.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) } ?: error("Não consegui abrir o arquivo.")

    fun setAutoBackupFolder(uri: Uri?, onResult: (String) -> Unit = {}) = viewModelScope.launch {
        val msg = runCatching {
            AutoBackup.setFolder(ctx, uri)
            if (uri == null) "Backup automático desligado." else "Backup automático ligado. Primeiro arquivo: ${AutoBackup.runNow(ctx, db)}."
        }.getOrElse { "Erro no backup automático: ${it.message}" }
        onResult(msg)
    }

    fun backupNow(onResult: (String) -> Unit) = viewModelScope.launch {
        val msg = runCatching { "Backup salvo: ${AutoBackup.runNow(ctx, db)}." }.getOrElse { "Erro no backup: ${it.message}" }
        onResult(msg)
    }

    // ---------------- Importar / exportar ----------------
    fun importHevy(uri: Uri, onResult: (String) -> Unit) = viewModelScope.launch {
        val msg = runCatching {
            val input = ctx.contentResolver.openInputStream(uri) ?: error("Não consegui abrir o arquivo.")
            val r = input.use { backupRepo.importHevy(it) }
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
            val export = backupRepo.exportCsv()
            ctx.contentResolver.openOutputStream(uri)?.use { it.write(export.csv.toByteArray(Charsets.UTF_8)) }
                ?: error("Não consegui criar o arquivo.")
            "Backup salvo com ${export.workouts} treinos."
        }.getOrElse { "Erro ao exportar: ${it.message}" }
        onResult(msg)
    }
}
