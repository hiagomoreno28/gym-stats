package com.hiago.forja.ui.workout

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.Button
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
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hiago.forja.MainViewModel
import com.hiago.forja.fmtDate
import com.hiago.forja.fmtDuration
import com.hiago.forja.fmtKg
import com.hiago.forja.fmtVolume
import com.hiago.forja.ui.components.SectionTitle
import com.hiago.forja.ui.demo.ExerciseThumb
import kotlin.math.abs

private val Gold = Color(0xFFFFC23D)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkoutSummaryScreen(vm: MainViewModel, workoutId: Long, onClose: () -> Unit, openExercise: (Long) -> Unit) {
    val report by produceState<MainViewModel.WorkoutReport?>(null, workoutId) { value = vm.buildReport(workoutId) }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = onClose) { Icon(Icons.Default.Close, "Fechar") } },
                title = { Text("Resumo do treino") },
            )
        },
    ) { pad ->
        val r = report ?: return@Scaffold
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(16.dp)) {
            item {
                Text(r.workout.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(fmtDate(r.workout.startTime), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.size(16.dp))

                // destaque de recordes
                Card(
                    Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = if (r.recordCount > 0) Gold.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.EmojiEvents, null, Modifier.size(40.dp), tint = if (r.recordCount > 0) Gold else MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.size(12.dp))
                        Column {
                            Text(
                                when (r.recordCount) {
                                    0 -> "Nenhum recorde hoje"
                                    1 -> "1 recorde novo!"
                                    else -> "${r.recordCount} recordes novos!"
                                },
                                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                            )
                            Text(
                                if (r.recordCount > 0) "Mandou bem. Os detalhes estão abaixo." else "Consistência também conta. Bom treino!",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                Spacer(Modifier.size(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Compare("Duração", fmtDuration(r.durationMs), r.prevDurationMs?.let { (r.durationMs - it).toDouble() }, { fmtDuration(it.toLong()) }, Modifier.weight(1f))
                    Compare("Volume", fmtVolume(r.volume), r.prevVolume?.let { r.volume - it }, { fmtVolume(it) }, Modifier.weight(1f))
                    Compare("Séries", r.sets.toString(), r.prevSets?.let { (r.sets - it).toDouble() }, { it.toInt().toString() }, Modifier.weight(1f))
                }
                r.previous?.let {
                    Text(
                        "Comparado com ${it.title} de ${fmtDate(it.startTime)}",
                        Modifier.padding(top = 6.dp),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                SectionTitle("Exercícios")
            }
            items(r.exercises, key = { it.exerciseId.toString() + it.name }) { e ->
                Card(
                    Modifier.fillMaxWidth().padding(bottom = 8.dp).clickable { openExercise(e.exerciseId) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ExerciseThumb(e.name, e.group, 44.dp)
                            Spacer(Modifier.size(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(e.name, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${e.sets} séries · melhor: ${e.bestSet}",
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (e.records.isNotEmpty()) Icon(Icons.Default.EmojiEvents, "Recorde", tint = Gold)
                        }
                        e.records.forEach { h ->
                            val v = fmtKg(Math.round(h.value * 10) / 10.0)
                            val p = fmtKg(Math.round(h.previous * 10) / 10.0)
                            Row(
                                Modifier.fillMaxWidth().padding(top = 6.dp)
                                    .background(Gold.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                Text(h.type.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "$v kg  (antes $p)",
                                    style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = Gold,
                                )
                            }
                        }
                    }
                }
            }
            item {
                Spacer(Modifier.size(8.dp))
                Button(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text("Concluir") }
            }
        }
    }
}

@Composable
private fun Compare(label: String, value: String, delta: Double?, fmt: (Double) -> String, modifier: Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Column(Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (delta != null) {
                val color = when {
                    delta > 0 -> Color(0xFF3DDC84)
                    delta < 0 -> Color(0xFFFF6B6B)
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (delta != 0.0) Icon(if (delta > 0) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward, null, Modifier.size(14.dp), tint = color)
                    Text(if (delta == 0.0) "igual" else fmt(abs(delta)), style = MaterialTheme.typography.bodySmall, color = color)
                }
            }
        }
    }
}

