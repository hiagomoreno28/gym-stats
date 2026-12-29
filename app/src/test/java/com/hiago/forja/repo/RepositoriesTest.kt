package com.hiago.forja.repo

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hiago.forja.data.Exercise
import com.hiago.forja.data.ForjaDatabase
import com.hiago.forja.data.RecordType
import com.hiago.forja.data.Routine
import com.hiago.forja.data.RoutineExercise
import com.hiago.forja.data.SetType
import com.hiago.forja.data.Workout
import com.hiago.forja.data.WorkoutSet
import com.hiago.forja.e1rm
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Repositórios e consultas rodando num banco Room de verdade (em memória). */
@RunWith(AndroidJUnit4::class)
class RepositoriesTest {
    private lateinit var db: ForjaDatabase
    private val dao get() = db.dao()
    private var now = ms(2026, 12, 17, 18, 0)
    private val utc: () -> ZoneId = { ZoneOffset.UTC }

    private fun ms(y: Int, mo: Int, d: Int, h: Int, mi: Int, s: Int = 0) =
        LocalDateTime.of(y, mo, d, h, mi, s).toInstant(ZoneOffset.UTC).toEpochMilli()

    @Before fun abre() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, ForjaDatabase::class.java).allowMainThreadQueries().build()
    }

    @After fun fecha() = db.close()

    private val hevy = """
        title,start_time,end_time,description,exercise_title,set_index,set_type,weight_kg,reps
        Push,"15 Dec 2026, 18:00","15 Dec 2026, 19:05",,Supino reto,0,warmup,40,10
        Push,"15 Dec 2026, 18:00","15 Dec 2026, 19:05",,Supino reto,1,normal,80,8
        Push,"15 Dec 2026, 18:00","15 Dec 2026, 19:05",,Elevação lateral,0,dropset,10.5,12
        Pull,"16 Dec 2026, 07:30","16 Dec 2026, 08:30",,Barra fixa,0,failure,,9
    """.trimIndent()

    private suspend fun importa(csv: String = hevy) = BackupRepository(db, utc).importHevy(csv.byteInputStream())

    // ---------- Importar / exportar ----------

    @Test fun importaECalculaEstatisticas() = runBlocking {
        val r = importa()
        assertEquals(2, r.workouts)
        assertEquals(4, r.sets)
        assertEquals(3, r.newExercises)

        val stats = dao.workoutStats().first()
        assertEquals(2, stats.size)
        // volume e séries sem aquecimento
        assertEquals(80.0 * 8 + 10.5 * 12, stats[0].volume, 1e-9)
        assertEquals(2, stats[0].sets)
        assertEquals(0.0, stats[1].volume, 1e-9)

        val records = dao.exerciseRecords().first().associateBy { it.name }
        assertEquals(80.0, records.getValue("Supino reto").bestKg, 1e-9)
        assertEquals(e1rm(80.0, 8), records.getValue("Supino reto").best1rm, 1e-9)
        assertEquals(ms(2026, 12, 16, 7, 30), records.values.maxOf { it.lastDate })

        val ex = dao.exerciseStats(0, Long.MAX_VALUE).first().associateBy { it.name }
        assertEquals(1, ex.getValue("Supino reto").sets)
        assertEquals(1, ex.getValue("Supino reto").times)
        // só o primeiro dia
        assertEquals(setOf("Supino reto", "Elevação lateral"), dao.exerciseStats(0, ms(2026, 12, 16, 0, 0)).first().map { it.name }.toSet())

        val supino = dao.exerciseByName("Supino reto")!!
        assertEquals(listOf(80.0), dao.setPointsForExercise(supino.id).first().map { it.weightKg })
    }

    @Test fun reimportarNaoDuplica() = runBlocking {
        importa()
        val again = importa()
        assertEquals(0, again.workouts)
        assertEquals(2, again.skipped)
    }

    @Test fun backupDoForjaReimportaSemDuplicar() = runBlocking {
        // treino feito no app: horário com segundos e milissegundos
        val exId = dao.insertExercise(Exercise(name = "Agachamento", muscleGroup = "Pernas"))
        val wid = dao.insertWorkout(Workout(title = "Pernas", startTime = ms(2026, 12, 12, 9, 0, 37) + 123, endTime = ms(2026, 12, 12, 10, 0)))
        dao.insertSets(listOf(WorkoutSet(workoutId = wid, exerciseId = exId, exerciseOrder = 0, setIndex = 0, weightKg = 100.0, reps = 5, done = true)))

        val export = BackupRepository(db, utc).exportCsv()
        assertEquals(1, export.workouts)
        assertTrue(export.csv.startsWith(BackupRepository.HEADER))
        assertTrue(export.csv.contains("\"12 Dec 2026, 09:00\""))

        val r = importa(export.csv)
        assertEquals(0, r.workouts)
        assertEquals(1, r.skipped)
    }

    @Test fun exportaEReimportaNumBancoVazio() = runBlocking {
        importa()
        val csv = BackupRepository(db, utc).exportCsv().csv
        db.close()
        abre()
        val r = importa(csv)
        assertEquals(2, r.workouts)
        assertEquals(4, r.sets)
        val types = dao.setsForWorkoutOnce(dao.workoutStats().first().first().workoutId).map { it.setType }
        assertEquals(listOf(SetType.WARMUP, SetType.NORMAL, SetType.DROP), types)
    }

    // ---------- Treinos ----------

    private suspend fun rotinaComHistorico(): Pair<Routine, Long> {
        val exId = dao.insertExercise(Exercise(name = "Supino reto", muscleGroup = "Peito"))
        val rid = dao.insertRoutine(Routine(name = "Peito"))
        dao.insertRoutineItem(RoutineExercise(routineId = rid, exerciseId = exId, position = 0, targetSets = 2, warmupSets = 1, repRange = "8-12"))
        val old = dao.insertWorkout(Workout(title = "Peito", startTime = ms(2026, 12, 10, 18, 0), endTime = ms(2026, 12, 10, 19, 0), routineId = rid))
        dao.insertSets(listOf(
            WorkoutSet(workoutId = old, exerciseId = exId, exerciseOrder = 0, setIndex = 0, weightKg = 40.0, reps = 10, isWarmup = true, setType = SetType.WARMUP, done = true),
            WorkoutSet(workoutId = old, exerciseId = exId, exerciseOrder = 0, setIndex = 1, weightKg = 80.0, reps = 8, done = true),
            WorkoutSet(workoutId = old, exerciseId = exId, exerciseOrder = 0, setIndex = 2, weightKg = 77.5, reps = 8, done = true),
        ))
        return dao.routineOnce(rid)!! to exId
    }

    @Test fun rotinaPreencheComAUltimaVez() = runBlocking {
        val (routine, exId) = rotinaComHistorico()
        val repo = WorkoutRepository(db) { now }
        val wid = repo.startFromRoutine(routine, weights = mapOf(exId to 82.5))
        val sets = dao.setsForWorkoutOnce(wid)
        assertEquals(listOf(SetType.WARMUP, SetType.NORMAL, SetType.NORMAL), sets.map { it.setType })
        // aquecimento com a carga da última vez; séries normais com a sugestão do Trainer
        assertEquals(listOf(40.0, 82.5, 82.5), sets.map { it.weightKg })
        // com faixa de reps na rotina, as reps começam vazias e a meta fica guardada
        assertEquals(listOf(10, 0, 0), sets.map { it.reps })
        assertEquals("8-12", sets[1].targetReps)
        assertEquals(now, dao.workoutOnce(wid)!!.startTime)
    }

    @Test fun marcarSerieUsaMetaEAvisaRecorde() = runBlocking {
        val (routine, _) = rotinaComHistorico()
        val repo = WorkoutRepository(db) { now }
        val wid = repo.startFromRoutine(routine)
        val work = dao.setsForWorkoutOnce(wid).filter { !it.isWarmup }

        // sem reps digitadas: usa o começo da faixa (8); 80 × 8 só iguala, não é recorde
        assertTrue(repo.toggleDone(work[0], workoutActive = true, workoutStart = now).isEmpty())
        assertEquals(8, dao.setsForWorkoutOnce(wid).first { it.id == work[0].id }.reps)

        dao.setWeight(work[1].id, 85.0)
        dao.setReps(work[1].id, 8)
        val hits = repo.toggleDone(dao.setsForWorkoutOnce(wid).first { it.id == work[1].id }, workoutActive = true, workoutStart = now)
        assertTrue(RecordType.WEIGHT in hits.map { it.type })

        // desmarcar não avisa nada
        val marked = dao.setsForWorkoutOnce(wid).first { it.id == work[1].id }
        assertTrue(marked.done)
        assertTrue(repo.toggleDone(marked, workoutActive = true, workoutStart = now).isEmpty())
    }

    @Test fun finalizarDescartaSeriesNaoFeitasEMontaResumo() = runBlocking {
        val (routine, _) = rotinaComHistorico()
        val repo = WorkoutRepository(db) { now }
        val wid = repo.startFromRoutine(routine)
        val sets = dao.setsForWorkoutOnce(wid)
        dao.setWeight(sets[1].id, 85.0)
        dao.setReps(sets[1].id, 10)
        repo.toggleDone(dao.setsForWorkoutOnce(wid)[1], workoutActive = true, workoutStart = now)

        now += 50 * 60_000
        repo.finish(dao.workoutOnce(wid)!!)
        val w = dao.workoutOnce(wid)!!
        assertEquals(now, w.endTime)
        assertEquals(1, dao.setsForWorkoutOnce(wid).size)
        assertNull(dao.activeWorkoutOnce())

        val report = repo.buildReport(wid)!!
        assertEquals(50 * 60_000L, report.durationMs)
        assertEquals(850.0, report.volume, 1e-9)
        assertEquals(1, report.sets)
        assertEquals("85 kg × 10", report.exercises.single().bestSet)
        assertEquals(RecordType.entries.toSet(), report.exercises.single().records.map { it.type }.toSet())
        // compara com o treino anterior da mesma rotina
        assertNotNull(report.previous)
        assertEquals(2, report.prevSets)
    }

    @Test fun reordenarERemoverExercicios() = runBlocking {
        val repo = WorkoutRepository(db) { now }
        val ids = listOf("A", "B", "C").map { dao.insertExercise(Exercise(name = it, muscleGroup = "Outros")) }
        val wid = repo.startEmpty("Treino")
        repo.addExercises(dao.workoutOnce(wid)!!, ids)
        suspend fun order() = dao.setsForWorkoutOnce(wid).distinctBy { it.exerciseOrder }.map { it.exerciseId }
        assertEquals(ids, order())
        // exercício sem histórico entra com 3 séries
        assertEquals(9, dao.setsForWorkoutOnce(wid).size)

        repo.moveExercise(wid, 0, +1)
        assertEquals(listOf(ids[1], ids[0], ids[2]), order())
        repo.moveExercise(wid, 2, +1) // já é o último: não muda nada
        assertEquals(listOf(ids[1], ids[0], ids[2]), order())

        repo.removeExercise(wid, 1)
        assertEquals(listOf(ids[1], ids[2]), order())
        assertEquals(listOf(0, 1), dao.setsForWorkoutOnce(wid).map { it.exerciseOrder }.distinct())
    }

    /** Treino da rotina de supino (1 aquecimento + 2 séries) com o crucifixo, já feito antes, disponível para a troca. */
    private suspend fun treinoParaTrocar(repo: WorkoutRepository): Triple<Long, Long, Long> {
        val (routine, supino) = rotinaComHistorico()
        val outro = dao.insertExercise(Exercise(name = "Crucifixo", muscleGroup = "Peito"))
        val old = dao.insertWorkout(Workout(title = "Antigo", startTime = ms(2026, 12, 11, 18, 0), endTime = ms(2026, 12, 11, 19, 0)))
        dao.insertSets(listOf(WorkoutSet(workoutId = old, exerciseId = outro, exerciseOrder = 0, setIndex = 0, weightKg = 14.0, reps = 12, done = true)))
        val wid = repo.startFromRoutine(routine)
        val fim = dao.insertExercise(Exercise(name = "Prancha", muscleGroup = "Abdômen"))
        repo.addExercises(dao.workoutOnce(wid)!!, listOf(fim))
        return Triple(wid, supino, outro)
    }

    @Test fun substituirExercicioMantemSeriesEMetas() = runBlocking {
        val repo = WorkoutRepository(db) { now }
        val (wid, supino, outro) = treinoParaTrocar(repo)
        val before = dao.setsForWorkoutOnce(wid)

        assertNull(repo.replaceExercise(wid, 0, supino)) // o mesmo: não muda nada
        val undo = repo.replaceExercise(wid, 0, outro)!!
        val sets = dao.setsForWorkoutOnce(wid).filter { it.exerciseOrder == 0 }
        assertEquals(listOf(outro), sets.map { it.exerciseId }.distinct())
        assertEquals(listOf(SetType.WARMUP, SetType.NORMAL, SetType.NORMAL), sets.map { it.setType })
        // sem aquecimento no histórico do novo, a carga fica vazia; as normais vêm da última vez dele
        assertEquals(listOf(0.0, 14.0, 14.0), sets.map { it.weightKg })
        assertEquals(listOf(0, 0), sets.drop(1).map { it.reps })
        assertEquals("8-12", sets[1].targetReps)

        repo.undoReplace(undo)
        assertEquals(before, dao.setsForWorkoutOnce(wid))
    }

    @Test fun substituirMantendoAsSeriesFeitas() = runBlocking {
        val repo = WorkoutRepository(db) { now }
        val (wid, supino, outro) = treinoParaTrocar(repo)
        dao.setsForWorkoutOnce(wid).filter { it.exerciseId == supino }.take(2).forEach { repo.toggleDone(it, true, now) }
        val before = dao.setsForWorkoutOnce(wid)

        val undo = repo.replaceExercise(wid, 0, outro, keepDone = true)!!
        val blocks = dao.setsForWorkoutOnce(wid).groupBy { it.exerciseOrder }
        assertEquals(listOf(0, 1, 2), blocks.keys.sorted())
        assertEquals(before.take(2), blocks.getValue(0))
        assertEquals(listOf(outro), blocks.getValue(1).map { it.exerciseId })
        assertEquals(14.0, blocks.getValue(1).single().weightKg, 0.0)

        repo.undoReplace(undo)
        assertEquals(before, dao.setsForWorkoutOnce(wid))
    }

    @Test fun substituirPassandoAsFeitasGuardaCargaEReps() = runBlocking {
        val repo = WorkoutRepository(db) { now }
        val (wid, supino, outro) = treinoParaTrocar(repo)
        repo.toggleDone(dao.setsForWorkoutOnce(wid)[1], true, now)

        val undo = repo.replaceExercise(wid, 0, outro)!!
        val done = dao.setsForWorkoutOnce(wid)[1]
        assertEquals(outro, done.exerciseId)
        assertEquals(80.0, done.weightKg, 0.0)
        assertEquals(8, done.reps)

        // marca outra e adiciona uma série antes de desfazer: nada disso se perde
        repo.toggleDone(dao.setsForWorkoutOnce(wid)[2], true, now)
        repo.addSet(dao.workoutOnce(wid)!!, outro, 0)
        repo.undoReplace(undo)
        val sets = dao.setsForWorkoutOnce(wid).filter { it.exerciseOrder == 0 }
        assertEquals(4, sets.size)
        assertEquals(listOf(supino), sets.map { it.exerciseId }.distinct())
        assertEquals(listOf(false, true, true, false), sets.map { it.done })
        assertEquals(listOf(0, 1, 2, 3), sets.map { it.setIndex })
    }

    @Test fun salvarTreinoComoRotina() = runBlocking {
        val (routine, exId) = rotinaComHistorico()
        val repo = WorkoutRepository(db) { now }
        val wid = repo.startFromRoutine(routine)
        val rid = repo.saveAsRoutine(dao.workoutOnce(wid)!!)
        val item = dao.routineItemsOnce(rid).single()
        assertEquals(exId, item.exerciseId)
        assertEquals(2, item.targetSets)
        assertEquals(1, item.warmupSets)
        assertEquals("8-12", item.repRange)
    }

    // ---------- Exercícios e rotinas ----------

    @Test fun juntarExerciciosLevaAsSeries() = runBlocking {
        importa()
        val exercises = ExerciseRepository(db)
        val from = dao.exerciseByName("Barra fixa")!!
        val toId = exercises.create("Pull-up", "Costas")!!
        exercises.merge(from, dao.exerciseOnce(toId)!!)
        assertNull(dao.exerciseByName("Barra fixa"))
        assertEquals(1, dao.setPointsForExercise(toId).first().size)
    }

    @Test fun criarEditarExercicio() = runBlocking {
        val exercises = ExerciseRepository(db)
        assertNull(exercises.create("   ", "Peito"))
        val a = exercises.create(" Supino ", "Peito")!!
        assertEquals(a, exercises.create("Supino", "Peito"))
        val b = exercises.create("Crucifixo", "Peito")!!
        // nome repetido não pode
        assertFalse(exercises.update(dao.exerciseOnce(b)!!.copy(name = "Supino")))
        assertTrue(exercises.update(dao.exerciseOnce(b)!!.copy(name = "Crucifixo reto")))
        exercises.setRest(b, 90)
        exercises.setNote(b, "  banco 30°  ")
        val e = dao.exerciseOnce(b)!!
        assertEquals(90, e.restSeconds)
        assertEquals("banco 30°", e.note)
    }

    @Test fun itensDaRotina() = runBlocking {
        val routines = RoutineRepository(db)
        val ids = listOf("A", "B", "C").map { dao.insertExercise(Exercise(name = it, muscleGroup = "Outros")) }
        val rid = routines.create()
        routines.addItems(rid, ids)
        routines.moveItem(rid, 2, -1)
        assertEquals(listOf(ids[0], ids[2], ids[1]), dao.routineItemsOnce(rid).map { it.exerciseId })
        routines.moveItem(rid, 0, -1) // fora da lista: ignora
        routines.removeItem(rid, dao.routineItemsOnce(rid)[0].id)
        assertEquals(listOf(0, 1), dao.routineItemsOnce(rid).map { it.position })
        routines.updateItem(dao.routineItemsOnce(rid)[0].copy(targetSets = 99, warmupSets = -3))
        val item = dao.routineItemsOnce(rid)[0]
        assertEquals(20, item.targetSets)
        assertEquals(0, item.warmupSets)
    }

    @Test fun arrastarItensDaRotina() = runBlocking {
        val routines = RoutineRepository(db)
        val ids = listOf("A", "B", "C").map { dao.insertExercise(Exercise(name = it, muscleGroup = "Outros")) }
        val rid = routines.create()
        routines.addItems(rid, ids)
        val (a, b, c) = dao.routineItemsOnce(rid).map { it.id }
        routines.reorder(rid, listOf(c, a, b))
        assertEquals(listOf(c, a, b), dao.routineItemsOnce(rid).map { it.id })
        assertEquals(listOf(0, 1, 2), dao.routineItemsOnce(rid).map { it.position })
        // um item que não estava na lista arrastada vai para o fim, sem sumir
        routines.reorder(rid, listOf(b, a))
        assertEquals(listOf(b, a, c), dao.routineItemsOnce(rid).map { it.id })
    }

    @Test fun substituirExercicioNaRotina() = runBlocking {
        val (routine, supino) = rotinaComHistorico()
        val routines = RoutineRepository(db)
        val outro = dao.insertExercise(Exercise(name = "Crucifixo", muscleGroup = "Peito"))
        val item = dao.routineItemsOnce(routine.id).single()

        assertNull(routines.replaceExercise(routine.id, item.id, supino))
        assertEquals(supino, routines.replaceExercise(routine.id, item.id, outro))
        // posição, séries e faixas continuam
        assertEquals(item.copy(exerciseId = outro), dao.routineItemsOnce(routine.id).single())
        routines.replaceExercise(routine.id, item.id, supino)
        assertEquals(item, dao.routineItemsOnce(routine.id).single())
    }

    // ---------- Desfazer ----------

    @Test fun desfazerSerieEExercicioDoTreino() = runBlocking {
        val repo = WorkoutRepository(db) { now }
        val ids = listOf("A", "B", "C").map { dao.insertExercise(Exercise(name = it, muscleGroup = "Outros")) }
        val wid = repo.startEmpty("Treino")
        repo.addExercises(dao.workoutOnce(wid)!!, ids)
        val before = dao.setsForWorkoutOnce(wid)

        val removedSet = repo.deleteSet(before[4].id)!!
        assertEquals(8, dao.setsForWorkoutOnce(wid).size)
        repo.restoreSet(removedSet)
        assertEquals(before, dao.setsForWorkoutOnce(wid))

        val removed = repo.removeExercise(wid, 1)
        assertEquals(3, removed.size)
        // mexe em outra série enquanto o aviso está na tela
        val c = dao.setsForWorkoutOnce(wid).first { it.exerciseId == ids[2] }
        dao.setWeight(c.id, 50.0)
        repo.restoreExercise(wid, removed)
        val after = dao.setsForWorkoutOnce(wid)
        assertEquals(ids, after.distinctBy { it.exerciseOrder }.map { it.exerciseId })
        assertEquals(50.0, after.first { it.id == c.id }.weightKg, 0.0)
        assertEquals(before.map { it.id }.toSet(), after.map { it.id }.toSet())
    }

    @Test fun desfazerExclusaoDeTreino() = runBlocking {
        importa()
        val repo = WorkoutRepository(db) { now }
        val w = dao.allWorkoutsOnce().first()
        val sets = dao.setsForWorkoutOnce(w.id)
        val deleted = repo.delete(w.id)!!
        assertNull(dao.workoutOnce(w.id))
        assertTrue(repo.restore(deleted))
        assertEquals(w, dao.workoutOnce(w.id))
        assertEquals(sets, dao.setsForWorkoutOnce(w.id))
    }

    @Test fun naoDevolveTreinoEmAndamentoSeJaTemOutro() = runBlocking {
        val repo = WorkoutRepository(db) { now }
        val first = repo.startEmpty("Um")
        val deleted = repo.delete(first)!!
        repo.startEmpty("Outro")
        assertFalse(repo.restore(deleted))
        assertNull(dao.workoutOnce(first))
    }

    @Test fun desfazerExclusaoDeExercicioDoCatalogo() = runBlocking {
        val (routine, exId) = rotinaComHistorico()
        val exercises = ExerciseRepository(db)
        val e = dao.exerciseOnce(exId)!!
        val sets = dao.setsForExerciseOnce(exId)
        val items = dao.routineItemsOnce(routine.id)

        val deleted = exercises.delete(e)
        assertNull(dao.exerciseOnce(exId))
        assertTrue(dao.setsForExerciseOnce(exId).isEmpty())
        assertTrue(dao.routineItemsOnce(routine.id).isEmpty())

        assertTrue(exercises.restore(deleted))
        assertEquals(e, dao.exerciseOnce(exId))
        assertEquals(sets, dao.setsForExerciseOnce(exId))
        assertEquals(items, dao.routineItemsOnce(routine.id))
    }

    @Test fun naoDesfazExclusaoSeONomeJaFoiUsado() = runBlocking {
        val exercises = ExerciseRepository(db)
        val id = exercises.create("Remada", "Costas")!!
        val deleted = exercises.delete(dao.exerciseOnce(id)!!)
        exercises.create("Remada", "Costas")
        assertFalse(exercises.restore(deleted))
        assertEquals(1, dao.allExercisesOnce().count { it.name == "Remada" })
    }

    @Test fun desfazerExclusaoDeRotina() = runBlocking {
        val (routine, _) = rotinaComHistorico()
        val routines = RoutineRepository(db)
        val items = routines.delete(routine)
        assertNull(dao.routineOnce(routine.id))
        routines.restore(routine, items)
        assertEquals(routine, dao.routineOnce(routine.id))
        assertEquals(items, dao.routineItemsOnce(routine.id))
    }
}
