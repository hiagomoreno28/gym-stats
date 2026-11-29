package com.hiago.forja

import android.app.Application
import com.hiago.forja.data.ForjaDatabase
import com.hiago.forja.data.MuscleGuess
import com.hiago.forja.data.Seed
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ForjaApp : Application() {
    val db: ForjaDatabase by lazy { ForjaDatabase.create(this) }
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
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
        }
    }
}
