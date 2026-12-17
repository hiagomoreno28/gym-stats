package com.hiago.forja.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [Exercise::class, Routine::class, RoutineExercise::class, Workout::class, WorkoutSet::class, BodyLog::class],
    version = 3,
    exportSchema = true,
)
abstract class ForjaDatabase : RoomDatabase() {
    abstract fun dao(): ForjaDao

    companion object {
        /** v2: tipos de série, meta de reps, descanso e nota por exercício, faixas nas rotinas. */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE workout_sets ADD COLUMN setType TEXT NOT NULL DEFAULT 'normal'")
                db.execSQL("UPDATE workout_sets SET setType = 'warmup' WHERE isWarmup = 1")
                db.execSQL("ALTER TABLE workout_sets ADD COLUMN targetReps TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE exercises ADD COLUMN restSeconds INTEGER")
                db.execSQL("ALTER TABLE exercises ADD COLUMN note TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE routine_exercises ADD COLUMN warmupSets INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE routine_exercises ADD COLUMN repRange TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE routine_exercises ADD COLUMN warmupRange TEXT NOT NULL DEFAULT ''")
            }
        }

        /** v3: medições corporais. */
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `body_logs` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`date` INTEGER NOT NULL, `weightKg` REAL, `bodyFat` REAL, `waist` REAL, `chest` REAL, " +
                        "`arm` REAL, `thigh` REAL, `hip` REAL, `notes` TEXT NOT NULL DEFAULT '')"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_body_logs_date` ON `body_logs` (`date`)")
            }
        }

        fun create(context: Context, name: String = "forja.db"): ForjaDatabase =
            Room.databaseBuilder(context, ForjaDatabase::class.java, name)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()
    }
}
