package com.hiago.forja.repo

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hiago.forja.data.BodyLog
import com.hiago.forja.data.Exercise
import com.hiago.forja.data.ForjaDatabase
import com.hiago.forja.data.Routine
import com.hiago.forja.data.RoutineExercise
import com.hiago.forja.data.SetType
import com.hiago.forja.data.Workout
import com.hiago.forja.data.WorkoutSet
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FullBackupTest {
    private val ctx = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var db: ForjaDatabase
    private val dao get() = db.dao()

    private fun novoBanco() = Room.inMemoryDatabaseBuilder(ctx, ForjaDatabase::class.java).allowMainThreadQueries().build()
    private fun prefs(name: String) = ctx.getSharedPreferences(name, Context.MODE_PRIVATE)

    @Before fun abre() {
        db = novoBanco()
        listOf("forja_goals", "forja_trainer", "forja_timer").forEach { prefs(it).edit().clear().commit() }
    }

    @After fun fecha() = db.close()

    private suspend fun preenche() {
        val ex = dao.insertExercise(Exercise(name = "Supino reto", muscleGroup = "Peito", restSeconds = 120, note = "banco 30°"))
        val r = dao.insertRoutine(Routine(name = "Peito", notes = "foco"))
        dao.insertRoutineItem(RoutineExercise(routineId = r, exerciseId = ex, position = 0, targetSets = 4, warmupSets = 1, repRange = "6-10"))
        val w = dao.insertWorkout(Workout(title = "Peito \"pesado\"", startTime = 1_700_000_000_123, endTime = 1_700_003_600_000, notes = "linha 1\nlinha 2", routineId = r))
        dao.insertSets(listOf(
            WorkoutSet(workoutId = w, exerciseId = ex, exerciseOrder = 0, setIndex = 0, weightKg = 40.0, reps = 10, isWarmup = true, setType = SetType.WARMUP, done = true),
            WorkoutSet(workoutId = w, exerciseId = ex, exerciseOrder = 0, setIndex = 1, weightKg = 82.5, reps = 8, done = true, targetReps = "6-10"),
        ))
        dao.insertBodyLog(BodyLog(date = 1_700_000_000_000, weightKg = 81.3, waist = 84.0, notes = "manhã"))
        prefs("forja_goals").edit().putInt("target", 4).putBoolean("reminder", true).putInt("hour", 7).commit()
        prefs("forja_trainer").edit().putString("ids", "$r").putString("split", "Full body").putLong("start", 1_700_000_000_000).commit()
        prefs("forja_timer").edit().putInt("default", 150).putLong("endAt", 123L).putString("title", "Peito").commit()
    }

    @Test fun salvaERestauraTudoNumBancoNovo() = runBlocking {
        preenche()
        val json = FullBackup(db, ctx).export()
        val before = dao.setsForWorkoutOnce(dao.allWorkoutsOnce().single().id)

        db.close()
        db = novoBanco()
        listOf("forja_goals", "forja_trainer", "forja_timer").forEach { prefs(it).edit().clear().commit() }
        prefs("forja_timer").edit().putLong("endAt", 999L).commit()

        val s = FullBackup(db, ctx).restore(json)
        assertEquals(FullBackup.Summary(workouts = 1, sets = 2, exercises = 1, routines = 1, bodyLogs = 1), s)

        val w = dao.allWorkoutsOnce().single()
        assertEquals("Peito \"pesado\"", w.title)
        assertEquals("linha 1\nlinha 2", w.notes)
        assertEquals(1_700_000_000_123, w.startTime)
        assertEquals(before, dao.setsForWorkoutOnce(w.id)) // mesmos ids, cargas, tipos e metas
        val e = dao.allExercisesOnce().single()
        assertEquals(120, e.restSeconds)
        assertEquals("banco 30°", e.note)
        assertEquals("6-10", dao.routineItemsOnce(w.routineId!!).single().repRange)
        val b = dao.bodyLogs().first().single()
        assertEquals(81.3, b.weightKg!!, 1e-9)
        assertEquals(null, b.bodyFat)

        assertEquals(4, prefs("forja_goals").getInt("target", 0))
        assertTrue(prefs("forja_goals").getBoolean("reminder", false))
        assertEquals("Full body", prefs("forja_trainer").getString("split", ""))
        assertEquals(1_700_000_000_000, prefs("forja_trainer").getLong("start", 0))
        assertEquals(150, prefs("forja_timer").getInt("default", 0))
        // estado do timer em andamento não vai no backup nem é apagado
        assertEquals(999L, prefs("forja_timer").getLong("endAt", 0))
        assertTrue(!JSONObject(json).getJSONObject("prefs").getJSONObject("forja_timer").has("endAt"))

        // ids continuam crescendo depois dos restaurados
        val novo = dao.insertWorkout(Workout(title = "Novo", startTime = 1))
        assertTrue(novo > w.id)
    }

    @Test fun restaurarSubstituiOQueTinha() = runBlocking {
        preenche()
        val json = FullBackup(db, ctx).export()
        dao.insertWorkout(Workout(title = "Depois do backup", startTime = 2_000_000_000_000, endTime = 2_000_000_100_000))
        dao.insertExercise(Exercise(name = "Remada", muscleGroup = "Costas"))
        FullBackup(db, ctx).restore(json)
        assertEquals(listOf("Peito \"pesado\""), dao.allWorkoutsOnce().map { it.title })
        assertEquals(listOf("Supino reto"), dao.allExercisesOnce().map { it.name })
    }

    @Test fun backupDeVersaoAntigaSemColunasNovas() = runBlocking {
        val old = """
            {"app":"forja","format":1,"dbVersion":1,"createdAt":0,"tables":{
              "exercises":[{"id":5,"name":"Agachamento","muscleGroup":"Pernas","equipment":"","isCustom":0}],
              "workouts":[{"id":9,"title":"Pernas","startTime":1000,"endTime":2000,"notes":"","routineId":null}],
              "workout_sets":[{"id":1,"workoutId":9,"exerciseId":5,"exerciseOrder":0,"setIndex":0,"weightKg":100,"reps":5,"isWarmup":0,"done":1,"colunaQueNaoExisteMais":"x"}]
            }}
        """.trimIndent()
        FullBackup(db, ctx).restore(old)
        val s = dao.setsForWorkoutOnce(9).single()
        assertEquals(SetType.NORMAL, s.setType)
        assertEquals(100.0, s.weightKg, 0.0)
        assertEquals("", dao.exerciseOnce(5)!!.note)
    }

    @Test fun arquivoErradoNaoMexeEmNada() = runBlocking {
        preenche()
        val fb = FullBackup(db, ctx)
        assertThrows(IllegalArgumentException::class.java) { fb.inspect("title,start_time\nx,y") }
        assertThrows(IllegalArgumentException::class.java) { fb.inspect("""{"app":"outro","tables":{}}""") }
        assertThrows(IllegalArgumentException::class.java) { fb.inspect("""{"app":"forja","format":99,"tables":{}}""") }
        // erro no meio da gravação (série apontando para treino que não existe) desfaz tudo
        val ruim = """{"app":"forja","format":1,"tables":{"workout_sets":[{"id":1,"workoutId":42,"exerciseId":42,"exerciseOrder":0,"setIndex":0,"weightKg":1,"reps":1,"isWarmup":0,"done":1}],"exercises":[{"id":1,"name":null,"muscleGroup":"x","equipment":"","isCustom":0}]}}"""
        runCatching { fb.restore(ruim) }
        assertEquals(1, dao.allWorkoutsOnce().size)
        assertEquals("Supino reto", dao.allExercisesOnce().single().name)
    }
}
