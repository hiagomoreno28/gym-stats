package com.hiago.forja.ui.workout

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.sp
import com.hiago.forja.ui.components.GradientButton
import com.hiago.forja.ui.theme.BordaCard
import com.hiago.forja.ui.theme.GradienteCard
import com.hiago.forja.ui.theme.GradienteForja
import com.hiago.forja.ui.theme.NumeroGrande
import com.hiago.forja.ui.theme.Rotulo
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
import androidx.compose.material.icons.filled.AutoAwesome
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
fun WorkoutHomeScreen(vm: MainViewModel, openWorkout: (Long) -> Unit, openRoutine: (Long) -> Unit, openCalendar: () -> Unit = {}, openGenerator: () -> Unit = {}) {
    val active by vm.activeWorkout.collectAsStateWithLifecycle()
    val routines by vm.routines.collectAsStateWithLifecycle()

    Scaffold { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                val hour = java.time.LocalTime.now().hour
                Column(Modifier.padding(top = 12.dp, bottom = 6.dp)) {
                    Text("FORJA", style = Rotulo.copy(letterSpacing = 3.sp), color = MaterialTheme.colorScheme.primary)
                    Text(
                        when (hour) { in 5..11 -> "Bom dia."; in 12..17 -> "Boa tarde."; else -> "Boa noite." },
                        style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text("Bora treinar.", style = MaterialTheme.typography.displaySmall)
                }
            }
            item {
                val a = active
                if (a != null) {
                    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
                    LaunchedEffect(a.id) { while (true) { now = System.currentTimeMillis(); delay(1000) } }
                    Column(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(GradienteCard)
                            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), RoundedCornerShape(22.dp))
                            .clickable { openWorkout(a.id) }
                            .padding(18.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(8.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
                            Spacer(Modifier.size(8.dp))
                            Text("EM ANDAMENTO", style = Rotulo, color = MaterialTheme.colorScheme.primary)
                        }
                        Spacer(Modifier.size(6.dp))
                        Text(a.title, style = MaterialTheme.typography.headlineSmall, maxLines = 1)
                        Text(
                            fmtClock((now - a.startTime) / 1000),
                            style = NumeroGrande.copy(fontSize = 56.sp, lineHeight = 58.sp),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.size(10.dp))
                        GradientButton("Continuar treino", { openWorkout(a.id) }, Modifier.fillMaxWidth(), Icons.Default.PlayArrow)
                    }
                } else {
                    GradientButton("Começar treino vazio", { vm.startEmptyWorkout(openWorkout) }, Modifier.fillMaxWidth(), Icons.Default.Add)
                }
            }
            item { com.hiago.forja.ui.calendar.GoalCard(vm, openCalendar) }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SectionTitle("Rotinas", Modifier.weight(1f))
                    TextButton(onClick = openGenerator) {
                        Icon(Icons.Default.AutoAwesome, null)
                        Spacer(Modifier.size(4.dp))
                        Text("Gerar")
                    }
                    TextButton(onClick = { vm.createRoutine(openRoutine) }) {
                        Icon(Icons.Default.Add, null)
                        Spacer(Modifier.size(4.dp))
                        Text("Nova")
                    }
                }
            }
            if (routines.isEmpty()) item {
                GradientButton("Gerar minhas rotinas", openGenerator, Modifier.fillMaxWidth().padding(bottom = 8.dp), Icons.Default.AutoAwesome)
                Text(
                    "Crie rotinas (ex.: Treino A, Peito e Tríceps) para começar um treino já com os exercícios prontos. " +
                        "Você também pode salvar qualquer treino do histórico como rotina.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(routines, key = { it.id }) { r ->
                Row(
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .border(BordaCard, RoundedCornerShape(18.dp))
                        .clickable { openRoutine(r.id) }
                        .height(IntrinsicSize.Min),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.width(4.dp).fillMaxHeight().background(GradienteForja))
                    Column(Modifier.weight(1f).padding(start = 14.dp, top = 14.dp, bottom = 14.dp)) {
                        Text(r.name, style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp), maxLines = 1)
                        if (r.notes.isNotBlank()) Text(r.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                    }
                    val enabled = active == null
                    Box(
                        Modifier.padding(12.dp).size(48.dp).clip(CircleShape)
                            .background(if (enabled) GradienteForja else SolidColor(MaterialTheme.colorScheme.surfaceVariant))
                            .clickable(enabled = enabled) { vm.startFromRoutine(r, openWorkout) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Default.PlayArrow, "Iniciar ${r.name}",
                            tint = if (enabled) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
