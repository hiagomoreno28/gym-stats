package com.hiago.forja.repo

import androidx.room.withTransaction
import com.hiago.forja.data.Exercise
import com.hiago.forja.data.ForjaDatabase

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

    suspend fun delete(e: Exercise) = dao.deleteExercise(e)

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
