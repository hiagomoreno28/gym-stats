@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.hiago.forja.ui.trainer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FiberNew
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hiago.forja.MainViewModel
import com.hiago.forja.trainer.Progression
import com.hiago.forja.trainer.TrainerStore
import com.hiago.forja.ui.components.ConfirmDialog
import com.hiago.forja.ui.components.GradientButton
import com.hiago.forja.ui.components.SectionTitle
import com.hiago.forja.ui.demo.ExerciseThumb
import com.hiago.forja.ui.theme.BordaCard
import com.hiago.forja.ui.theme.GradienteCard
import com.hiago.forja.ui.theme.GradienteForja
import com.hiago.forja.ui.theme.NumeroGrande
import com.hiago.forja.ui.theme.Rotulo
import com.hiago.forja.ui.theme.Verde
import com.hiago.forja.weekStart
import java.time.LocalDate
import java.time.ZoneId

private const val WEEK_MS = 7L * 24 * 3600 * 1000

/** Faixa recomendada de séries por semana para cada grupo. */
private fun idealRange(group: String): IntRange = when (group) {
    "Abdômen" -> 6..12
    "Bíceps", "Tríceps" -> 6..14
    "Cardio", "Outros" -> 0..0
    else -> 10..20
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TrainerScreen(vm: MainViewModel, openGenerator: () -> Unit, openWorkout: (Long) -> Unit, openExercise: (Long) -> Unit) {
    val plan by vm.trainerPlan.collectAsStateWithLifecycle()
    val days by vm.workoutDays.collectAsStateWithLifecycle()
    val routinesAll by vm.routines.collectAsStateWithLifecycle()
    val active by vm.activeWorkout.collectAsStateWithLifecycle()
    val points by vm.setPoints.collectAsStateWithLifecycle()
    val overview by produceState<MainViewModel.TrainerOverview?>(null, plan, days, routinesAll) {
        value = plan?.let { vm.trainerOverview(it) }
    }
    var confirmEnd by remember { mutableStateOf(false) }

    Scaffold { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Column(Modifier.padding(top = 12.dp, bottom = 6.dp)) {
                    Text("FORJA TRAINER", style = Rotulo.copy(letterSpacing = 3.sp), color = MaterialTheme.colorScheme.primary)
                    Text("Seu treinador.", style = MaterialTheme.typography.displaySmall)
                }
            }
            val p = plan
            if (p == null) {
                item { EmptyPlan(openGenerator) }
                return@LazyColumn
            }
            val o = overview
            item { PlanCard(p, o) }
            if (o != null && o.routines.isEmpty()) {
                item {
                    Text(
                        "As rotinas deste plano foram apagadas. Monte um plano novo.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.size(8.dp))
                    GradientButton("Montar plano novo", openGenerator, Modifier.fillMaxWidth(), Icons.Default.AutoAwesome)
                }
                return@LazyColumn
            }
            if (o != null) {
                item {
                    SectionTitle("Esta semana")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        o.routines.forEach { r ->
                            val done = r.id in o.doneThisWeek
                            val isNext = r.id == o.next?.id
                            Row(
                                Modifier.clip(RoundedCornerShape(12.dp))
                                    .background(if (done) Verde.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceContainer)
                                    .border(1.dp, if (isNext) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (done) {
                                    Icon(Icons.Default.Check, null, Modifier.size(16.dp), tint = Verde)
                                    Spacer(Modifier.size(4.dp))
                                }
                                Text(r.name, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                            }
                        }
                    }
                }
                o.next?.let { next ->
                    item {
                        SectionTitle("Próximo treino")
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(GradienteCard)
                                .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), RoundedCornerShape(22.dp))
                                .padding(18.dp),
                        ) {
                            Text(next.name, style = MaterialTheme.typography.headlineSmall)
                            if (next.notes.isNotBlank()) Text(next.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.size(4.dp))
                            Text(
                                "${o.nextExercises.size} exercícios · ${o.nextExercises.sumOf { it.sets }} séries",
                                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.size(12.dp))
                            val a = active
                            if (a != null) GradientButton("Continuar treino aberto", { openWorkout(a.id) }, Modifier.fillMaxWidth(), Icons.Default.PlayArrow)
                            else GradientButton(
                                "Começar com cargas sugeridas",
                                {
                                    val w = o.nextExercises.associate { it.exerciseId to it.suggestion.weightKg }
                                    vm.startWithSuggestions(next, w, openWorkout)
                                },
                                Modifier.fillMaxWidth(), Icons.Default.PlayArrow,
                            )
                        }
                    }
                    item {
                        SectionTitle("Cargas sugeridas")
                        Text(
                            "Progressão dupla: suba as repetições até o topo da faixa em todas as séries, depois suba a carga.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    items(o.nextExercises, key = { "s-${it.exerciseId}" }) { e -> SuggestionRow(e) { openExercise(e.exerciseId) } }
                }
                item {
                    SectionTitle("Volume semanal")
                    Text(
                        "Séries por semana que o plano dá para cada músculo, e quantas você já fez nesta semana. " +
                            "A faixa clara é o recomendado para crescer.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.size(8.dp))
                    val ws = weekStart(LocalDate.now()).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    val doneWeek = points.filter { it.startTime >= ws && !it.isWarmup }.groupingBy { it.muscleGroup }.eachCount()
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer), border = BordaCard) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            o.plannedSets.entries.filter { it.key != "Cardio" && it.key != "Outros" }
                                .sortedByDescending { it.value }
                                .forEach { (g, planned) -> VolumeRow(g, planned, doneWeek[g] ?: 0) }
                        }
                    }
                }
            }
            item {
                Spacer(Modifier.size(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = openGenerator, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.AutoAwesome, null, Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Refazer plano")
                    }
                    TextButton(onClick = { confirmEnd = true }, modifier = Modifier.weight(1f)) { Text("Encerrar plano") }
                }
            }
        }
    }

    if (confirmEnd) ConfirmDialog(
        title = "Encerrar plano?",
        text = "As rotinas continuam salvas na tela Treino. Só o acompanhamento do Trainer é encerrado.",
        confirm = "Encerrar",
        onDismiss = { confirmEnd = false },
        onConfirm = { confirmEnd = false; vm.endPlan() },
    )
}

@Composable
private fun EmptyPlan(openGenerator: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(GradienteCard)
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), RoundedCornerShape(22.dp))
            .padding(18.dp),
    ) {
        Text("Monte seu plano", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.size(6.dp))
        listOf(
            "Divisão e rotinas montadas para o seu objetivo, dias e equipamento",
            "Usa os exercícios que você já faz",
            "Diz qual é o próximo treino e qual carga usar em cada exercício",
            "Acompanha o volume semanal de cada músculo",
        ).forEach {
            Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
                Icon(Icons.Default.Check, null, Modifier.size(18.dp).padding(top = 2.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.size(8.dp))
                Text(it, style = MaterialTheme.typography.bodyMedium)
            }
        }
        Spacer(Modifier.size(14.dp))
        GradientButton("Montar meu plano", openGenerator, Modifier.fillMaxWidth(), Icons.Default.AutoAwesome)
    }
}

@Composable
private fun PlanCard(p: TrainerStore.Plan, o: MainViewModel.TrainerOverview?) {
    val week = (((System.currentTimeMillis() - p.startedAt) / WEEK_MS) + 1).toInt()
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer), border = BordaCard) {
        Column(Modifier.padding(16.dp)) {
            Text("PLANO ATIVO", style = Rotulo, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(p.split, style = MaterialTheme.typography.headlineSmall)
            Text("${p.goal} · ${p.days}x por semana", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.size(12.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text("${week.coerceAtMost(p.weeks)}", style = NumeroGrande.copy(fontSize = 40.sp, lineHeight = 42.sp), color = MaterialTheme.colorScheme.primary)
                Text("/${p.weeks} semanas", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 2.dp, bottom = 4.dp))
                Spacer(Modifier.weight(1f))
                if (o != null) Column(horizontalAlignment = Alignment.End) {
                    Text("${o.workoutsDone}", style = NumeroGrande.copy(fontSize = 28.sp, lineHeight = 30.sp))
                    Text("TREINOS NO PLANO", style = Rotulo.copy(fontSize = 9.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.size(8.dp))
            Box(Modifier.fillMaxWidth().height(8.dp).background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)) {
                val frac = (week.toFloat() / p.weeks).coerceIn(0.02f, 1f)
                Box(Modifier.fillMaxWidth(frac).height(8.dp).background(GradienteForja, CircleShape))
            }
            val tip = when {
                week > p.weeks -> "Plano concluído! Refaça o plano para variar os exercícios e continuar evoluindo."
                week % 4 == 0 -> "Semana de descarga: faça uma série a menos em cada exercício e não vá até a falha."
                week == 1 -> "Semana 1: aprenda os exercícios e anote as cargas. A partir da próxima, o Trainer sugere a progressão."
                else -> null
            }
            if (tip != null) Text(tip, Modifier.padding(top = 10.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun SuggestionRow(e: MainViewModel.PlanExercise, onClick: () -> Unit) {
    val s = e.suggestion
    val (icon, color) = when (s.kind) {
        Progression.Kind.UP -> Icons.Default.ArrowUpward to Verde
        Progression.Kind.MORE_REPS -> Icons.Default.Add to MaterialTheme.colorScheme.primary
        Progression.Kind.HOLD -> Icons.Default.Remove to MaterialTheme.colorScheme.onSurfaceVariant
        Progression.Kind.DOWN -> Icons.Default.ArrowDownward to Color(0xFFFF6B6B)
        Progression.Kind.NEW -> Icons.Default.FiberNew to Color(0xFF6FA8FF)
    }
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer), border = BordaCard,
    ) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            ExerciseThumb(e.name, e.group, 44.dp)
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                Text(e.name, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                Text(
                    "${e.sets} × ${e.range.ifBlank { "livre" }}  ·  última: ${s.last}",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                )
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                    Icon(icon, null, Modifier.size(16.dp), tint = color)
                    Spacer(Modifier.size(4.dp))
                    Text(s.text, style = MaterialTheme.typography.bodyMedium, color = color)
                }
            }
        }
    }
}

@Composable
private fun VolumeRow(group: String, planned: Int, done: Int) {
    val ideal = idealRange(group)
    val max = maxOf(planned, done, ideal.last + 4).toFloat()
    val status = when {
        planned < ideal.first -> "abaixo" to Color(0xFFFFB347)
        planned > ideal.last -> "acima" to Color(0xFFFF6B6B)
        else -> "ideal" to Verde
    }
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(group, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            Text("$done/$planned séries", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.size(8.dp))
            Text(status.first.uppercase(), style = Rotulo.copy(fontSize = 9.sp), color = status.second)
        }
        Spacer(Modifier.size(4.dp))
        Box(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)) {
            // faixa recomendada
            Row(Modifier.fillMaxWidth()) {
                if (ideal.first > 0) Spacer(Modifier.weight(ideal.first / max))
                Box(Modifier.weight((ideal.last - ideal.first).coerceAtLeast(1) / max).height(10.dp).background(Color(0x33FFFFFF)))
                Spacer(Modifier.weight(((max - ideal.last).coerceAtLeast(0.01f)) / max))
            }
            Box(Modifier.fillMaxWidth((planned / max).coerceIn(0f, 1f)).height(10.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)))
            if (done > 0) Box(Modifier.fillMaxWidth((done / max).coerceIn(0f, 1f)).height(10.dp).clip(CircleShape).background(GradienteForja))
        }
    }
}
