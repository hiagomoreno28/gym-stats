package com.hiago.forja.data

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "exercises", indices = [Index(value = ["name"], unique = true)])
data class Exercise(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val muscleGroup: String,
    val equipment: String = "",
    val isCustom: Boolean = false,
)

@Entity(tableName = "routines")
data class Routine(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val notes: String = "",
)

@Entity(
    tableName = "routine_exercises",
    foreignKeys = [
        ForeignKey(entity = Routine::class, parentColumns = ["id"], childColumns = ["routineId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = Exercise::class, parentColumns = ["id"], childColumns = ["exerciseId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("routineId"), Index("exerciseId")],
)
data class RoutineExercise(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val routineId: Long,
    val exerciseId: Long,
    val position: Int,
    val targetSets: Int = 3,
)

@Entity(tableName = "workouts", indices = [Index("startTime")])
data class Workout(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val startTime: Long,
    /** null = treino em andamento */
    val endTime: Long? = null,
    val notes: String = "",
    val routineId: Long? = null,
)

@Entity(
    tableName = "workout_sets",
    foreignKeys = [
        ForeignKey(entity = Workout::class, parentColumns = ["id"], childColumns = ["workoutId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = Exercise::class, parentColumns = ["id"], childColumns = ["exerciseId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("workoutId"), Index("exerciseId")],
)
data class WorkoutSet(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val workoutId: Long,
    val exerciseId: Long,
    /** ordem do exercício dentro do treino */
    val exerciseOrder: Int,
    val setIndex: Int,
    val weightKg: Double = 0.0,
    val reps: Int = 0,
    val isWarmup: Boolean = false,
    val done: Boolean = false,
)

// ---- Resultados de consultas ----

data class SetWithExercise(
    @Embedded val set: WorkoutSet,
    @ColumnInfo(name = "exerciseName") val exerciseName: String,
    @ColumnInfo(name = "exerciseMuscle") val muscleGroup: String,
)

data class RoutineExerciseWithName(
    @Embedded val item: RoutineExercise,
    @ColumnInfo(name = "exerciseName") val exerciseName: String,
)

data class WorkoutSummary(
    @Embedded val workout: Workout,
    val setCount: Int,
    val volume: Double,
    val exerciseCount: Int,
)

data class SetPoint(
    val workoutId: Long,
    val startTime: Long,
    val endTime: Long?,
    val exerciseId: Long,
    val exerciseName: String,
    val muscleGroup: String,
    val weightKg: Double,
    val reps: Int,
    val isWarmup: Boolean,
)
