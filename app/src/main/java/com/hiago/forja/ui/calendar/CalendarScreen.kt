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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hiago.forja.MainViewModel
import com.hiago.forja.PtBr
import com.hiago.forja.fmtDay
import com.hiago.forja.fmtTime
import com.hiago.forja.toLocalDate
import com.hiago.forja.ui.components.BackHeader
import com.hiago.forja.ui.components.Hint
import com.hiago.forja.ui.components.SectionTitle
import com.hiago.forja.ui.history.WorkoutCard
import com.hiago.forja.ui.theme.CantoCampo
import com.hiago.forja.ui.theme.CantoPequeno
import com.hiago.forja.ui.theme.Laranja
import com.hiago.forja.weekStart
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val monthFmt = DateTimeFormatter.ofPattern("MMMM 'de' yyyy", PtBr)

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

    Scaffold(topBar = { BackHeader("Calendário", onBack) }) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { monthOffset-- }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Mês anterior") }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(monthFmt.format(month.atDay(1)).replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.titleLarge)
                        val count = inMonth.values.sumOf { it.size }
                        Hint("$count ${if (count == 1) "treino" else "treinos"} · meta batida em $metWeeks ${if (metWeeks == 1) "semana" else "semanas"}", align = TextAlign.Center)
                    }
                    IconButton(onClick = { monthOffset++ }, enabled = monthOffset < 0) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Próximo mês") }
                }
                Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp)) {
                    listOf("S", "T", "Q", "Q", "S", "S", "D").forEach { Hint(it, Modifier.weight(1f), align = TextAlign.Center) }
                    Spacer(Modifier.width(24.dp))
                }
                // grade do mês começando na segunda-feira; a chama no fim da linha marca a meta batida
                val first = month.atDay(1)
                val start = weekStart(first)
                val weeks = ((month.atEndOfMonth().toEpochDay() - start.toEpochDay()) / 7 + 1).toInt()
                for (w in 0 until weeks) {
                    val weekMonday = start.plusWeeks(w.toLong())
                    val met = (perWeek[weekMonday] ?: 0) >= settings.target
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        for (d in 0..6) {
                            val day = weekMonday.plusDays(d.toLong())
                            if (YearMonth.from(day) == month) DayCell(day, byDay[day]?.size ?: 0, day == today, day == selected, Modifier.weight(1f)) { selected = day }
                            else Spacer(Modifier.weight(1f))
                        }
                        Box(Modifier.width(24.dp), contentAlignment = Alignment.CenterEnd) {
                            if (met) Icon(Icons.Outlined.LocalFireDepartment, "Meta batida", Modifier.size(18.dp), tint = Laranja)
                        }
                    }
                }
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.LocalFireDepartment, null, Modifier.size(16.dp), tint = Laranja)
                    Hint("Semana com a meta batida", Modifier.padding(start = 6.dp))
                }
                selected?.let {
                    SectionTitle(fmtDay(it.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()))
                    if (dayList.isEmpty()) Hint("Sem treino neste dia.")
                }
            }
            items(dayList, key = { it.workout.id }) { s -> WorkoutCard(s, fmtTime(s.workout.startTime)) { openWorkout(s.workout.id) } }
            item {
                SectionTitle("Meta e lembrete")
                GoalSettingsCard(vm)
            }
        }
    }
}

@Composable
private fun DayCell(day: LocalDate, count: Int, today: Boolean, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val trained = count > 0
    Box(modifier.aspectRatio(1f).padding(1.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier.fillMaxSize()
                .then(if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CantoCampo) else Modifier)
                .padding(3.dp).clip(CantoPequeno)
                .background(if (trained) Laranja else Color.Transparent)
                .then(if (today && !trained) Modifier.border(2.dp, Laranja, CantoPequeno) else Modifier)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "${day.dayOfMonth}",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = if (trained || today) FontWeight.Bold else FontWeight.Normal),
                color = when {
                    trained -> MaterialTheme.colorScheme.onPrimary
                    day.isAfter(LocalDate.now()) -> MaterialTheme.colorScheme.onSurfaceVariant
                    else -> MaterialTheme.colorScheme.onSurface
                },
            )
        }
    }
}
