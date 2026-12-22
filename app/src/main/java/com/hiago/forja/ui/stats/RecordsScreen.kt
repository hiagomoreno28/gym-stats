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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hiago.forja.MainViewModel
import com.hiago.forja.data.RecordType
import com.hiago.forja.fmtDate
import com.hiago.forja.fmtKg
import com.hiago.forja.fmtVolume
import com.hiago.forja.stats.Progress
import com.hiago.forja.ui.components.SectionTitle
import com.hiago.forja.ui.exercises.StallCard

private fun fmtRecord(type: RecordType, v: Double) = when (type) {
    RecordType.SET_VOLUME -> fmtVolume(v)
    else -> "${fmtKg(Math.round(v * 10) / 10.0)} kg"
}

/** Recordes com data (os mais recentes primeiro), melhores marcas por exercício e exercícios estagnados. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordsScreen(vm: MainViewModel, onBack: () -> Unit, openExercise: (Long) -> Unit, openWorkout: (Long) -> Unit) {
    val days by vm.workoutDays.collectAsStateWithLifecycle()
    val overview by produceState<MainViewModel.ProgressOverview?>(null, days) { value = vm.progressOverview() }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var showAll by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } },
                title = { Text("Recordes") },
            )
        },
    ) { pad ->
        val o = overview
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(16.dp)) {
            if (o == null) {
                item { Text("Calculando…", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                return@LazyColumn
            }
            if (o.stalls.isNotEmpty()) {
                item {
                    SectionTitle("Estagnados")
                    Text(
                        "Exercícios que você continua fazendo, mas que não batem o 1RM estimado há pelo menos 3 treinos e 3 semanas.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.size(8.dp))
                }
                items(o.stalls, key = { "stall-${it.exerciseId}" }) { s ->
                    StallCard(s, Modifier.padding(bottom = 8.dp)) { openExercise(s.exerciseId) }
                }
            }
            item {
                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = tab == 0, onClick = { tab = 0 }, label = { Text("Recentes") })
                    FilterChip(selected = tab == 1, onClick = { tab = 1 }, label = { Text("Por exercício") })
                }
            }
            if (tab == 0) {
                val events = o.events.asReversed()
                if (events.isEmpty()) item {
                    Text(
                        "Ainda sem recordes. Eles aparecem quando você supera uma marca de um exercício que já fez antes.",
                        Modifier.padding(top = 12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                items(if (showAll) events else events.take(40), key = { "ev-${it.workoutId}-${it.exerciseId}-${it.type}" }) { ev ->
                    Row(
                        Modifier.fillMaxWidth().clickable { openWorkout(ev.workoutId) }.padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(ev.exerciseName, maxLines = 1, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${fmtDate(ev.date)} · ${ev.type.label}",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(fmtRecord(ev.type, ev.value), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                            Text(
                                "antes ${fmtRecord(ev.type, ev.previous)}",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    HorizontalDivider()
                }
                if (events.size > 40) item {
                    TextButton(onClick = { showAll = !showAll }) { Text(if (showAll) "Mostrar menos" else "Ver todos (${events.size})") }
                }
            } else {
                items(o.bests, key = { "best-${it.exerciseId}" }) { b ->
                    Column(Modifier.fillMaxWidth().clickable { openExercise(b.exerciseId) }.padding(vertical = 10.dp)) {
                        Text(b.exerciseName, maxLines = 1, fontWeight = FontWeight.SemiBold)
                        BestLine("Maior carga", "${fmtKg(b.bestKg)} kg", b.bestKgDate)
                        BestLine("1RM estimado", "${fmtKg(Math.round(b.best1rm * 10) / 10.0)} kg", b.best1rmDate)
                        BestLine("Melhor série", b.bestSetText, b.bestSetDate)
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun BestLine(label: String, value: String, date: Long) {
    Row(Modifier.fillMaxWidth().padding(top = 2.dp)) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, Modifier.padding(horizontal = 8.dp), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        Text(fmtDate(date), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
