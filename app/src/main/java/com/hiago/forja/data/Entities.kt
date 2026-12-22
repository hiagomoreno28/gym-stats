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
    /** descanso em segundos para este exercício; null = usa o padrão, 0 = sem timer */
    val restSeconds: Int? = null,
    @ColumnInfo(defaultValue = "''") val note: String = "",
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
    @ColumnInfo(defaultValue = "0") val warmupSets: Int = 0,
    /** faixa de repetições das séries normais, ex.: "8-12" */
    @ColumnInfo(defaultValue = "''") val repRange: String = "",
    @ColumnInfo(defaultValue = "''") val warmupRange: String = "",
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
    /** normal, warmup, failure ou drop */
    @ColumnInfo(defaultValue = "'normal'") val setType: String = SetType.NORMAL,
    /** meta de repetições vinda da rotina, ex.: "8-12" */
    @ColumnInfo(defaultValue = "''") val targetReps: String = "",
)

object SetType {
    const val NORMAL = "normal"
    const val WARMUP = "warmup"
    const val FAILURE = "failure"
    const val DROP = "drop"
}

/** Medição corporal. Todos os campos são opcionais, menos a data. Medidas em cm. */
@Entity(tableName = "body_logs", indices = [Index("date")])
data class BodyLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: Long,
    val weightKg: Double? = null,
    val bodyFat: Double? = null,
    val waist: Double? = null,
    val chest: Double? = null,
    val arm: Double? = null,
    val thigh: Double? = null,
    val hip: Double? = null,
    @ColumnInfo(defaultValue = "''") val notes: String = "",
)

// ---- Resultados de consultas ----

data class SetWithExercise(
    @Embedded val set: WorkoutSet,
    @ColumnInfo(name = "exerciseName") val exerciseName: String,
    @ColumnInfo(name = "exerciseMuscle") val muscleGroup: String,
    @ColumnInfo(name = "exerciseRest") val exerciseRest: Int?,
    @ColumnInfo(name = "exerciseNote") val exerciseNote: String,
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

/** Melhores marcas de um exercício (antes de um certo treino). */
data class Bests(val maxKg: Double?, val max1rm: Double?, val maxVol: Double?)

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

/** Totais de um treino finalizado (estatísticas). Volume e séries não contam aquecimento. */
data class WorkoutStat(val workoutId: Long, val startTime: Long, val endTime: Long?, val volume: Double, val sets: Int)

/** Uso de um exercício num período (estatísticas). */
data class ExerciseStat(val exerciseId: Long, val name: String, val muscleGroup: String, val times: Int, val sets: Int)

/** Melhores marcas de um exercício em todo o histórico. */
data class ExerciseRecord(val exerciseId: Long, val name: String, val bestKg: Double, val best1rm: Double, val lastDate: Long)

/** Quantas séries feitas cada exercício tem (para o gerador de rotinas preferir os seus). */
data class ExerciseUsage(val id: Long, val n: Int)
