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

    /** Uma série lida do CSV, antes de virar linha no banco. */
    data class ParsedSet(val exercise: String, val setIndex: Int, val weightKg: Double, val reps: Int, val type: String)

    /** Um treino lido do CSV. Os exercícios ficam na ordem em que aparecem. */
    data class ParsedWorkout(val title: String, val start: Long, val end: Long, val notes: String, val sets: List<ParsedSet>)

    suspend fun import(input: InputStream, zone: ZoneId = ZoneId.systemDefault()): Result {
        val text = input.bufferedReader(Charsets.UTF_8).use { it.readText() }
        val parsed = parse(text, zone)
        val dao = db.dao()
        var workouts = 0
        var sets = 0
        var skipped = 0
        var newExercises = 0

        db.withTransaction {
            val known = HashMap<String, Long>()
            for (pw in parsed) {
                if (dao.countWorkoutsAt(pw.start) > 0) { skipped++; continue }
                val workoutId = dao.insertWorkout(Workout(title = pw.title, startTime = pw.start, endTime = pw.end, notes = pw.notes))
                workouts++
                val order = LinkedHashMap<String, Int>()
                val newSets = pw.sets.map { ps ->
                    val exerciseId = known[ps.exercise] ?: (dao.exerciseByName(ps.exercise)?.id ?: run {
                        // o Hevy exporta em inglês: entra com o nome em português, no exercício que já existir com ele
                        val pt = ExerciseNames.find(ps.exercise)
                        val name = pt?.name ?: ps.exercise
                        dao.exerciseByName(name)?.id ?: run {
                            newExercises++
                            dao.insertExercise(Exercise(name = name, muscleGroup = pt?.group ?: MuscleGuess.guess(name), isCustom = true))
                        }
                    }).also { known[ps.exercise] = it }
                    WorkoutSet(
                        workoutId = workoutId,
                        exerciseId = exerciseId,
                        exerciseOrder = order.getOrPut(ps.exercise) { order.size },
                        setIndex = ps.setIndex,
                        weightKg = ps.weightKg,
                        reps = ps.reps,
                        isWarmup = ps.type == SetType.WARMUP,
                        setType = ps.type,
                        done = true,
                    )
                }
                dao.insertSets(newSets)
                sets += newSets.size
            }
        }
        return Result(workouts, sets, skipped, newExercises)
    }

    companion object {
        private val patterns = listOf(
            "d MMM yyyy, HH:mm", "d MMM yyyy, H:mm", "dd MMM yyyy, HH:mm",
            "yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd HH:mm", "yyyy-MM-dd'T'HH:mm:ss",
            "dd/MM/yyyy HH:mm", "d/M/yyyy, HH:mm",
        )
        private val locales = listOf(Locale.ENGLISH, Locale("pt", "BR"))

        fun parseDate(raw: String, zone: ZoneId = ZoneId.systemDefault()): Long? {
            if (raw.isBlank()) return null
            val s = raw.replace(".", "").trim()
            runCatching { return OffsetDateTime.parse(raw).toInstant().toEpochMilli() }
            for (loc in locales) for (p in patterns) {
                val r = runCatching {
                    LocalDateTime.parse(s, DateTimeFormatter.ofPattern(p, loc))
                        .atZone(zone).toInstant().toEpochMilli()
                }
                if (r.isSuccess) return r.getOrNull()
            }
            return null
        }

        /** Lê o texto do CSV e agrupa as linhas por treino (título + horário de início), mantendo a ordem. */
        fun parse(rawText: String, zone: ZoneId = ZoneId.systemDefault()): List<ParsedWorkout> {
            val text = rawText.removePrefix("\uFEFF")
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

            val groups = LinkedHashMap<String, MutableList<List<String>>>()
            for (r in rows.drop(1)) {
                groups.getOrPut(r.at(iTitle) + "|" + r.at(iStart)) { mutableListOf() }.add(r)
            }

            return groups.values.mapNotNull { lines ->
                val first = lines.first()
                val start = parseDate(first.at(iStart), zone) ?: return@mapNotNull null
                val end = parseDate(first.at(iEnd), zone) ?: start
                val counters = HashMap<String, Int>()
                val sets = lines.mapNotNull { r ->
                    val exName = r.at(iEx)
                    if (exName.isBlank()) return@mapNotNull null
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
                    ParsedSet(exName, idx, kg, reps, type)
                }
                ParsedWorkout(first.at(iTitle).ifBlank { "Treino" }, start, maxOf(end, start), first.at(iDesc), sets)
            }
        }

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
