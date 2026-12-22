package com.hiago.forja.ui.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hiago.forja.MainViewModel
import com.hiago.forja.data.ExerciseStat
import com.hiago.forja.stats.StatsCalc
import com.hiago.forja.fmtDate
import com.hiago.forja.fmtDuration
import com.hiago.forja.fmtKg
import com.hiago.forja.fmtShort
import com.hiago.forja.fmtVolume
import com.hiago.forja.ui.components.BarChart
import com.hiago.forja.ui.demo.ExerciseThumb
import com.hiago.forja.ui.components.RadarChart
import com.hiago.forja.ui.components.SectionTitle
import com.hiago.forja.ui.components.StatTile
import com.hiago.forja.weekStart
import java.time.LocalDate
import kotlin.math.abs

private data class Period(val days: Int, val label: String)

private val periods = listOf(
    Period(7, "Últimos 7 dias"),
    Period(30, "Últimos 30 dias"),
    Period(90, "Últimos 3 meses"),
    Period(180, "Últimos 6 meses"),
    Period(365, "Último ano"),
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

private val groupColors = mapOf(
    "Peito" to Color(0xFFFF7A1A), "Costas" to Color(0xFF4F8DFF), "Ombros" to Color(0xFFB07CFF),
    "Bíceps" to Color(0xFFFF5C8A), "Tríceps" to Color(0xFFFFC23D), "Pernas" to Color(0xFF3DDC84),
    "Abdômen" to Color(0xFF34D1C9), "Cardio" to Color(0xFFFF6B6B),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(vm: MainViewModel, openExercise: (Long) -> Unit, openBody: () -> Unit = {}, openRecords: () -> Unit = {}) {
    val stats by vm.workoutStats.collectAsStateWithLifecycle()
    val records by vm.exerciseRecords.collectAsStateWithLifecycle()
    var weeks by rememberSaveable { mutableIntStateOf(12) }
    var periodIdx by rememberSaveable { mutableIntStateOf(1) }
    var periodMenu by remember { mutableStateOf(false) }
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
    val labels = weekStarts.mapIndexed { i, d -> if (i % 3 == (weeks - 1) % 3) fmtShort(d) else "" }

    Scaffold(topBar = { TopAppBar(title = { Text("Estatísticas", style = MaterialTheme.typography.headlineMedium) }) }) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(16.dp)) {
            item {
                com.hiago.forja.ui.body.BodySummaryCard(vm, openBody)
                Spacer(Modifier.size(12.dp))
            }
            if (stats.isEmpty()) {
                item {
                    Text(
                        "Suas estatísticas aparecem aqui depois do primeiro treino finalizado (ou depois de importar o histórico do Hevy).",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                return@LazyColumn
            }

            // ---------- Seletor de período ----------
            item {
                Box(Modifier.fillMaxWidth()) {
                    Row(
                        Modifier.fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(14.dp))
                            .border(com.hiago.forja.ui.theme.BordaCard, RoundedCornerShape(14.dp))
                            .clickable { periodMenu = true }
                            .padding(vertical = 14.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(period.label.uppercase(), style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp, letterSpacing = 1.sp))
                        Spacer(Modifier.size(6.dp))
                        Icon(Icons.Default.KeyboardArrowDown, null)
                    }
                    DropdownMenu(expanded = periodMenu, onDismissRequest = { periodMenu = false }) {
                        periods.forEachIndexed { i, p ->
                            DropdownMenuItem(text = { Text(p.label) }, onClick = { periodIdx = i; periodMenu = false })
                        }
                    }
                }
            }

            // ---------- Distribuição muscular ----------
            item {
                SectionTitle("Distribuição muscular")
                Text(
                    "Séries por grupo muscular, comparando com o período anterior de mesmo tamanho.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                RadarChart(
                    axes = radarAxes.map { it.first },
                    current = radarValues(curEx),
                    previous = radarValues(prevEx),
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    LegendDot(MaterialTheme.colorScheme.primary, "Atual")
                    Spacer(Modifier.size(16.dp))
                    LegendDot(Color(0xFF9A9AA0), "Anterior")
                }
                Spacer(Modifier.size(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DeltaTile("Treinos", curTotals.workouts.toString(), (curTotals.workouts - prevTotals.workouts).toDouble(), { it.toInt().toString() }, Modifier.weight(1f))
                    DeltaTile("Duração", fmtDuration(curTotals.durationMs), (curTotals.durationMs - prevTotals.durationMs).toDouble(), { fmtDuration(it.toLong()) }, Modifier.weight(1f))
                }
                Spacer(Modifier.size(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DeltaTile("Volume", fmtVolume(curTotals.volume), curTotals.volume - prevTotals.volume, { fmtVolume(it) }, Modifier.weight(1f))
                    DeltaTile("Séries", curTotals.sets.toString(), (curTotals.sets - prevTotals.sets).toDouble(), { it.toInt().toString() }, Modifier.weight(1f))
                }
                SectionTitle("Principais exercícios")
                if (topExercises.isEmpty()) Text("Nenhum treino neste período.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(if (showAllTop) topExercises else topExercises.take(6), key = { "top-${it.exerciseId}" }) { t ->
                Row(
                    Modifier.fillMaxWidth().clickable { openExercise(t.exerciseId) }.padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val c = groupColors[t.muscleGroup] ?: MaterialTheme.colorScheme.outline
                    ExerciseThumb(t.name, t.muscleGroup, 52.dp, background = c.copy(alpha = 0.18f))
                    Spacer(Modifier.size(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(t.name, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "${t.times} ${if (t.times == 1) "vez" else "vezes"} · ${t.sets} séries",
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                HorizontalDivider()
            }
            if (topExercises.size > 6) item {
                TextButton(onClick = { showAllTop = !showAllTop }) {
                    Text(if (showAllTop) "Mostrar menos" else "Ver todos (${topExercises.size})")
                }
            }

            // ---------- Semanas ----------
            item {
                SectionTitle("Por semana")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    listOf(8, 12, 26, 52).forEach { n ->
                        FilterChip(selected = weeks == n, onClick = { weeks = n }, label = { Text("$n sem") })
                    }
                }
                Spacer(Modifier.size(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("Volume nesta semana", fmtVolume(byWeekVolume[thisWeek] ?: 0.0), Modifier.weight(1f))
                    StatTile("Semanas seguidas", streak.toString(), Modifier.weight(1f))
                }
                SectionTitle("Volume por semana")
                BarChart(weekStarts.map { byWeekVolume[it] ?: 0.0 }, labels, valueLabel = { fmtVolume(it) })
                SectionTitle("Treinos por semana")
                BarChart(weekStarts.map { (workoutsByWeek[it] ?: 0).toDouble() }, labels, valueLabel = { it.toInt().toString() })
                SectionTitle("Recordes por exercício")
                TextButton(onClick = openRecords) { Text("Ver recordes com datas e exercícios estagnados") }
                Row(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
                    Text("Exercício", Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Carga", Modifier.padding(horizontal = 8.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("1RM est.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(records, key = { "rec-${it.exerciseId}" }) { r ->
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

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).background(color, CircleShape))
        Spacer(Modifier.size(6.dp))
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Card com valor do período e diferença em relação ao período anterior. */
@Composable
private fun DeltaTile(label: String, value: String, delta: Double, fmt: (Double) -> String, modifier: Modifier = Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer), border = com.hiago.forja.ui.theme.BordaCard) {
        Column(Modifier.padding(14.dp)) {
            Text(label.uppercase(), style = com.hiago.forja.ui.theme.Rotulo, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = com.hiago.forja.ui.theme.NumeroGrande.copy(fontSize = 30.sp, lineHeight = 32.sp), maxLines = 1)
            val up = delta > 0
            val color = when {
                delta > 0 -> Color(0xFF3DDC84)
                delta < 0 -> Color(0xFFFF6B6B)
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (delta != 0.0) Icon(if (up) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward, null, Modifier.size(16.dp), tint = color)
                Text(if (delta == 0.0) "igual" else fmt(abs(delta)), style = MaterialTheme.typography.bodyMedium, color = color)
            }
        }
    }
}
