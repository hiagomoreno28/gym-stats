package com.hiago.forja

import android.app.Application
import com.hiago.forja.data.ExerciseNames
import com.hiago.forja.data.ForjaDatabase
import androidx.room.withTransaction
import com.hiago.forja.data.MuscleGuess
import com.hiago.forja.data.TextRepair
import com.hiago.forja.data.Seed
import com.hiago.forja.trainer.TrainerStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

class ForjaApp : Application() {
    /** Conserta acentos embaralhados de importações antigas do Hevy (ex.: "P锚ndulo" -> "Pêndulo"). */
    private suspend fun repairText() = db.withTransaction {
        val dao = db.dao()
        for (e in dao.allExercisesOnce()) {
            val fixedName = TextRepair.fix(e.name)
            val fixedNote = TextRepair.fix(e.note)
            if (fixedName == e.name && fixedNote == e.note) continue
            val other = dao.exerciseByName(fixedName)
            if (other != null && other.id != e.id) {
                // já existe um exercício com o nome certo: junta os dois
                dao.moveSets(e.id, other.id)
                dao.moveRoutineItems(e.id, other.id)
                dao.deleteExercise(e)
            } else {
                val group = if (e.muscleGroup == "Outros") MuscleGuess.guess(fixedName) else e.muscleGroup
                dao.updateExercise(e.copy(name = fixedName, note = fixedNote, muscleGroup = group))
            }
        }
        for (w in dao.allWorkoutsOnce()) {
            val t = TextRepair.fix(w.title)
            val n = TextRepair.fix(w.notes)
            if (t != w.title || n != w.notes) dao.updateWorkout(w.copy(title = t, notes = n))
        }
        for (r in dao.allRoutinesOnce()) {
            val n = TextRepair.fix(r.name)
            val o = TextRepair.fix(r.notes)
            if (n != r.name || o != r.notes) dao.updateRoutine(r.copy(name = n, notes = o))
        }
    }

    /** Nomes de exercícios do Hevy (em inglês) para o português, no catálogo e nos excluídos do Trainer. */
    suspend fun translateNames() {
        ExerciseNames.translateCatalog(db)
        val plan = TrainerStore.plan.value ?: return
        val input = plan.input ?: return
        val excluded = ExerciseNames.translateExcluded(input.excluded)
        if (excluded != input.excluded) TrainerStore.save(this, plan.copy(input = input.copy(excluded = excluded)))
    }

    val db: ForjaDatabase by lazy { ForjaDatabase.create(this) }
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        com.hiago.forja.timer.RestTimer.init(this)
        com.hiago.forja.goals.Goals.init(this)
        TrainerStore.init(this)
        com.hiago.forja.backup.AutoBackup.init(this)
        // mantém o widget da tela inicial em dia com o banco
        appScope.launch {
            val dao = db.dao()
            combine(
                dao.activeWorkout(), dao.finishedStartTimes(), dao.routines(), com.hiago.forja.goals.Goals.settings,
            ) { a, b, c, d -> listOf(a?.id, a?.title, b.size, b.lastOrNull(), c, d) }
                .distinctUntilChanged()
                .collect { runCatching { com.hiago.forja.widget.ForjaWidget.refresh(this@ForjaApp) } }
        }
        appScope.launch {
            val dao = db.dao()
            if (dao.exerciseCount() == 0) dao.insertExercises(Seed.exercises)
            // Exercícios importados antes da detecção automática de grupo muscular: tenta classificar uma vez.
            val prefs = getSharedPreferences("forja", MODE_PRIVATE)
            if (!prefs.getBoolean("grupos_v1", false)) {
                dao.ungroupedCustomExercises().forEach { e ->
                    val g = MuscleGuess.guess(e.name)
                    if (g != "Outros") dao.updateExercise(e.copy(muscleGroup = g))
                }
                prefs.edit().putBoolean("grupos_v1", true).apply()
            }
            if (!prefs.getBoolean("texto_v1", false)) {
                repairText()
                prefs.edit().putBoolean("texto_v1", true).apply()
            }
            // Uma vez só: quem renomear um exercício de volta para o inglês depois disso fica com o nome que escolheu.
            if (!prefs.getBoolean("nomes_pt_v1", false)) {
                translateNames()
                prefs.edit().putBoolean("nomes_pt_v1", true).apply()
            }
            // backup automático semanal, se a pessoa escolheu uma pasta
            com.hiago.forja.backup.AutoBackup.runIfDue(this@ForjaApp, db)
        }
    }
}
