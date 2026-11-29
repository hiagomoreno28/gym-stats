package com.hiago.forja.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [Exercise::class, Routine::class, RoutineExercise::class, Workout::class, WorkoutSet::class],
    version = 1,
    exportSchema = true,
)
abstract class ForjaDatabase : RoomDatabase() {
    abstract fun dao(): ForjaDao

    companion object {
        fun create(context: Context): ForjaDatabase =
            Room.databaseBuilder(context, ForjaDatabase::class.java, "forja.db").build()
    }
}
