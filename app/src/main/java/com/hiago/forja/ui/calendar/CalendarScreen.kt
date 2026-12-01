package com.hiago.forja.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hiago.forja.MainViewModel
import com.hiago.forja.PtBr
import com.hiago.forja.fmtDate
import com.hiago.forja.fmtDuration
import com.hiago.forja.fmtVolume
import com.hiago.forja.toLocalDate
import com.hiago.forja.weekStart
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

private val monthFmt = DateTimeFormatter.ofPattern("MMMM 'de' yyyy", PtBr)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(vm: MainViewModel, onBack: () -> Unit, openWorkout: (Long) -> Unit) {
    val summaries by vm.summaries.collectAsStateWithLifecycle()
    val settings by vm.goalSettings.collectAsStateWithLifecycle()
    var monthOffset by rememberSaveable { mutableStateOf(0L) }
    val month = YearMonth.now().plusMonths(monthOffset)
    var selected by remember { mutableStateOf<LocalDate?>(LocalDate.now()) }
    val today = LocalDate.now()

    val byDay = summaries.groupBy { it.workout.startTime.toLocalDate() }
    val perWeek = byDay.entries.groupBy({ weekStart(it.key) }, { it.value.size }).mapValues { it.value.sum() }
    val inMonth = byDay.filterKeys { YearMonth.from(it) == month }
    val metWeeks = perWeek.filter { (w, n) -> n >= settings.target && (YearMonth.from(w) == month || YearMonth.from(w.plusDays(6)) == month) }.size
    val dayList = selected?.let { byDay[it] }.orEmpty()

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } },
                title = { Text("Calendário") },
            )
        },
    ) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(16.dp)) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { monthOffset-- }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Mês anterior") }
                    Text(
                        monthFmt.format(month.atDay(1)).replaceFirstChar { it.uppercase() },
                        Modifier.weight(1f), textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                    )
                    IconButton(onClick = { monthOffset++ }, enabled = monthOffset < 0) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Próximo mês") }
                }
                Text(
                    "${inMonth.values.sumOf { it.size }} treinos · $metWeeks semana(s) com a meta de ${settings.target} batida",
                    Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.size(12.dp))
                Row(Modifier.fillMaxWidth()) {
                    listOf("S", "T", "Q", "Q", "S", "S", "D").forEach {
                        Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.size(6.dp))
                // grade do mês começando na segunda-feira
                val first = month.atDay(1)
                val start = weekStart(first)
                val weeks = ((month.atEndOfMonth().toEpochDay() - start.toEpochDay()) / 7 + 1).toInt()
                for (w in 0 until weeks) {
                    val weekMonday = start.plusWeeks(w.toLong())
                    val met = (perWeek[weekMonday] ?: 0) >= settings.target
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 2.dp)
                            .background(if (met) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f) else MaterialTheme.colorScheme.background, CircleShape),
                    ) {
                        for (d in 0..6) {
                            val day = weekMonday.plusDays(d.toLong())
                            val inThisMonth = YearMonth.from(day) == month
                            val count = byDay[day]?.size ?: 0
                            Box(
                                Modifier.weight(1f).aspectRatio(1f).padding(3.dp)
                                    .then(if (day == selected) Modifier.border(2.dp, MaterialTheme.colorScheme.secondary, CircleShape) else Modifier)
                                    .background(if (count > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.background, CircleShape)
                                    .clickable(enabled = inThisMonth) { selected = day },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    if (inThisMonth) "${day.dayOfMonth}" else "",
                                    fontWeight = if (day == today) FontWeight.ExtraBold else FontWeight.Normal,
                                    color = when {
                                        count > 0 -> MaterialTheme.colorScheme.onPrimary
                                        day == today -> MaterialTheme.colorScheme.primary
                                        day.isAfter(today) -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                        else -> MaterialTheme.colorScheme.onSurface
                                    },
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.size(4.dp))
                Text(
                    "Faixa clara = semana em que a meta foi batida.",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.size(16.dp))
                selected?.let {
                    Text(fmtDate(it.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (dayList.isEmpty()) Text("Sem treino neste dia.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.size(8.dp))
                }
            }
            items(dayList, key = { it.workout.id }) { s ->
                Card(
                    Modifier.fillMaxWidth().padding(bottom = 8.dp).clickable { openWorkout(s.workout.id) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer), border = com.hiago.forja.ui.theme.BordaCard,
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Text(s.workout.title, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${fmtDuration((s.workout.endTime ?: s.workout.startTime) - s.workout.startTime)} · ${fmtVolume(s.volume)} · ${s.setCount} séries",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

