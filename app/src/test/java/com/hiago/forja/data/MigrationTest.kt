package com.hiago.forja.data

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Garante que quem tem o banco da primeira versão do app atualiza sem perder nada.
 * Cria o banco v1 exatamente como o Room criava, abre com o código atual (que roda as migrações
 * e confere se o esquema final bate com as tabelas de hoje) e confere os dados.
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    private val ctx = ApplicationProvider.getApplicationContext<Context>()
    private val name = "migracao-teste.db"

    @Before fun limpa() { ctx.deleteDatabase(name) }
    @After fun apaga() { ctx.deleteDatabase(name) }

    private val v1 = listOf(
        "CREATE TABLE IF NOT EXISTS `exercises` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, " +
            "`muscleGroup` TEXT NOT NULL, `equipment` TEXT NOT NULL, `isCustom` INTEGER NOT NULL)",
        "CREATE UNIQUE INDEX IF NOT EXISTS `index_exercises_name` ON `exercises` (`name`)",
        "CREATE TABLE IF NOT EXISTS `routines` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `notes` TEXT NOT NULL)",
        "CREATE TABLE IF NOT EXISTS `routine_exercises` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `routineId` INTEGER NOT NULL, " +
            "`exerciseId` INTEGER NOT NULL, `position` INTEGER NOT NULL, `targetSets` INTEGER NOT NULL, " +
            "FOREIGN KEY(`routineId`) REFERENCES `routines`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , " +
            "FOREIGN KEY(`exerciseId`) REFERENCES `exercises`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        "CREATE INDEX IF NOT EXISTS `index_routine_exercises_routineId` ON `routine_exercises` (`routineId`)",
        "CREATE INDEX IF NOT EXISTS `index_routine_exercises_exerciseId` ON `routine_exercises` (`exerciseId`)",
        "CREATE TABLE IF NOT EXISTS `workouts` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, " +
            "`startTime` INTEGER NOT NULL, `endTime` INTEGER, `notes` TEXT NOT NULL, `routineId` INTEGER)",
        "CREATE INDEX IF NOT EXISTS `index_workouts_startTime` ON `workouts` (`startTime`)",
        "CREATE TABLE IF NOT EXISTS `workout_sets` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `workoutId` INTEGER NOT NULL, " +
            "`exerciseId` INTEGER NOT NULL, `exerciseOrder` INTEGER NOT NULL, `setIndex` INTEGER NOT NULL, `weightKg` REAL NOT NULL, " +
            "`reps` INTEGER NOT NULL, `isWarmup` INTEGER NOT NULL, `done` INTEGER NOT NULL, " +
            "FOREIGN KEY(`workoutId`) REFERENCES `workouts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , " +
            "FOREIGN KEY(`exerciseId`) REFERENCES `exercises`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        "CREATE INDEX IF NOT EXISTS `index_workout_sets_workoutId` ON `workout_sets` (`workoutId`)",
        "CREATE INDEX IF NOT EXISTS `index_workout_sets_exerciseId` ON `workout_sets` (`exerciseId`)",
    )

    private fun criaV1(fill: SupportSQLiteDatabase.() -> Unit) {
        val config = SupportSQLiteOpenHelper.Configuration.builder(ctx).name(name)
            .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(db: SupportSQLiteDatabase) = v1.forEach { db.execSQL(it) }
                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            }).build()
        FrameworkSQLiteOpenHelperFactory().create(config).use { it.writableDatabase.fill() }
    }

    @Test fun v1AteAtualSemPerderDados() = runBlocking {
        criaV1 {
            execSQL("INSERT INTO exercises (id, name, muscleGroup, equipment, isCustom) VALUES (1, 'Supino reto', 'Peito', '', 0)")
            execSQL("INSERT INTO routines (id, name, notes) VALUES (1, 'Peito', '')")
            execSQL("INSERT INTO routine_exercises (id, routineId, exerciseId, position, targetSets) VALUES (1, 1, 1, 0, 4)")
            execSQL("INSERT INTO workouts (id, title, startTime, endTime, notes, routineId) VALUES (1, 'Peito', 1000, 5000, 'ok', 1)")
            execSQL("INSERT INTO workout_sets (workoutId, exerciseId, exerciseOrder, setIndex, weightKg, reps, isWarmup, done) VALUES (1, 1, 0, 0, 40, 10, 1, 1)")
            execSQL("INSERT INTO workout_sets (workoutId, exerciseId, exerciseOrder, setIndex, weightKg, reps, isWarmup, done) VALUES (1, 1, 0, 1, 80, 8, 0, 1)")
        }

        val db = ForjaDatabase.create(ctx, name)
        try {
            val dao = db.dao()
            assertEquals(3, db.openHelper.readableDatabase.version)

            val e = dao.exerciseOnce(1)!!
            assertEquals("Supino reto", e.name)
            assertEquals(null, e.restSeconds)
            assertEquals("", e.note)

            val sets = dao.setsForWorkoutOnce(1)
            assertEquals(listOf(SetType.WARMUP, SetType.NORMAL), sets.map { it.setType })
            assertEquals(listOf(40.0, 80.0), sets.map { it.weightKg })
            assertTrue(sets.all { it.targetReps == "" })

            val item = dao.routineItemsOnce(1).single()
            assertEquals(4, item.targetSets)
            assertEquals(0, item.warmupSets)
            assertEquals("", item.repRange)

            // tabela nova da v3 existe e funciona
            dao.insertBodyLog(BodyLog(date = 1000, weightKg = 80.0))
            assertEquals(80.0, dao.bodyLogs().first().single().weightKg!!, 0.0)
        } finally {
            db.close()
        }
    }
}
