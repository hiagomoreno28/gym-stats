package com.hiago.forja.ui.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.MonitorWeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hiago.forja.MainViewModel
import com.hiago.forja.data.ExerciseStat
import com.hiago.forja.fmtDay
import com.hiago.forja.fmtDuration
import com.hiago.forja.fmtShort
import com.hiago.forja.fmtVolume
import com.hiago.forja.stats.StatsCalc
import com.hiago.forja.ui.body.bodySummary
import com.hiago.forja.ui.components.Chevron
import com.hiago.forja.ui.components.BarChart
import com.hiago.forja.ui.components.ChipRow
import com.hiago.forja.ui.components.Delta
import com.hiago.forja.ui.components.ExerciseRow
import com.hiago.forja.ui.components.ForjaCard
import com.hiago.forja.ui.components.Hint
import com.hiago.forja.ui.components.LinkButton
import com.hiago.forja.ui.components.ListCard
import com.hiago.forja.ui.components.ListCardItem
import com.hiago.forja.ui.components.Metric
import com.hiago.forja.ui.components.OptionRow
import com.hiago.forja.ui.components.PeriodPicker
import com.hiago.forja.ui.components.RadarChart
import com.hiago.forja.ui.components.RowDivider
import com.hiago.forja.ui.components.SectionTitle
import com.hiago.forja.ui.components.StatTile
import com.hiago.forja.ui.components.TabHeader
import com.hiago.forja.ui.theme.Laranja
import com.hiago.forja.weekStart
import java.time.LocalDate

private data class Period(val days: Int, val label: String)

private val periods = listOf(
    Period(7, "7 dias"),
    Period(30, "30 dias"),
    Period(90, "3 meses"),
    Period(180, "6 meses"),
    Period(365, "1 ano"),
)

/** Eixos do radar e quais grupos do app entram em cada um. */
private val radarAxes = listOf(
    "Costas" to setOf("Costas"),
    "Peito" to setOf("Peito"),
    "Core" to setOf("Abdômen"),
    "Ombros" to setOf("Ombros"),
    "Braços" to setOf("Bíceps", "Tríceps"),
    "Pernas" to setOf("Pernas"),
)

private val weekOptions = listOf(8, 12, 26, 52)

@Composable
fun StatsScreen(vm: MainViewModel, openExercise: (Long) -> Unit, openBody: () -> Unit = {}, openRecords: () -> Unit = {}) {
    val stats by vm.workoutStats.collectAsStateWithLifecycle()
    val bodyLogs by vm.bodyLogs.collectAsStateWithLifecycle()
    val days by vm.workoutDays.collectAsStateWithLifecycle()
    val overview by produceState<MainViewModel.ProgressOverview?>(null, days) { value = vm.progressOverview() }
    var weeks by rememberSaveable { mutableIntStateOf(12) }
    var periodIdx by rememberSaveable { mutableIntStateOf(1) }
    var weekMetric by rememberSaveable { mutableIntStateOf(0) }
    var showAllTop by remember { mutableStateOf(false) }
    val period = periods[periodIdx]

    // "agora" fica fixo enquanto o período não muda, para as consultas não serem refeitas a cada quadro
    val now = remember(periodIdx) { System.currentTimeMillis() }
    val dayMs = 86_400_000L
    val curStart = now - period.days * dayMs
    val prevStart = now - 2 * period.days * dayMs
    val curEx by remember(curStart) { vm.exerciseStats(curStart, Long.MAX_VALUE) }.collectAsStateWithLifecycle(emptyList())
    val prevEx by remember(curStart) { vm.exerciseStats(prevStart, curStart) }.collectAsStateWithLifecycle(emptyList())
    val curTotals = remember(stats, curStart) { StatsCalc.totals(StatsCalc.between(stats, curStart)) }
    val prevTotals = remember(stats, curStart) { StatsCalc.totals(StatsCalc.between(stats, prevStart, curStart)) }

    fun radarValues(list: List<ExerciseStat>): List<Double> {
        val byMuscle = StatsCalc.setsByMuscle(list)
        return radarAxes.map { (_, groups) -> groups.sumOf { byMuscle[it] ?: 0 }.toDouble() }
    }

    val topExercises = remember(curEx) { StatsCalc.topExercises(curEx) }

    val today = LocalDate.now()
    val thisWeek = weekStart(today)
    val weekStarts = (weeks - 1 downTo 0).map { thisWeek.minusWeeks(it.toLong()) }
    val byWeekVolume = remember(stats) { StatsCalc.volumeByWeek(stats) }
    val workoutsByWeek = remember(stats) { StatsCalc.workoutsByWeek(stats) }
    val streak = remember(workoutsByWeek) { StatsCalc.weekStreak(workoutsByWeek, today) }
    val labels = weekStarts.mapIndexed { i, d -> if (i == 0 || i == weeks - 1 || i == weeks / 3 || i == 2 * weeks / 3) fmtShort(d) else "" }

    Scaffold(topBar = { TabHeader("Estatísticas", "Comparado com o período anterior") }) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
            if (stats.isNotEmpty()) item {
                ChipRow(periods.map { it.label }, periodIdx, { periodIdx = it })
                Column(Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatTile("Treinos", curTotals.workouts.toString(), Modifier.weight(1f).fillMaxHeight(), Delta.of((curTotals.workouts - prevTotals.workouts).toDouble(), true) { it.toInt().toString() })
                        StatTile("Duração", fmtDuration(curTotals.durationMs), Modifier.weight(1f).fillMaxHeight(), Delta.of((curTotals.durationMs - prevTotals.durationMs).toDouble(), true) { fmtDuration(it.toLong()) })
                    }
                    Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatTile("Volume", fmtVolume(curTotals.volume), Modifier.weight(1f).fillMaxHeight(), Delta.of(curTotals.volume - prevTotals.volume, true) { fmtVolume(it) })
                        StatTile("Séries", curTotals.sets.toString(), Modifier.weight(1f).fillMaxHeight(), Delta.of((curTotals.sets - prevTotals.sets).toDouble(), true) { it.toInt().toString() })
                    }
                }
            }
            item {
                ListCard {
                    OptionRow(Icons.Outlined.MonitorWeight, "Corpo", bodySummary(bodyLogs), onClick = openBody) { Chevron() }
                    if (stats.isNotEmpty()) {
                        RowDivider()
                        OptionRow(Icons.Outlined.EmojiEvents, "Recordes", recordsSummary(overview), onClick = openRecords) { Chevron() }
                    }
                }
            }
            if (stats.isEmpty()) {
                item { Hint("Suas estatísticas aparecem aqui depois do primeiro treino finalizado, ou depois de importar o histórico do Hevy.", Modifier.padding(top = 16.dp)) }
                return@LazyColumn
            }

            item {
                SectionTitle("Distribuição muscular")
                ForjaCard {
                    RadarChart(axes = radarAxes.map { it.first }, current = radarValues(curEx), previous = radarValues(prevEx))
                    Row(Modifier.align(Alignment.CenterHorizontally), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        Legend(dashed = false, "Atual")
                        Legend(dashed = true, "Anterior")
                    }
                }

                SectionTitle("Por semana") { PeriodPicker(weekOptions.map { "$it semanas" }, weekOptions.indexOf(weeks)) { weeks = weekOptions[it] } }
                ChipRow(listOf("Volume", "Treinos"), weekMetric, { weekMetric = it })
                ForjaCard(Modifier.padding(top = 10.dp)) {
                    val values = weekStarts.map { if (weekMetric == 0) byWeekVolume[it] ?: 0.0 else (workoutsByWeek[it] ?: 0).toDouble() }
                    val fmt = { v: Double -> if (weekMetric == 0) fmtVolume(v) else v.toInt().toString() }
                    Row {
                        Metric("Nesta semana", fmt(values.last()), Modifier.weight(1f), size = 26)
                        Metric("Semanas seguidas", streak.toString(), size = 26)
                    }
                    Hint("Maior semana: ${fmt(values.max())}", Modifier.padding(top = 10.dp, bottom = 6.dp))
                    BarChart(values, labels)
                }

                SectionTitle("Mais treinados")
                if (topExercises.isEmpty()) Hint("Nenhum treino neste período.")
            }
            val top = if (showAllTop) topExercises else topExercises.take(6)
            val more = topExercises.size > 6
            itemsIndexed(top, key = { _, t -> "top-${t.exerciseId}" }) { i, t ->
                ListCardItem(i == 0, i == top.lastIndex && !more) {
                    ExerciseRow(t.name, t.muscleGroup, "${t.times} ${if (t.times == 1) "vez" else "vezes"} · ${t.sets} séries", onClick = { openExercise(t.exerciseId) }) { Chevron() }
                }
            }
            if (more) item {
                ListCardItem(first = false, last = true) {
                    LinkButton(if (showAllTop) "Mostrar menos" else "Ver todos (${topExercises.size})", { showAllTop = !showAllTop }, Modifier.fillMaxWidth())
                }
            }
        }
    }
}

private fun recordsSummary(o: MainViewModel.ProgressOverview?): String {
    if (o == null) return ""
    val last = o.events.lastOrNull()
    val recent = last?.let { l -> o.events.count { it.workoutId == l.workoutId } } ?: 0
    return listOfNotNull(
        last?.let { "$recent ${if (recent == 1) "novo" else "novos"} em ${fmtDay(it.date).substringAfter(", ")}" },
        o.stalls.size.takeIf { it > 0 }?.let { "$it ${if (it == 1) "exercício estagnado" else "exercícios estagnados"}" },
    ).joinToString(" · ").ifBlank { "Suas melhores marcas" }
}

@Composable
private fun Legend(dashed: Boolean, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (dashed) Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            repeat(2) { Box(Modifier.size(width = 7.dp, height = 2.dp).background(MaterialTheme.colorScheme.onSurfaceVariant)) }
        } else Box(Modifier.size(width = 16.dp, height = 3.dp).background(Laranja))
        Hint(label, Modifier.padding(start = 6.dp))
    }
}
