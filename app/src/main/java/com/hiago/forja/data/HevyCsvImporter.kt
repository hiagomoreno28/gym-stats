package com.hiago.forja.data

import androidx.room.withTransaction
import java.io.InputStream
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Importa o CSV de "Exportar treinos" do Hevy.
 * Colunas esperadas (as que faltarem são ignoradas):
 * title, start_time, end_time, description, exercise_title, set_index, set_type,
 * weight_kg (ou weight_lbs), reps
 */
class HevyCsvImporter(private val db: ForjaDatabase) {

    data class Result(val workouts: Int, val sets: Int, val skipped: Int, val newExercises: Int)

    suspend fun import(input: InputStream): Result {
        val text = input.bufferedReader(Charsets.UTF_8).use { it.readText() }.removePrefix("﻿")
        val rows = parseCsv(text).filter { r -> r.any { it.isNotBlank() } }
        require(rows.size >= 2) { "O arquivo está vazio." }
        val header = rows.first().map { it.trim().lowercase() }
        fun col(name: String) = header.indexOf(name)
        val iTitle = col("title")
        val iStart = col("start_time")
        val iEnd = col("end_time")
        val iDesc = col("description")
        val iEx = col("exercise_title")
        val iSetIdx = col("set_index")
        val iType = col("set_type")
        val iKg = col("weight_kg")
        val iLbs = col("weight_lbs")
        val iReps = col("reps")
        require(iStart >= 0 && iEx >= 0) { "Não parece um CSV do Hevy (faltam as colunas start_time/exercise_title)." }

        fun List<String>.at(i: Int) = if (i in indices) TextRepair.fix(this[i].trim()) else ""

        // Agrupa as linhas por treino (título + horário de início), mantendo a ordem.
        val groups = LinkedHashMap<String, MutableList<List<String>>>()
        for (r in rows.drop(1)) {
            val key = r.at(iTitle) + "|" + r.at(iStart)
            groups.getOrPut(key) { mutableListOf() }.add(r)
        }

        val dao = db.dao()
        var workouts = 0
        var sets = 0
        var skipped = 0
        var newExercises = 0

        db.withTransaction {
            for ((_, lines) in groups) {
                val first = lines.first()
                val start = parseDate(first.at(iStart)) ?: continue
                if (dao.countWorkoutsAt(start) > 0) { skipped++; continue }
                val end = parseDate(first.at(iEnd)) ?: start
                val workoutId = dao.insertWorkout(
                    Workout(
                        title = first.at(iTitle).ifBlank { "Treino" },
                        startTime = start,
                        endTime = maxOf(end, start),
                        notes = first.at(iDesc),
                    )
                )
                workouts++
                val order = LinkedHashMap<String, Int>()
                val counters = HashMap<String, Int>()
                val newSets = mutableListOf<WorkoutSet>()
                for (r in lines) {
                    val exName = r.at(iEx)
                    if (exName.isBlank()) continue
                    val existing = dao.exerciseByName(exName)
                    val exerciseId = existing?.id ?: run {
                        newExercises++
                        dao.insertExercise(Exercise(name = exName, muscleGroup = MuscleGuess.guess(exName), isCustom = true))
                    }
                    val exOrder = order.getOrPut(exName) { order.size }
                    val idx = r.at(iSetIdx).toIntOrNull() ?: counters[exName] ?: 0
                    counters[exName] = idx + 1
                    val kg = r.at(iKg).toDoubleOrNull()
                        ?: r.at(iLbs).toDoubleOrNull()?.let { it * 0.45359237 }
                        ?: 0.0
                    val reps = r.at(iReps).toDoubleOrNull()?.toInt() ?: 0
                    val type = when (r.at(iType).lowercase()) {
                        "warmup" -> SetType.WARMUP
                        "failure" -> SetType.FAILURE
                        "dropset", "drop", "drop_set" -> SetType.DROP
                        else -> SetType.NORMAL
                    }
                    newSets += WorkoutSet(
                        workoutId = workoutId,
                        exerciseId = exerciseId,
                        exerciseOrder = exOrder,
                        setIndex = idx,
                        weightKg = kg,
                        reps = reps,
                        isWarmup = type == SetType.WARMUP,
                        setType = type,
                        done = true,
                    )
                }
                dao.insertSets(newSets)
                sets += newSets.size
            }
        }
        return Result(workouts, sets, skipped, newExercises)
    }

    private val patterns = listOf(
        "d MMM yyyy, HH:mm", "d MMM yyyy, H:mm", "dd MMM yyyy, HH:mm",
        "yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd HH:mm", "yyyy-MM-dd'T'HH:mm:ss",
        "dd/MM/yyyy HH:mm", "d/M/yyyy, HH:mm",
    )
    private val locales = listOf(Locale.ENGLISH, Locale("pt", "BR"))

    private fun parseDate(raw: String): Long? {
        if (raw.isBlank()) return null
        val s = raw.replace(".", "").trim()
        runCatching { return OffsetDateTime.parse(raw).toInstant().toEpochMilli() }
        for (loc in locales) for (p in patterns) {
            val r = runCatching {
                LocalDateTime.parse(s, DateTimeFormatter.ofPattern(p, loc))
                    .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            }
            if (r.isSuccess) return r.getOrNull()
        }
        return null
    }

    companion object {
        /** Parser CSV simples com suporte a aspas e quebras de linha dentro de campos. */
        fun parseCsv(text: String): List<List<String>> {
            val rows = mutableListOf<List<String>>()
            var row = mutableListOf<String>()
            val field = StringBuilder()
            var inQuotes = false
            var i = 0
            while (i < text.length) {
                val c = text[i]
                if (inQuotes) {
                    if (c == '"') {
                        if (i + 1 < text.length && text[i + 1] == '"') { field.append('"'); i++ } else inQuotes = false
                    } else field.append(c)
                } else when (c) {
                    '"' -> inQuotes = true
                    ',' -> { row.add(field.toString()); field.clear() }
                    '\n' -> { row.add(field.toString()); field.clear(); rows.add(row); row = mutableListOf() }
                    '\r' -> {}
                    else -> field.append(c)
                }
                i++
            }
            if (field.isNotEmpty() || row.isNotEmpty()) { row.add(field.toString()); rows.add(row) }
            return rows
        }
    }
}
