package com.hiago.forja.repo

import androidx.room.withTransaction
import com.hiago.forja.data.ForjaDatabase
import com.hiago.forja.data.Routine
import com.hiago.forja.data.RoutineExercise

/** Rotinas e a lista de exercícios de cada uma. */
class RoutineRepository(private val db: ForjaDatabase) {
    private val dao = db.dao()

    suspend fun create(name: String = "Nova rotina"): Long = dao.insertRoutine(Routine(name = name))
    suspend fun update(r: Routine) = dao.updateRoutine(r)
    /** Exclui a rotina e devolve os itens dela, para poder desfazer. */
    suspend fun delete(r: Routine): List<RoutineExercise> = db.withTransaction {
        val items = dao.routineItemsOnce(r.id)
        dao.deleteRoutine(r)
        items
    }

    suspend fun restore(r: Routine, items: List<RoutineExercise>) = db.withTransaction {
        dao.insertRoutine(r)
        val alive = items.filter { dao.exerciseOnce(it.exerciseId) != null }
        dao.insertRoutineItems(alive)
    }

    suspend fun addItems(routineId: Long, exerciseIds: List<Long>) = db.withTransaction {
        var pos = dao.routineItemsOnce(routineId).size
        exerciseIds.forEach { dao.insertRoutineItem(RoutineExercise(routineId = routineId, exerciseId = it, position = pos++)) }
    }

    suspend fun removeItem(routineId: Long, itemId: Long) = db.withTransaction {
        dao.deleteRoutineItem(itemId)
        dao.updateRoutineItems(dao.routineItemsOnce(routineId).mapIndexed { i, it -> it.copy(position = i) })
    }

    /**
     * Troca o exercício do item, mantendo posição, séries e faixas de reps.
     * Devolve o id do exercício que estava lá, para poder desfazer, ou null se nada mudou.
     */
    suspend fun replaceExercise(routineId: Long, itemId: Long, newExerciseId: Long): Long? = db.withTransaction {
        val item = dao.routineItemsOnce(routineId).firstOrNull { it.id == itemId }
        if (item == null || item.exerciseId == newExerciseId) return@withTransaction null
        dao.updateRoutineItems(listOf(item.copy(exerciseId = newExerciseId)))
        item.exerciseId
    }

    suspend fun moveItem(routineId: Long, index: Int, delta: Int) = db.withTransaction {
        val items = dao.routineItemsOnce(routineId).toMutableList()
        val target = index + delta
        if (target !in items.indices || index !in items.indices) return@withTransaction
        val tmp = items[index]; items[index] = items[target]; items[target] = tmp
        dao.updateRoutineItems(items.mapIndexed { i, it -> it.copy(position = i) })
    }

    /** Grava a ordem escolhida arrastando. Itens fora de [ids] (incluídos no meio do caminho) vão para o fim. */
    suspend fun reorder(routineId: Long, ids: List<Long>) = db.withTransaction {
        val items = dao.routineItemsOnce(routineId).sortedBy { it -> ids.indexOf(it.id).let { i -> if (i < 0) Int.MAX_VALUE else i } }
        dao.updateRoutineItems(items.mapIndexed { i, it -> it.copy(position = i) })
    }

    suspend fun updateItem(item: RoutineExercise) =
        dao.updateRoutineItems(listOf(item.copy(targetSets = item.targetSets.coerceIn(1, 20), warmupSets = item.warmupSets.coerceIn(0, 10))))
}
