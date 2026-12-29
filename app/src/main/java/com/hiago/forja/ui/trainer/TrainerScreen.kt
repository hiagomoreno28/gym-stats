package com.hiago.forja.ui.trainer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hiago.forja.MainViewModel
import com.hiago.forja.data.Routine
import com.hiago.forja.data.Workout
import com.hiago.forja.repo.PlanDay
import com.hiago.forja.repo.PlanExercise
import com.hiago.forja.repo.TrainerOverview
import com.hiago.forja.stats.Progress
import com.hiago.forja.stats.StatsCalc
import com.hiago.forja.trainer.Progression
import com.hiago.forja.trainer.TrainerStore
import com.hiago.forja.ui.components.Chevron
import com.hiago.forja.ui.components.ExerciseRow
import com.hiago.forja.ui.components.ForjaCard
import com.hiago.forja.ui.components.ForjaProgress
import com.hiago.forja.ui.components.ForjaSheet
import com.hiago.forja.ui.components.GradientButton
import com.hiago.forja.ui.components.Hint
import com.hiago.forja.ui.components.LinkButton
import com.hiago.forja.ui.components.ListCard
import com.hiago.forja.ui.components.OptionRow
import com.hiago.forja.ui.components.RowDivider
import com.hiago.forja.ui.components.SectionTitle
import com.hiago.forja.ui.components.SquareIconButton
import com.hiago.forja.ui.components.TabHeader
import com.hiago.forja.ui.components.TextRow
import com.hiago.forja.ui.exercises.StallCard
import com.hiago.forja.ui.theme.Azul
import com.hiago.forja.ui.theme.BordaDestaque
import com.hiago.forja.ui.theme.Campo
import com.hiago.forja.ui.theme.Laranja
import com.hiago.forja.ui.theme.LaranjaClaro
import com.hiago.forja.ui.theme.NumeroGrande
import com.hiago.forja.ui.theme.Ouro
import com.hiago.forja.ui.theme.Rotulo
import com.hiago.forja.ui.theme.Verde
import com.hiago.forja.ui.theme.Vermelho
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

@Composable
fun TrainerScreen(
    vm: MainViewModel,
    openGenerator: () -> Unit,
    openWorkout: (Long) -> Unit,
    openExercise: (Long) -> Unit,
    openRoutine: (Long) -> Unit = {},
    openSettings: () -> Unit = {},
    openScience: () -> Unit = {},
) {
    val plan by vm.trainerPlan.collectAsStateWithLifecycle()
    val days by vm.workoutDays.collectAsStateWithLifecycle()
    val routinesAll by vm.routines.collectAsStateWithLifecycle()
    val active by vm.activeWorkout.collectAsStateWithLifecycle()
    val weekStartMs = weekStart(LocalDate.now()).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val weekEx by remember(weekStartMs) { vm.exerciseStats(weekStartMs, Long.MAX_VALUE) }.collectAsStateWithLifecycle(emptyList())
    val stalls by produceState(emptyList<Progress.Stall>(), days) { value = vm.progressOverview().stalls }
    val overview by produceState<TrainerOverview?>(null, plan, days, routinesAll) {
        value = plan?.let { vm.trainerOverview(it) }
    }
    var reorder by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TabHeader("Trainer", plan?.let { "${it.split} · ${it.goal} · ${it.days}x por semana" } ?: "Um plano feito para você") {
                if (plan != null) IconButton(onClick = openSettings) { Icon(Icons.Default.Tune, "Configurações do programa") }
            }
        },
    ) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val p = plan
            if (p == null) {
                item { EmptyPlan(openGenerator) }
                item { ListCard { OptionRow(Icons.AutoMirrored.Outlined.MenuBook, "Como o Trainer decide", onClick = openScience) { Chevron() } } }
                return@LazyColumn
            }
            val o = overview ?: return@LazyColumn
            if (o.routines.isEmpty()) {
                item {
                    ForjaCard {
                        Text("As rotinas deste plano foram apagadas", style = MaterialTheme.typography.titleLarge)
                        Hint("Monte um plano novo para continuar com o Trainer.", Modifier.padding(top = 4.dp, bottom = 14.dp))
                        GradientButton("Montar plano novo", openGenerator, Modifier.fillMaxWidth())
                    }
                }
                return@LazyColumn
            }
            o.next?.let { next ->
                item { NextWorkoutCard(next, o, active, { openWorkout(it) }) { w -> vm.startWithSuggestions(next, w, openWorkout) } }
            }
            item { PlanCard(p, o) }
            if (o.next != null && o.nextExercises.isNotEmpty()) item {
                SectionTitle("Cargas sugeridas")
                ListCard {
                    o.nextExercises.forEachIndexed { i, e ->
                        if (i > 0) RowDivider()
                        SuggestionRow(e) { openExercise(e.exerciseId) }
                    }
                }
            }
            val planIds = o.days.flatMap { d -> d.items.map { it.exerciseId } }.toSet()
            val planStalls = stalls.filter { it.exerciseId in planIds }
            if (planStalls.isNotEmpty()) {
                item { SectionTitle("Estagnados") }
                items(planStalls.take(3), key = { "st-${it.exerciseId}" }) { st -> StallCard(st) { openExercise(st.exerciseId) } }
            }
            item {
                SectionTitle("Treinos do programa") {
                    if (o.routines.size > 1) LinkButton("Reordenar", { reorder = true }, icon = Icons.Default.SwapVert)
                }
                ListCard {
                    o.days.forEachIndexed { i, d ->
                        if (i > 0) RowDivider()
                        ProgramDayRow(d, isNext = d.routine.id == o.next?.id, done = d.routine.id in o.doneThisWeek) { openRoutine(d.routine.id) }
                    }
                }
            }
            item {
                SectionTitle("Volume semanal")
                Hint("Os traços marcam a faixa recomendada para crescer.", Modifier.padding(bottom = 10.dp))
                val doneWeek = StatsCalc.setsByMuscle(weekEx)
                ForjaCard {
                    o.plannedSets.entries.filter { it.key != "Cardio" && it.key != "Outros" }
                        .sortedByDescending { it.value }
                        .forEachIndexed { i, (g, planned) ->
                            if (i > 0) Box(Modifier.padding(vertical = 12.dp)) { RowDivider() }
                            VolumeRow(g, planned, doneWeek[g] ?: 0)
                        }
                }
            }
        }
    }

    if (reorder) overview?.let { o ->
        ReorderSheet(o.routines, onDismiss = { reorder = false }) { ids -> reorder = false; vm.reorderPlan(ids) }
    }
}

@Composable
private fun EmptyPlan(openGenerator: () -> Unit) {
    ForjaCard {
        Text("Monte seu plano", Modifier.padding(bottom = 6.dp), style = MaterialTheme.typography.headlineSmall)
        listOf(
            "Rotinas montadas para seu objetivo, dias e equipamento",
            "Usa os exercícios que você já faz",
            "Diz o próximo treino e a carga de cada exercício",
            "Acompanha o volume semanal de cada músculo",
        ).forEach {
            Row(Modifier.padding(vertical = 5.dp)) {
                Icon(Icons.Default.Check, null, Modifier.size(20.dp), tint = Laranja)
                Text(it, Modifier.padding(start = 10.dp), style = MaterialTheme.typography.bodyMedium)
            }
        }
        GradientButton("Montar meu plano", openGenerator, Modifier.fillMaxWidth().padding(top = 12.dp))
    }
}

/** Próximo treino do plano, com o único botão principal da tela. */
@Composable
private fun NextWorkoutCard(next: Routine, o: TrainerOverview, active: Workout?, resume: (Long) -> Unit, start: (Map<Long, Double>) -> Unit) {
    ForjaCard(border = BordaDestaque) {
        Text("Próximo treino", style = Rotulo, color = LaranjaClaro)
        Text(next.name, style = MaterialTheme.typography.headlineSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Hint(countLabel(o.nextExercises.map { it.sets }), Modifier.padding(bottom = 14.dp))
        if (active != null) GradientButton("Continuar treino aberto", { resume(active.id) }, Modifier.fillMaxWidth(), Icons.Default.PlayArrow)
        else GradientButton(
            "Começar com cargas sugeridas",
            { start(o.nextExercises.associate { it.exerciseId to it.suggestion.weightKg }) },
            Modifier.fillMaxWidth(), Icons.Default.PlayArrow,
        )
    }
}

private fun countLabel(setsPerExercise: List<Int>): String {
    val count = setsPerExercise.size
    val sets = setsPerExercise.sum()
    return "$count ${if (count == 1) "exercício" else "exercícios"} · $sets ${if (sets == 1) "série" else "séries"}"
}

@Composable
private fun PlanCard(p: TrainerStore.Plan, o: TrainerOverview) {
    val week = (((System.currentTimeMillis() - p.startedAt) / WEEK_MS) + 1).toInt()
    ForjaCard {
        Row {
            Column(Modifier.weight(1f)) {
                Text("Semana do plano", style = Rotulo, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row {
                    Text("${week.coerceAtMost(p.weeks)}", Modifier.alignByBaseline(), style = NumeroGrande.copy(fontSize = 28.sp, lineHeight = 32.sp))
                    Text(" de ${p.weeks}", Modifier.alignByBaseline(), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("Treinos no plano", style = Rotulo, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${o.workoutsDone}", style = NumeroGrande.copy(fontSize = 28.sp, lineHeight = 32.sp))
            }
        }
        ForjaProgress((week.toFloat() / p.weeks).coerceIn(0.02f, 1f), Modifier.padding(top = 8.dp))
        val tip = when {
            week > p.weeks -> "Plano concluído! Refaça o plano para variar os exercícios e continuar evoluindo."
            week % 4 == 0 -> "Semana de descarga: faça uma série a menos em cada exercício e não vá até a falha."
            week == 1 -> "Semana 1: aprenda os exercícios e anote as cargas. A partir da próxima, o Trainer sugere a progressão."
            else -> ""
        }
        Hint(tip, Modifier.padding(top = 10.dp))
    }
}

@Composable
private fun SuggestionRow(e: PlanExercise, onClick: () -> Unit) {
    val s = e.suggestion
    val (icon, color) = when (s.kind) {
        Progression.Kind.UP -> Icons.Default.ArrowUpward to Verde
        Progression.Kind.MORE_REPS -> Icons.Default.Add to LaranjaClaro
        Progression.Kind.HOLD -> Icons.Default.Remove to MaterialTheme.colorScheme.onSurfaceVariant
        Progression.Kind.DOWN -> Icons.Default.ArrowDownward to Vermelho
        Progression.Kind.NEW -> Icons.Outlined.AutoAwesome to Azul
    }
    ExerciseRow(e.name, e.group, "${e.sets} × ${e.range.ifBlank { "livre" }} · ${if (s.kind == Progression.Kind.NEW) "sem histórico" else "última: ${s.last}"}", onClick = onClick, extra = {
        Row(Modifier.padding(top = 2.dp)) {
            Icon(icon, null, Modifier.padding(top = 2.dp).size(15.dp), tint = color)
            Text(s.text, Modifier.padding(start = 4.dp), style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = color)
        }
    })
}

@Composable
private fun VolumeRow(group: String, planned: Int, done: Int) {
    val ideal = idealRange(group)
    val max = maxOf(planned, done, ideal.last + 4).toFloat()
    val (status, color) = when {
        planned < ideal.first -> "abaixo" to Ouro
        planned > ideal.last -> "acima" to Vermelho
        else -> "ideal" to Verde
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(group, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
        Hint("$done de $planned séries")
        Text(status, Modifier.padding(start = 10.dp).widthIn(min = 44.dp), style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = color, textAlign = TextAlign.End)
    }
    Canvas(Modifier.fillMaxWidth().padding(top = 8.dp).height(10.dp)) {
        val r = CornerRadius(4.dp.toPx())
        val bar = Size(size.width, 8.dp.toPx())
        val top = Offset(0f, 1.dp.toPx())
        drawRoundRect(Campo, top, bar, r)
        drawRoundRect(PlanoApagado, top, bar.copy(width = size.width * planned / max), r)
        if (done > 0) drawRoundRect(Laranja, top, bar.copy(width = size.width * done / max), r)
        for (mark in listOf(ideal.first, ideal.last)) {
            val x = size.width * mark / max
            drawLine(Color.White, Offset(x, 0f), Offset(x, size.height), 2.dp.toPx())
        }
    }
}

private val PlanoApagado = Color(0xFF6E3710)

@Composable
private fun ProgramDayRow(d: PlanDay, isNext: Boolean, done: Boolean, onClick: () -> Unit) {
    TextRow(d.routine.name, countLabel(d.items.map { it.sets }), onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (done) {
                Icon(Icons.Default.Check, null, Modifier.size(18.dp), tint = Verde)
                Text("feito", Modifier.padding(start = 4.dp, end = 8.dp), style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = Verde)
            } else if (isNext) {
                Text("próximo", Modifier.padding(end = 8.dp), style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = LaranjaClaro)
            }
            Chevron()
        }
    }
}

@Composable
private fun ReorderSheet(routines: List<Routine>, onDismiss: () -> Unit, onSave: (List<Long>) -> Unit) {
    val list = remember { mutableStateListOf<Routine>().apply { addAll(routines) } }
    ForjaSheet("Reordenar treinos", onDismiss, subtitle = "O Trainer segue esta ordem para escolher o próximo") {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            list.forEachIndexed { i, r ->
                if (i > 0) RowDivider()
                TextRow("${i + 1}. ${r.name}", "") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SquareIconButton(Icons.Default.ArrowUpward, "Subir ${r.name}", { list.add(i - 1, list.removeAt(i)) }, enabled = i > 0)
                        SquareIconButton(Icons.Default.ArrowDownward, "Descer ${r.name}", { list.add(i + 1, list.removeAt(i)) }, enabled = i < list.size - 1)
                    }
                }
            }
        }
        GradientButton("Salvar ordem", { onSave(list.map { it.id }) }, Modifier.fillMaxWidth().padding(top = 12.dp))
    }
}
