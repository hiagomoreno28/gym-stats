package com.hiago.forja.ui.stats

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hiago.forja.MainViewModel
import com.hiago.forja.e1rm
import com.hiago.forja.fmtDate
import com.hiago.forja.fmtKg
import com.hiago.forja.fmtShort
import com.hiago.forja.fmtVolume
import com.hiago.forja.toLocalDate
import com.hiago.forja.ui.components.BarChart
import com.hiago.forja.ui.components.HorizontalBars
import com.hiago.forja.ui.components.SectionTitle
import com.hiago.forja.ui.components.StatTile
import com.hiago.forja.weekStart
import java.time.LocalDate

private data class Record(val exerciseId: Long, val name: String, val bestKg: Double, val best1rm: Double, val lastDate: Long)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(vm: MainViewModel, openExercise: (Long) -> Unit) {
    val points by vm.setPoints.collectAsStateWithLifecycle()
    var weeks by remember { mutableIntStateOf(12) }

    val today = LocalDate.now()
    val thisWeek = weekStart(today)
    val weekStarts = (weeks - 1 downTo 0).map { thisWeek.minusWeeks(it.toLong()) }
    val work = points.filter { !it.isWarmup }

    val byWeekVolume = work.groupBy { weekStart(it.startTime.toLocalDate()) }
        .mapValues { (_, v) -> v.sumOf { it.weightKg * it.reps } }
    val workoutsByWeek = points.distinctBy { it.workoutId }.groupBy { weekStart(it.startTime.toLocalDate()) }
        .mapValues { it.value.size.toDouble() }

    val totalWorkouts = points.distinctBy { it.workoutId }.size
    val last30 = points.filter { it.startTime.toLocalDate() >= today.minusDays(30) }
    val workouts30 = last30.distinctBy { it.workoutId }.size
    val streak = run {
        var w = thisWeek
        if ((workoutsByWeek[w] ?: 0.0) == 0.0) w = w.minusWeeks(1) // semana atual ainda pode estar em andamento
        var n = 0
        while ((workoutsByWeek[w] ?: 0.0) > 0) { n++; w = w.minusWeeks(1) }
        n
    }
    val setsPerGroup = last30.filter { !it.isWarmup }.groupBy { it.muscleGroup }
        .map { it.key to it.value.size.toDouble() }.sortedByDescending { it.second }

    val records = work.groupBy { it.exerciseId }.map { (id, list) ->
        Record(id, list.first().exerciseName, list.maxOf { it.weightKg }, list.maxOf { e1rm(it.weightKg, it.reps) }, list.maxOf { it.startTime })
    }.sortedByDescending { it.lastDate }

    val labels = weekStarts.mapIndexed { i, d -> if (i % 3 == (weeks - 1) % 3) fmtShort(d) else "" }

    Scaffold(topBar = { TopAppBar(title = { Text("Estatísticas", fontWeight = FontWeight.Bold) }) }) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(16.dp)) {
            if (points.isEmpty()) {
                item {
                    Text(
                        "Suas estatísticas aparecem aqui depois do primeiro treino finalizado (ou depois de importar o histórico do Hevy).",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                return@LazyColumn
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("Treinos (total)", totalWorkouts.toString(), Modifier.weight(1f))
                    StatTile("Últimos 30 dias", workouts30.toString(), Modifier.weight(1f))
                }
                Spacer(Modifier.size(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("Volume nesta semana", fmtVolume(byWeekVolume[thisWeek] ?: 0.0), Modifier.weight(1f))
                    StatTile("Semanas seguidas", streak.toString(), Modifier.weight(1f))
                }
                Spacer(Modifier.size(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Período:", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    listOf(8, 12, 26, 52).forEach { n ->
                        FilterChip(selected = weeks == n, onClick = { weeks = n }, label = { Text("${n} sem") })
                    }
                }
                SectionTitle("Volume por semana")
                BarChart(weekStarts.map { byWeekVolume[it] ?: 0.0 }, labels, valueLabel = { fmtVolume(it) })
                SectionTitle("Treinos por semana")
                BarChart(weekStarts.map { workoutsByWeek[it] ?: 0.0 }, labels, valueLabel = { it.toInt().toString() })
                SectionTitle("Séries por grupo muscular (30 dias)")
                if (setsPerGroup.isEmpty()) Text("Sem treinos nos últimos 30 dias.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                else HorizontalBars(setsPerGroup, valueLabel = { it.toInt().toString() }, modifier = Modifier.fillMaxWidth())
                SectionTitle("Recordes por exercício")
                Row(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
                    Text("Exercício", Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Carga", Modifier.padding(horizontal = 8.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("1RM est.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(records, key = { it.exerciseId }) { r ->
                Row(
                    Modifier.fillMaxWidth().clickable { openExercise(r.exerciseId) }.padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(r.name, maxLines = 1)
                        Text("último: ${fmtDate(r.lastDate)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("${fmtKg(r.bestKg)} kg", Modifier.padding(horizontal = 8.dp), fontWeight = FontWeight.SemiBold)
                    Text("${fmtKg(Math.round(r.best1rm * 10) / 10.0)} kg", color = MaterialTheme.colorScheme.primary)
                }
                HorizontalDivider()
            }
        }
    }
}

