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
    suspend fun delete(r: Routine) = dao.deleteRoutine(r)

    suspend fun addItems(routineId: Long, exerciseIds: List<Long>) = db.withTransaction {
        var pos = dao.routineItemsOnce(routineId).size
        exerciseIds.forEach { dao.insertRoutineItem(RoutineExercise(routineId = routineId, exerciseId = it, position = pos++)) }
    }

    suspend fun removeItem(routineId: Long, itemId: Long) = db.withTransaction {
        dao.deleteRoutineItem(itemId)
        dao.updateRoutineItems(dao.routineItemsOnce(routineId).mapIndexed { i, it -> it.copy(position = i) })
    }

    suspend fun moveItem(routineId: Long, index: Int, delta: Int) = db.withTransaction {
        val items = dao.routineItemsOnce(routineId).toMutableList()
        val target = index + delta
        if (target !in items.indices || index !in items.indices) return@withTransaction
        val tmp = items[index]; items[index] = items[target]; items[target] = tmp
        dao.updateRoutineItems(items.mapIndexed { i, it -> it.copy(position = i) })
    }

    suspend fun updateItem(item: RoutineExercise) =
        dao.updateRoutineItems(listOf(item.copy(targetSets = item.targetSets.coerceIn(1, 20), warmupSets = item.warmupSets.coerceIn(0, 10))))
}
