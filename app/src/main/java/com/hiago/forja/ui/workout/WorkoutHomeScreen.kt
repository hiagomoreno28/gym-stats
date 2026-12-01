package com.hiago.forja.ui.workout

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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hiago.forja.MainViewModel
import com.hiago.forja.fmtClock
import com.hiago.forja.ui.components.SectionTitle
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkoutHomeScreen(vm: MainViewModel, openWorkout: (Long) -> Unit, openRoutine: (Long) -> Unit, openCalendar: () -> Unit = {}) {
    val active by vm.activeWorkout.collectAsStateWithLifecycle()
    val routines by vm.routines.collectAsStateWithLifecycle()

    Scaffold(topBar = { TopAppBar(title = { Text("Treino", fontWeight = FontWeight.Bold) }) }) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                val a = active
                if (a != null) {
                    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
                    LaunchedEffect(a.id) { while (true) { now = System.currentTimeMillis(); delay(1000) } }
                    Card(
                        Modifier.fillMaxWidth().clickable { openWorkout(a.id) },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    ) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Treino em andamento", style = MaterialTheme.typography.labelLarge)
                                Text(a.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(fmtClock((now - a.startTime) / 1000), style = MaterialTheme.typography.bodyMedium)
                            }
                            Button(onClick = { openWorkout(a.id) }) { Text("Continuar") }
                        }
                    }
                } else {
                    Button(
                        onClick = { vm.startEmptyWorkout(openWorkout) },
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(vertical = 14.dp),
                    ) {
                        Icon(Icons.Default.Add, null)
                        Spacer(Modifier.size(8.dp))
                        Text("Começar treino vazio")
                    }
                }
            }
            item { com.hiago.forja.ui.calendar.GoalCard(vm, openCalendar) }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SectionTitle("Rotinas", Modifier.weight(1f))
                    TextButton(onClick = { vm.createRoutine(openRoutine) }) {
                        Icon(Icons.Default.Add, null)
                        Spacer(Modifier.size(4.dp))
                        Text("Nova rotina")
                    }
                }
            }
            if (routines.isEmpty()) item {
                Text(
                    "Crie rotinas (ex.: Treino A, Peito e Tríceps) para começar um treino já com os exercícios prontos. " +
                        "Você também pode salvar qualquer treino do histórico como rotina.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(routines, key = { it.id }) { r ->
                Card(
                    Modifier.fillMaxWidth().clickable { openRoutine(r.id) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                ) {
                    Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(r.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            if (r.notes.isNotBlank()) Text(r.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                        }
                        FilledTonalButton(onClick = { vm.startFromRoutine(r, openWorkout) }, enabled = active == null) {
                            Icon(Icons.Default.PlayArrow, null)
                            Spacer(Modifier.size(4.dp))
                            Text("Iniciar")
                        }
                    }
                }
            }
        }
    }
}
