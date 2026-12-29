package com.hiago.forja.ui.workout

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hiago.forja.MainViewModel
import com.hiago.forja.data.Workout
import com.hiago.forja.fmtClock
import com.hiago.forja.ui.calendar.GoalCard
import com.hiago.forja.ui.components.ForjaCard
import com.hiago.forja.ui.components.GradientButton
import com.hiago.forja.ui.components.Hint
import com.hiago.forja.ui.components.LinkButton
import com.hiago.forja.ui.components.SectionTitle
import com.hiago.forja.ui.components.SquareIconButton
import com.hiago.forja.ui.components.TabHeader
import com.hiago.forja.ui.theme.BordaDestaque
import com.hiago.forja.ui.theme.Laranja
import com.hiago.forja.ui.theme.LaranjaClaro
import com.hiago.forja.ui.theme.NumeroGrande
import com.hiago.forja.ui.theme.Rotulo
import java.time.LocalTime
import kotlinx.coroutines.delay

@Composable
fun WorkoutHomeScreen(vm: MainViewModel, openWorkout: (Long) -> Unit, openRoutine: (Long) -> Unit, openCalendar: () -> Unit = {}) {
    val active by vm.activeWorkout.collectAsStateWithLifecycle()
    val routines by vm.routines.collectAsStateWithLifecycle()
    val greeting = when (LocalTime.now().hour) { in 5..11 -> "Bom dia"; in 12..17 -> "Boa tarde"; else -> "Boa noite" }

    Scaffold(topBar = { TabHeader("Treino", "$greeting. Bora treinar.") }) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                val a = active
                if (a != null) ActiveWorkoutCard(vm, a) { openWorkout(a.id) }
                else GradientButton("Começar treino vazio", { vm.startEmptyWorkout(openWorkout) }, Modifier.fillMaxWidth(), Icons.Default.Add)
            }
            item { GoalCard(vm, openCalendar) }
            item {
                SectionTitle("Rotinas") { LinkButton("Nova rotina", { vm.createRoutine(openRoutine) }, icon = Icons.Default.Add) }
                if (routines.isEmpty()) Hint(
                    "Crie rotinas (ex.: Treino A, Peito e Tríceps) para começar um treino já com os exercícios prontos. " +
                        "Você também pode salvar qualquer treino do histórico como rotina, ou montar um plano completo na aba Trainer.",
                )
            }
            items(routines, key = { it.id }) { r ->
                ForjaCard(onClick = { openRoutine(r.id) }, padding = PaddingValues(start = 16.dp, end = 14.dp, top = 12.dp, bottom = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(r.name, style = MaterialTheme.typography.titleLarge.copy(fontSize = 21.sp, lineHeight = 25.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (r.notes.isNotBlank()) Text(
                                r.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2, overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        SquareIconButton(Icons.Default.PlayArrow, "Iniciar ${r.name}", { vm.startFromRoutine(r, openWorkout) }, enabled = active == null, accent = true)
                    }
                }
            }
        }
    }
}

/** Card do treino aberto: ocupa o lugar do botão "Começar treino vazio". */
@Composable
private fun ActiveWorkoutCard(vm: MainViewModel, workout: Workout, open: () -> Unit) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(workout.id) { while (true) { now = System.currentTimeMillis(); delay(1000) } }
    val sets by remember(workout.id) { vm.dao.setsForWorkout(workout.id) }.collectAsStateWithLifecycle(emptyList())
    val valid = sets.filter { !it.set.isWarmup }

    ForjaCard(onClick = open, border = BordaDestaque) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).background(Laranja, CircleShape))
            Spacer(Modifier.width(8.dp))
            Text("Em andamento", style = Rotulo, color = LaranjaClaro)
        }
        Row(Modifier.padding(top = 4.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(workout.title, style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Hint(if (valid.isEmpty()) "Nenhuma série ainda" else "${valid.count { it.set.done }} de ${valid.size} séries")
            }
            Text(fmtClock((now - workout.startTime) / 1000), style = NumeroGrande.copy(fontSize = 44.sp, lineHeight = 48.sp), color = Laranja)
        }
        GradientButton("Continuar treino", open, Modifier.fillMaxWidth(), Icons.Default.PlayArrow)
    }
}
