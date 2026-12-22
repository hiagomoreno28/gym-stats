package com.hiago.forja.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ForjaDao {
    // ---------- Exercícios ----------
    @Query("SELECT * FROM exercises ORDER BY name COLLATE NOCASE")
    fun exercises(): Flow<List<Exercise>>

    @Query("SELECT * FROM exercises WHERE muscleGroup = 'Outros' AND isCustom = 1")
    suspend fun ungroupedCustomExercises(): List<Exercise>

    @Query("SELECT * FROM exercises")
    suspend fun allExercisesOnce(): List<Exercise>

    @Query("SELECT * FROM workouts")
    suspend fun allWorkoutsOnce(): List<Workout>

    @Query("SELECT * FROM routines")
    suspend fun allRoutinesOnce(): List<Routine>

    @Query("SELECT COUNT(*) FROM exercises")
    suspend fun exerciseCount(): Int

    @Query("SELECT * FROM exercises WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun exerciseByName(name: String): Exercise?

    @Query("SELECT * FROM exercises WHERE id = :id")
    fun exercise(id: Long): Flow<Exercise?>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertExercise(e: Exercise): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertExercises(list: List<Exercise>)

    @Update
    suspend fun updateExercise(e: Exercise)

    @Delete
    suspend fun deleteExercise(e: Exercise)

    @Query("UPDATE workout_sets SET exerciseId = :to WHERE exerciseId = :from")
    suspend fun moveSets(from: Long, to: Long)

    @Query("UPDATE routine_exercises SET exerciseId = :to WHERE exerciseId = :from")
    suspend fun moveRoutineItems(from: Long, to: Long)

    // ---------- Rotinas ----------
    @Query("SELECT * FROM routines ORDER BY name COLLATE NOCASE")
    fun routines(): Flow<List<Routine>>

    @Query("SELECT * FROM routines WHERE id = :id")
    fun routine(id: Long): Flow<Routine?>

    @Insert
    suspend fun insertRoutine(r: Routine): Long

    @Update
    suspend fun updateRoutine(r: Routine)

    @Delete
    suspend fun deleteRoutine(r: Routine)

    @Query(
        "SELECT re.*, e.name AS exerciseName FROM routine_exercises re " +
            "JOIN exercises e ON e.id = re.exerciseId WHERE re.routineId = :routineId ORDER BY re.position"
    )
    fun routineItems(routineId: Long): Flow<List<RoutineExerciseWithName>>

    @Query("SELECT * FROM routine_exercises WHERE routineId = :routineId ORDER BY position")
    suspend fun routineItemsOnce(routineId: Long): List<RoutineExercise>

    @Insert
    suspend fun insertRoutineItem(item: RoutineExercise): Long

    @Update
    suspend fun updateRoutineItems(items: List<RoutineExercise>)

    @Query("DELETE FROM routine_exercises WHERE id = :id")
    suspend fun deleteRoutineItem(id: Long)

    // ---------- Treinos ----------
    @Query("SELECT * FROM workouts WHERE endTime IS NULL ORDER BY startTime DESC LIMIT 1")
    fun activeWorkout(): Flow<Workout?>

    @Query("SELECT * FROM workouts WHERE endTime IS NULL ORDER BY startTime DESC LIMIT 1")
    suspend fun activeWorkoutOnce(): Workout?

    @Query("SELECT * FROM workouts WHERE endTime IS NOT NULL ORDER BY startTime DESC LIMIT 1")
    suspend fun lastFinishedWorkoutOnce(): Workout?

    @Query("SELECT * FROM workouts WHERE endTime IS NOT NULL AND routineId IS NOT NULL ORDER BY startTime DESC LIMIT 1")
    suspend fun lastRoutineWorkoutOnce(): Workout?

    @Query("SELECT * FROM routines WHERE id = :id")
    suspend fun routineOnce(id: Long): Routine?

    @Query("SELECT exerciseId AS id, COUNT(*) AS n FROM workout_sets WHERE done = 1 GROUP BY exerciseId")
    suspend fun exerciseUsage(): List<ExerciseUsage>

    @Query("SELECT * FROM workouts WHERE id = :id")
    fun workout(id: Long): Flow<Workout?>

    @Query("SELECT * FROM workouts WHERE id = :id")
    suspend fun workoutOnce(id: Long): Workout?

    /**
     * Treinos que começaram no mesmo minuto. O CSV guarda o horário só até os minutos, então comparar
     * o milissegundo exato deixaria passar duplicatas ao reimportar um backup do próprio Forja.
     */
    @Query("SELECT COUNT(*) FROM workouts WHERE startTime / 60000 = :startTime / 60000")
    suspend fun countWorkoutsAt(startTime: Long): Int

    @Insert
    suspend fun insertWorkout(w: Workout): Long

    @Update
    suspend fun updateWorkout(w: Workout)

    @Query("DELETE FROM workouts WHERE id = :id")
    suspend fun deleteWorkout(id: Long)

    @Query(
        "SELECT w.*, COUNT(s.id) AS setCount, " +
            "COALESCE(SUM(CASE WHEN s.isWarmup = 0 THEN s.weightKg * s.reps ELSE 0 END), 0) AS volume, " +
            "COUNT(DISTINCT s.exerciseId) AS exerciseCount " +
            "FROM workouts w LEFT JOIN workout_sets s ON s.workoutId = w.id AND s.done = 1 " +
            "WHERE w.endTime IS NOT NULL GROUP BY w.id ORDER BY w.startTime DESC"
    )
    fun workoutSummaries(): Flow<List<WorkoutSummary>>

    // ---------- Séries ----------
    @Query(
        "SELECT s.*, e.name AS exerciseName, e.muscleGroup AS exerciseMuscle, e.restSeconds AS exerciseRest, " +
            "e.note AS exerciseNote FROM workout_sets s " +
            "JOIN exercises e ON e.id = s.exerciseId WHERE s.workoutId = :workoutId " +
            "ORDER BY s.exerciseOrder, s.setIndex"
    )
    fun setsForWorkout(workoutId: Long): Flow<List<SetWithExercise>>

    @Query("SELECT * FROM workout_sets WHERE workoutId = :workoutId ORDER BY exerciseOrder, setIndex")
    suspend fun setsForWorkoutOnce(workoutId: Long): List<WorkoutSet>

    @Query("SELECT COALESCE(MAX(exerciseOrder), -1) FROM workout_sets WHERE workoutId = :workoutId")
    suspend fun maxExerciseOrder(workoutId: Long): Int

    /** Séries feitas na última vez (treino finalizado) em que o exercício apareceu. */
    @Query(
        "SELECT * FROM workout_sets WHERE exerciseId = :exerciseId AND done = 1 AND workoutId = (" +
            "SELECT w.id FROM workouts w JOIN workout_sets s2 ON s2.workoutId = w.id " +
            "WHERE s2.exerciseId = :exerciseId AND s2.done = 1 AND w.endTime IS NOT NULL AND w.id != :excludeWorkoutId " +
            "ORDER BY w.startTime DESC LIMIT 1) ORDER BY setIndex"
    )
    suspend fun lastSetsFor(exerciseId: Long, excludeWorkoutId: Long): List<WorkoutSet>

    @Insert
    suspend fun insertSet(s: WorkoutSet): Long

    @Insert
    suspend fun insertSets(list: List<WorkoutSet>)

    @Update
    suspend fun updateSet(s: WorkoutSet)

    @Update
    suspend fun updateSets(list: List<WorkoutSet>)

    @Query("DELETE FROM workout_sets WHERE id = :id")
    suspend fun deleteSet(id: Long)

    @Query("DELETE FROM workout_sets WHERE workoutId = :workoutId AND exerciseOrder = :order")
    suspend fun deleteExerciseFromWorkout(workoutId: Long, order: Int)

    @Query("DELETE FROM workout_sets WHERE workoutId = :workoutId AND done = 0")
    suspend fun deleteUndoneSets(workoutId: Long)

    @Query("UPDATE workout_sets SET weightKg = :kg WHERE id = :id")
    suspend fun setWeight(id: Long, kg: Double)

    @Query("UPDATE workout_sets SET reps = :reps WHERE id = :id")
    suspend fun setReps(id: Long, reps: Int)

    @Query("UPDATE workout_sets SET done = :done WHERE id = :id")
    suspend fun setDone(id: Long, done: Boolean)

    @Query("UPDATE workout_sets SET setType = :type, isWarmup = (:type = 'warmup') WHERE id = :id")
    suspend fun setType(id: Long, type: String)

    @Query("SELECT * FROM exercises WHERE id = :id")
    suspend fun exerciseOnce(id: Long): Exercise?

    // ---------- Backup ----------
    @Query("SELECT * FROM workouts WHERE endTime IS NOT NULL ORDER BY startTime")
    suspend fun finishedWorkoutsOnce(): List<Workout>

    @Query(
        "SELECT s.*, e.name AS exerciseName, e.muscleGroup AS exerciseMuscle, e.restSeconds AS exerciseRest, " +
            "e.note AS exerciseNote FROM workout_sets s " +
            "JOIN exercises e ON e.id = s.exerciseId WHERE s.done = 1 ORDER BY s.workoutId, s.exerciseOrder, s.setIndex"
    )
    suspend fun allDoneSetsOnce(): List<SetWithExercise>

    @Query(
        "SELECT MAX(s.weightKg) AS maxKg, " +
            "MAX(CASE WHEN s.reps = 1 THEN s.weightKg ELSE s.weightKg * (1 + s.reps / 30.0) END) AS max1rm, " +
            "MAX(s.weightKg * s.reps) AS maxVol " +
            "FROM workout_sets s JOIN workouts w ON w.id = s.workoutId " +
            "WHERE s.exerciseId = :exerciseId AND s.done = 1 AND s.isWarmup = 0 AND s.reps > 0 AND s.weightKg > 0 " +
            "AND w.endTime IS NOT NULL AND w.startTime < :before"
    )
    suspend fun bestsBefore(exerciseId: Long, before: Long): Bests

    /** Último treino finalizado parecido (mesma rotina ou mesmo nome) antes de [before]. */
    @Query(
        "SELECT * FROM workouts WHERE endTime IS NOT NULL AND startTime < :before AND id != :excludeId " +
            "AND ((:routineId IS NOT NULL AND routineId = :routineId) OR title = :title) ORDER BY startTime DESC LIMIT 1"
    )
    suspend fun previousSimilar(before: Long, excludeId: Long, routineId: Long?, title: String): Workout?

    @Query("SELECT startTime FROM workouts WHERE endTime IS NOT NULL ORDER BY startTime")
    fun finishedStartTimes(): Flow<List<Long>>

    @Query("SELECT startTime FROM workouts WHERE endTime IS NOT NULL ORDER BY startTime")
    suspend fun finishedStartTimesOnce(): List<Long>

    // ---------- Corpo ----------
    @Query("SELECT * FROM body_logs ORDER BY date")
    fun bodyLogs(): Flow<List<BodyLog>>

    @Insert
    suspend fun insertBodyLog(b: BodyLog): Long

    @Update
    suspend fun updateBodyLog(b: BodyLog)

    @Query("DELETE FROM body_logs WHERE id = :id")
    suspend fun deleteBodyLog(id: Long)

    // ---------- Desfazer ----------
    @Query("SELECT * FROM workout_sets WHERE id = :id")
    suspend fun setOnce(id: Long): WorkoutSet?

    @Query("SELECT * FROM workout_sets WHERE exerciseId = :exerciseId")
    suspend fun setsForExerciseOnce(exerciseId: Long): List<WorkoutSet>

    @Query("SELECT * FROM routine_exercises WHERE exerciseId = :exerciseId")
    suspend fun routineItemsForExerciseOnce(exerciseId: Long): List<RoutineExercise>

    @Insert
    suspend fun insertRoutineItems(items: List<RoutineExercise>)

    /** Abre espaço na posição [order] para devolver um exercício removido do treino. */
    @Query("UPDATE workout_sets SET exerciseOrder = exerciseOrder + 1 WHERE workoutId = :workoutId AND exerciseOrder >= :order")
    suspend fun shiftExerciseOrders(workoutId: Long, order: Int)

    // ---------- Estatísticas ----------
    // Tudo agregado aqui no SQLite: a tela recebe poucas linhas (uma por treino ou por exercício)
    // em vez de todas as séries do histórico.

    /** Totais de cada treino finalizado que tem pelo menos uma série feita. */
    @Query(
        "SELECT w.id AS workoutId, w.startTime, w.endTime, " +
            "COALESCE(SUM(CASE WHEN s.isWarmup = 0 THEN s.weightKg * s.reps ELSE 0 END), 0) AS volume, " +
            "SUM(CASE WHEN s.isWarmup = 0 THEN 1 ELSE 0 END) AS sets " +
            "FROM workouts w JOIN workout_sets s ON s.workoutId = w.id " +
            "WHERE s.done = 1 AND w.endTime IS NOT NULL GROUP BY w.id ORDER BY w.startTime"
    )
    fun workoutStats(): Flow<List<WorkoutStat>>

    /** Por exercício, entre [from] (incluso) e [to] (excluso): em quantos treinos apareceu e quantas séries válidas. */
    @Query(
        "SELECT e.id AS exerciseId, e.name, e.muscleGroup, COUNT(DISTINCT s.workoutId) AS times, " +
            "SUM(CASE WHEN s.isWarmup = 0 THEN 1 ELSE 0 END) AS sets " +
            "FROM workout_sets s JOIN workouts w ON w.id = s.workoutId JOIN exercises e ON e.id = s.exerciseId " +
            "WHERE s.done = 1 AND w.endTime IS NOT NULL AND w.startTime >= :from AND w.startTime < :to " +
            "GROUP BY e.id"
    )
    fun exerciseStats(from: Long, to: Long): Flow<List<ExerciseStat>>

    /** Maior carga, maior 1RM estimado (Epley) e última data de cada exercício, sem aquecimento. */
    @Query(
        "SELECT e.id AS exerciseId, e.name, MAX(s.weightKg) AS bestKg, " +
            "MAX(CASE WHEN s.reps <= 0 THEN 0 WHEN s.reps = 1 THEN s.weightKg ELSE s.weightKg * (1 + s.reps / 30.0) END) AS best1rm, " +
            "MAX(w.startTime) AS lastDate " +
            "FROM workout_sets s JOIN workouts w ON w.id = s.workoutId JOIN exercises e ON e.id = s.exerciseId " +
            "WHERE s.done = 1 AND s.isWarmup = 0 AND w.endTime IS NOT NULL " +
            "GROUP BY e.id ORDER BY lastDate DESC"
    )
    fun exerciseRecords(): Flow<List<ExerciseRecord>>

    /** Séries válidas (sem aquecimento) de um exercício, para a tela de detalhes. */
    @Query(
        "SELECT s.workoutId, w.startTime, w.endTime, s.exerciseId, e.name AS exerciseName, e.muscleGroup, " +
            "s.weightKg, s.reps, s.isWarmup FROM workout_sets s " +
            "JOIN workouts w ON w.id = s.workoutId JOIN exercises e ON e.id = s.exerciseId " +
            "WHERE s.exerciseId = :exerciseId AND s.done = 1 AND s.isWarmup = 0 AND w.endTime IS NOT NULL " +
            "ORDER BY w.startTime"
    )
    fun setPointsForExercise(exerciseId: Long): Flow<List<SetPoint>>

    /** Todas as séries válidas (sem aquecimento) de treinos finalizados: recordes e estagnação. Leitura única. */
    @Query(
        "SELECT s.workoutId, w.startTime, w.endTime, s.exerciseId, e.name AS exerciseName, e.muscleGroup, " +
            "s.weightKg, s.reps, s.isWarmup FROM workout_sets s " +
            "JOIN workouts w ON w.id = s.workoutId JOIN exercises e ON e.id = s.exerciseId " +
            "WHERE s.done = 1 AND s.isWarmup = 0 AND w.endTime IS NOT NULL ORDER BY w.startTime"
    )
    suspend fun workSetPointsOnce(): List<SetPoint>

    /** Séries feitas de um treino, com o nome do exercício (resumo do treino). */
    @Query(
        "SELECT s.*, e.name AS exerciseName, e.muscleGroup AS exerciseMuscle, e.restSeconds AS exerciseRest, " +
            "e.note AS exerciseNote FROM workout_sets s " +
            "JOIN exercises e ON e.id = s.exerciseId WHERE s.workoutId = :workoutId AND s.done = 1 " +
            "ORDER BY s.exerciseOrder, s.setIndex"
    )
    suspend fun doneSetsForWorkoutOnce(workoutId: Long): List<SetWithExercise>
}
