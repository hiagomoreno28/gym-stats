package com.hiago.forja.repo

import com.hiago.forja.data.ForjaDatabase
import com.hiago.forja.data.HevyCsvImporter
import com.hiago.forja.data.SetType
import com.hiago.forja.fmtKgPonto
import java.io.InputStream
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Importar do Hevy e exportar o backup em CSV (mesmo formato, para reimportar). */
class BackupRepository(private val db: ForjaDatabase, private val zone: () -> ZoneId = ZoneId::systemDefault) {
    private val dao = db.dao()

    suspend fun importHevy(input: InputStream): HevyCsvImporter.Result = HevyCsvImporter(db).import(input, zone())

    data class Export(val csv: String, val workouts: Int)

    suspend fun exportCsv(): Export {
        val fmt = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.ENGLISH)
        val z = zone()
        fun d(ms: Long) = fmt.format(Instant.ofEpochMilli(ms).atZone(z))
        fun q(s: String) = "\"" + s.replace("\"", "\"\"") + "\""
        val workouts = dao.finishedWorkoutsOnce().associateBy { it.id }
        val sets = dao.allDoneSetsOnce()
        val sb = StringBuilder(HEADER).append('\n')
        for (s in sets) {
            val w = workouts[s.set.workoutId] ?: continue
            sb.append(listOf(
                q(w.title), q(d(w.startTime)), q(d(w.endTime ?: w.startTime)), q(w.notes), q(s.exerciseName),
                s.set.setIndex.toString(), q(if (s.set.setType == SetType.DROP) "dropset" else s.set.setType),
                fmtKgPonto(s.set.weightKg), s.set.reps.toString(),
            ).joinToString(",")).append('\n')
        }
        return Export(sb.toString(), workouts.size)
    }

    companion object {
        const val HEADER = "title,start_time,end_time,description,exercise_title,set_index,set_type,weight_kg,reps"
    }
}
