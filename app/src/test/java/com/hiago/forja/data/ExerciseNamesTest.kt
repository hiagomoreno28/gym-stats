package com.hiago.forja.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hiago.forja.repo.BackupRepository
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExerciseNamesTest {
    private lateinit var db: ForjaDatabase
    private val dao get() = db.dao()

    @Before fun abre() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), ForjaDatabase::class.java)
            .allowMainThreadQueries().build()
    }

    @After fun fecha() = db.close()

    // ---------- Tabela ----------

    @Test fun exerciciosDiferentesNaoViramOMesmo() {
        // os únicos nomes repetidos são os que já eram o mesmo exercício com dois nomes
        val repetidos = ExerciseNames.all.groupBy { MuscleGuess.normalize(it.name) }.filter { it.value.size > 1 }
            .map { g -> g.value.map { it.original }.toSet() }.toSet()
        assertEquals(
            setOf(
                setOf("Peck deck", "Butterfly (Pec Deck)"), setOf("Hack machine", "Hack Squat (Machine)"),
                setOf("Abdominal crunch", "Crunch"), setOf("Chin Up", "Chin-up (pegada supinada)"),
            ),
            repetidos,
        )
    }

    @Test fun gruposExistemENomesTraduzidosNaoMudamDeNovo() {
        for (e in ExerciseNames.all) {
            assertTrue(e.original, e.group in Seed.muscleGroups)
            assertTrue(e.name, ExerciseNames.find(e.name)?.name.let { it == null || it == e.name })
        }
        for (e in Seed.exercises) assertTrue(e.name, ExerciseNames.find(e.name)?.name.let { it == null || it.equals(e.name, ignoreCase = true) })
    }

    @Test fun achaVariacoesENaoMexeNoResto() {
        assertEquals("Supino reto (barra)", ExerciseNames.find("  bench press  (barbell)")?.name)
        // não está na tabela: usa o nome do exercício com outro equipamento
        assertEquals("Encolhimento (kettlebell)", ExerciseNames.find("Shrug (Kettlebell)")?.name)
        assertNull(ExerciseNames.find("Supino Reto (Halter)"))
        assertNull(ExerciseNames.find("Meu exercício"))
        assertNull(ExerciseNames.find("Bench Press"))
    }

    @Test fun excluidosDoTrainer() {
        assertEquals(
            setOf("supino reto (barra)", "abdominal supra", "meu exercicio"),
            ExerciseNames.translateExcluded(setOf("bench press (barbell)", "abdominal crunch", "meu exercicio")),
        )
    }

    // ---------- Banco ----------

    private suspend fun treino(exercise: Long, start: Long, kg: Double): Long {
        val w = dao.insertWorkout(Workout(title = "T", startTime = start, endTime = start + 1000))
        dao.insertSet(WorkoutSet(workoutId = w, exerciseId = exercise, exerciseOrder = 0, setIndex = 0, weightKg = kg, reps = 5, done = true))
        return w
    }

    @Test fun renomeiaSemMexerNoHistorico() = runBlocking {
        val id = dao.insertExercise(Exercise(name = "Seated Leg Curl (Machine)", muscleGroup = "Outros", restSeconds = 90, note = "banco 3", isCustom = true))
        val meu = dao.insertExercise(Exercise(name = "Meu exercício", muscleGroup = "Peito", isCustom = true))
        treino(id, 1_000_000, 50.0)
        val rid = dao.insertRoutine(Routine(name = "Pernas"))
        dao.insertRoutineItem(RoutineExercise(routineId = rid, exerciseId = id, position = 0))
        val recorde = dao.exerciseRecords().first().single()

        assertEquals(1, ExerciseNames.translateCatalog(db))
        assertEquals(
            Exercise(id = id, name = "Cadeira flexora", muscleGroup = "Pernas", restSeconds = 90, note = "banco 3", isCustom = true),
            dao.exerciseOnce(id),
        )
        assertEquals("Meu exercício", dao.exerciseOnce(meu)!!.name)
        assertEquals(id, dao.routineItemsOnce(rid).single().exerciseId)
        assertEquals(recorde.copy(name = "Cadeira flexora"), dao.exerciseRecords().first().single())
        // rodar de novo não muda mais nada
        assertEquals(0, ExerciseNames.translateCatalog(db))
    }

    @Test fun juntaComOQueJaExisteEmPortugues() = runBlocking {
        val pt = dao.insertExercise(Exercise(name = "Supino reto (barra)", muscleGroup = "Peito", note = "pegada média"))
        val en = dao.insertExercise(Exercise(name = "Bench Press (Barbell)", muscleGroup = "Peito", restSeconds = 150, note = "pino 4", isCustom = true))
        treino(pt, 1_000_000, 80.0)
        treino(en, 2_000_000, 100.0)
        val rid = dao.insertRoutine(Routine(name = "Peito"))
        dao.insertRoutineItem(RoutineExercise(routineId = rid, exerciseId = en, position = 0))

        assertEquals(1, ExerciseNames.translateCatalog(db))
        val e = dao.allExercisesOnce().single()
        assertEquals(pt, e.id)
        assertEquals(150, e.restSeconds)
        assertEquals("pegada média\npino 4", e.note)
        assertEquals(listOf(80.0, 100.0), dao.setPointsForExercise(pt).first().map { it.weightKg })
        assertEquals(100.0, dao.exerciseRecords().first().single().bestKg, 0.0)
        assertEquals(pt, dao.routineItemsOnce(rid).single().exerciseId)
    }

    @Test fun importacaoDoHevyEntraEmPortugues() = runBlocking {
        dao.insertExercises(Seed.exercises)
        val csv = """
            title,start_time,end_time,exercise_title,set_index,set_type,weight_kg,reps
            A,"15 Dec 2026, 18:00","15 Dec 2026, 19:00",Bench Press (Barbell),0,normal,80,8
            A,"15 Dec 2026, 18:00","15 Dec 2026, 19:00",Hip Thrust (Machine),0,normal,120,10
            A,"15 Dec 2026, 18:00","15 Dec 2026, 19:00",Coisa Minha,0,normal,10,10
        """.trimIndent()
        val repo = BackupRepository(db) { ZoneOffset.UTC }
        val r = repo.importHevy(csv.byteInputStream())
        assertEquals(1, r.workouts)
        assertEquals(2, r.newExercises) // o supino já vinha no app
        val names = dao.exerciseRecords().first().associate { it.name to it.bestKg }
        assertEquals(mapOf("Supino reto (barra)" to 80.0, "Elevação pélvica (máquina)" to 120.0, "Coisa Minha" to 10.0), names)
        assertEquals("Pernas", dao.exerciseByName("Elevação pélvica (máquina)")!!.muscleGroup)
        // importar o mesmo arquivo de novo continua sem duplicar
        assertEquals(1, repo.importHevy(csv.byteInputStream()).skipped)
    }
}
