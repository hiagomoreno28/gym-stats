package com.hiago.forja.repo

import androidx.room.withTransaction
import com.hiago.forja.data.Exercise
import com.hiago.forja.data.ForjaDatabase
import com.hiago.forja.data.RoutineExercise
import com.hiago.forja.data.WorkoutSet

/** Catálogo de exercícios: criar, editar, juntar e excluir. */
class ExerciseRepository(private val db: ForjaDatabase) {
    private val dao = db.dao()

    /** Cria o exercício (ou devolve o que já tem esse nome). Nome vazio devolve null. */
    suspend fun create(name: String, group: String): Long? {
        val clean = name.trim()
        if (clean.isEmpty()) return null
        return dao.exerciseByName(clean)?.id ?: dao.insertExercise(Exercise(name = clean, muscleGroup = group, isCustom = true))
    }

    /** O nome é único: se já existir outro com o mesmo nome, não muda nada (use [merge]). */
    suspend fun update(e: Exercise): Boolean = runCatching { dao.updateExercise(e) }.isSuccess

    data class DeletedExercise(val exercise: Exercise, val sets: List<WorkoutSet>, val routineItems: List<RoutineExercise>)

    /** Exclui o exercício (e, junto, as séries e itens de rotina dele) e devolve tudo, para poder desfazer. */
    suspend fun delete(e: Exercise): DeletedExercise = db.withTransaction {
        val d = DeletedExercise(e, dao.setsForExerciseOnce(e.id), dao.routineItemsForExerciseOnce(e.id))
        dao.deleteExercise(e)
        d
    }

    /** Desfaz [delete]. Falha (false) se outro exercício com o mesmo nome foi criado nesse meio tempo. */
    suspend fun restore(d: DeletedExercise): Boolean = runCatching {
        db.withTransaction {
            // insertExercise ignora conflito de nome e devolve -1: aí desiste de tudo
            check(dao.insertExercise(d.exercise) != -1L) { "Já existe um exercício com esse nome." }
            // séries de treinos que foram excluídos depois não voltam
            val workouts = d.sets.map { it.workoutId }.distinct().filter { dao.workoutOnce(it) != null }.toSet()
            dao.insertSets(d.sets.filter { it.workoutId in workouts })
            val routines = d.routineItems.map { it.routineId }.distinct().filter { dao.routineOnce(it) != null }.toSet()
            dao.insertRoutineItems(d.routineItems.filter { it.routineId in routines })
        }
    }.isSuccess

    /** Junta [from] dentro de [to]: séries e itens de rotina passam para [to]. */
    suspend fun merge(from: Exercise, to: Exercise) = db.withTransaction {
        dao.moveSets(from.id, to.id)
        dao.moveRoutineItems(from.id, to.id)
        dao.deleteExercise(from)
    }

    suspend fun setRest(exerciseId: Long, seconds: Int?) {
        dao.exerciseOnce(exerciseId)?.let { dao.updateExercise(it.copy(restSeconds = seconds)) }
    }

    suspend fun setNote(exerciseId: Long, note: String) {
        dao.exerciseOnce(exerciseId)?.let { dao.updateExercise(it.copy(note = note.trim())) }
    }
}
