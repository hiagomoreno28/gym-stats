package com.hiago.forja.ui.exercises

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MergeType
import androidx.compose.material.icons.automirrored.outlined.TrendingFlat
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hiago.forja.MainViewModel
import com.hiago.forja.fmtDay
import com.hiago.forja.fmtKg
import com.hiago.forja.fmtShort
import com.hiago.forja.fmtVolume
import com.hiago.forja.stats.Progress
import com.hiago.forja.toLocalDate
import com.hiago.forja.ui.components.BackHeader
import com.hiago.forja.ui.components.Chevron
import com.hiago.forja.ui.components.ChipRow
import com.hiago.forja.ui.components.ConfirmDialog
import com.hiago.forja.ui.components.ExerciseFormDialog
import com.hiago.forja.ui.components.ExercisePickerDialog
import com.hiago.forja.ui.components.ExerciseRow
import com.hiago.forja.ui.components.ForjaCard
import com.hiago.forja.ui.components.ForjaSheet
import com.hiago.forja.ui.components.GroupChips
import com.hiago.forja.ui.components.Hint
import com.hiago.forja.ui.components.LineChart
import com.hiago.forja.ui.components.ListCardItem
import com.hiago.forja.ui.components.NoticeCard
import com.hiago.forja.ui.components.OptionRow
import com.hiago.forja.ui.components.PeriodPicker
import com.hiago.forja.ui.components.RowDivider
import com.hiago.forja.ui.components.SearchField
import com.hiago.forja.ui.components.SectionTitle
import com.hiago.forja.ui.components.StatTile
import com.hiago.forja.ui.components.TabHeader
import com.hiago.forja.ui.components.TextRow
import com.hiago.forja.ui.demo.ExerciseDemo
import com.hiago.forja.ui.theme.Laranja

@Composable
fun ExercisesScreen(vm: MainViewModel, openExercise: (Long) -> Unit) {
    val exercises by vm.exercises.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    var group by remember { mutableStateOf<String?>(null) }
    var creating by remember { mutableStateOf(false) }
    val filtered = exercises.filter {
        (group == null || it.muscleGroup == group) && it.name.contains(query.trim(), ignoreCase = true)
    }

    Scaffold(
        topBar = {
            TabHeader("Exercícios", "Toque para ver o movimento e sua evolução") {
                IconButton(onClick = { creating = true }) { Icon(Icons.Default.Add, "Novo exercício", tint = Laranja) }
            }
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).padding(horizontal = 16.dp)) {
            SearchField(query, { query = it })
            Spacer(Modifier.size(10.dp))
            GroupChips(group, { group = it })
            Spacer(Modifier.size(10.dp))
            LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                itemsIndexed(filtered, key = { _, e -> e.id }) { i, e ->
                    ListCardItem(i == 0, i == filtered.lastIndex) {
                        ExerciseRow(e.name, e.muscleGroup, e.muscleGroup, onClick = { openExercise(e.id) }) { Chevron() }
                    }
                }
                if (filtered.isEmpty()) item { Hint("Nenhum exercício encontrado. Toque em + para criar.", Modifier.padding(top = 16.dp)) }
            }
        }
    }
    if (creating) ExerciseFormDialog(
        title = "Novo exercício", initialName = query.trim(), initialGroup = group ?: "Outros",
        onDismiss = { creating = false },
        onSave = { name, g -> creating = false; vm.createExercise(name, g) },
    )
}

@Composable
fun ExerciseDetailScreen(vm: MainViewModel, exerciseId: Long, onBack: () -> Unit, openWorkout: (Long) -> Unit) {
    val exercise by remember(exerciseId) { vm.dao.exercise(exerciseId) }.collectAsStateWithLifecycle(null)
    val points by remember(exerciseId) { vm.dao.setPointsForExercise(exerciseId) }.collectAsStateWithLifecycle(emptyList())
    val exercises by vm.exercises.collectAsStateWithLifecycle()
    val e = exercise ?: return

    var menu by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var merging by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val sessions = points.groupBy { it.workoutId }.values.sortedBy { it.first().startTime }
    val progress = remember(points) { Progress.sessions(points) }
    val bests = remember(points) { Progress.bests(points).firstOrNull() }
    val stall = remember(progress) { Progress.stall(e.id, e.name, progress, System.currentTimeMillis()) }
    var periodIdx by rememberSaveable { mutableIntStateOf(2) }
    var metric by rememberSaveable { mutableStateOf(Progress.Metric.ONE_RM) }
    val shown = remember(progress, periodIdx) {
        val days = chartPeriods[periodIdx].second
        if (days == null) progress else progress.filter { it.date >= System.currentTimeMillis() - days * Progress.DAY_MS }
    }

    Scaffold(
        topBar = {
            BackHeader(e.name, onBack, subtitle = e.muscleGroup) {
                IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Mais opções do exercício") }
            }
        },
    ) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
            item {
                ForjaCard(padding = PaddingValues(bottom = 10.dp)) {
                    ExerciseDemo(e.name, e.muscleGroup, Modifier.fillMaxWidth().height(290.dp))
                    Hint("Arraste para girar", Modifier.fillMaxWidth(), align = TextAlign.Center)
                }
                stall?.let { StallCard(it, Modifier.padding(top = 12.dp)) }
                Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatTile("Maior carga", bests?.let { "${fmtKg(it.bestKg)} kg" } ?: "–", Modifier.weight(1f).fillMaxHeight(), note = bests?.let { fmtDay(it.bestKgDate) }.orEmpty())
                        StatTile("1RM estimado", bests?.let { "${fmtKg(Math.round(it.best1rm * 10) / 10.0)} kg" } ?: "–", Modifier.weight(1f).fillMaxHeight(), note = bests?.let { fmtDay(it.best1rmDate) }.orEmpty())
                    }
                    Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatTile("Melhor série", bests?.bestSetText ?: "–", Modifier.weight(1f).fillMaxHeight(), note = bests?.let { fmtDay(it.bestSetDate) }.orEmpty())
                        StatTile("Treinos", sessions.size.toString(), Modifier.weight(1f).fillMaxHeight())
                    }
                }

                SectionTitle("Evolução") { PeriodPicker(chartPeriods.map { it.first }, periodIdx) { periodIdx = it } }
                ChipRow(Progress.Metric.entries.map { it.label }, metric.ordinal, { metric = Progress.Metric.entries[it] })
                ForjaCard(Modifier.padding(top = 10.dp)) {
                    LineChart(
                        values = shown.map { with(Progress) { it.value(metric) } },
                        startLabel = shown.firstOrNull()?.let { fmtShort(it.date.toLocalDate()) } ?: "",
                        endLabel = shown.lastOrNull()?.let { fmtShort(it.date.toLocalDate()) } ?: "",
                        valueLabel = { if (metric == Progress.Metric.VOLUME) fmtVolume(it) else "${fmtKg(Math.round(it * 10) / 10.0)} kg" },
                    )
                    if (shown.size >= 2) {
                        val first = with(Progress) { shown.first().value(metric) }
                        val last = with(Progress) { shown.last().value(metric) }
                        val pct = if (first > 0) (last - first) / first * 100 else 0.0
                        Text(
                            when {
                                pct > 0.5 -> "Subiu ${"%.0f".format(pct)}% no período (${shown.size} treinos)."
                                pct < -0.5 -> "Caiu ${"%.0f".format(-pct)}% no período (${shown.size} treinos)."
                                else -> "Estável no período (${shown.size} treinos)."
                            },
                            Modifier.padding(top = 10.dp), style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                SectionTitle("Histórico")
                if (sessions.isEmpty()) Hint("Ainda sem séries registradas.")
            }
            val recent = sessions.reversed()
            itemsIndexed(recent, key = { _, s -> s.first().workoutId }) { i, s ->
                ListCardItem(i == 0, i == recent.lastIndex) {
                    TextRow(fmtDay(s.first().startTime), s.joinToString("   ") { "${fmtKg(it.weightKg)} × ${it.reps}" }, { openWorkout(s.first().workoutId) }) { Chevron() }
                }
            }
        }
    }

    if (menu) ForjaSheet(e.name, { menu = false }) {
        OptionRow(Icons.Outlined.Edit, "Editar nome e grupo", onClick = { menu = false; editing = true })
        RowDivider()
        OptionRow(Icons.AutoMirrored.Outlined.MergeType, "Juntar com outro exercício", "Passa todo o histórico para o outro", onClick = { menu = false; merging = true })
        RowDivider()
        OptionRow(Icons.Outlined.Delete, "Excluir exercício", danger = true, onClick = { menu = false; confirmDelete = true })
    }
    if (editing) ExerciseFormDialog(
        title = "Editar exercício", initialName = e.name, initialGroup = e.muscleGroup,
        onDismiss = { editing = false },
        onSave = { name, g -> editing = false; vm.updateExercise(e.copy(name = name, muscleGroup = g)) },
    )
    if (merging) ExercisePickerDialog(
        exercises = exercises.filter { it.id != e.id }, multiSelect = false,
        onDismiss = { merging = false },
        onConfirm = { ids ->
            merging = false
            val target = exercises.firstOrNull { it.id == ids.first() } ?: return@ExercisePickerDialog
            vm.mergeExercise(e, target, onBack)
        },
        onCreate = { name, g, cb -> vm.createExercise(name, g, cb) },
    )
    if (confirmDelete) ConfirmDialog(
        title = "Excluir ${e.name}?",
        text = "Todas as séries deste exercício em todos os treinos também serão apagadas (dá para desfazer logo em seguida). Se quiser manter o histórico, use \"Juntar com outro exercício\".",
        confirm = "Excluir",
        onDismiss = { confirmDelete = false },
        onConfirm = { vm.deleteExercise(e, onBack) },
    )
}

/** Períodos do gráfico de evolução: rótulo e dias (null = tudo). */
private val chartPeriods = listOf("3 meses" to 90L, "6 meses" to 180L, "1 ano" to 365L, "Tudo" to null)

/** Aviso de exercício estagnado, com a sugestão do que fazer. */
@Composable
fun StallCard(s: Progress.Stall, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    NoticeCard(
        Icons.AutoMirrored.Outlined.TrendingFlat,
        if (onClick != null) s.exerciseName else "Estagnado",
        "${s.sessionsSince} treinos e ${s.weeks} semanas sem passar do 1RM de ${fmtKg(Math.round(s.best1rm * 10) / 10.0)} kg (${fmtDay(s.sinceDate).lowercase()}).",
        modifier, onClick, note = s.tip,
    )
}
