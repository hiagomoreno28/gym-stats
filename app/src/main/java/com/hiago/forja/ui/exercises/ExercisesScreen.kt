package com.hiago.forja.ui.exercises

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.Color
import com.hiago.forja.fmtVolume
import com.hiago.forja.stats.Progress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.ui.text.style.TextAlign
import com.hiago.forja.ui.demo.ExerciseDemo
import com.hiago.forja.ui.demo.ExerciseThumb
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hiago.forja.MainViewModel
import com.hiago.forja.e1rm
import com.hiago.forja.fmtDate
import com.hiago.forja.fmtKg
import com.hiago.forja.fmtShort
import com.hiago.forja.toLocalDate
import com.hiago.forja.ui.components.ConfirmDialog
import com.hiago.forja.ui.components.ExerciseFormDialog
import com.hiago.forja.ui.components.ExercisePickerDialog
import com.hiago.forja.ui.components.GroupChips
import com.hiago.forja.ui.components.LineChart
import com.hiago.forja.ui.components.SectionTitle
import com.hiago.forja.ui.components.StatTile

@OptIn(ExperimentalMaterial3Api::class)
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
        topBar = { TopAppBar(title = { Text("Exercícios", style = MaterialTheme.typography.headlineMedium) }) },
        floatingActionButton = {
            FloatingActionButton(onClick = { creating = true }) { Icon(Icons.Default.Add, "Novo exercício") }
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).padding(horizontal = 16.dp)) {
            OutlinedTextField(
                value = query, onValueChange = { query = it }, singleLine = true,
                leadingIcon = { Icon(Icons.Default.Search, null) }, placeholder = { Text("Buscar exercício") },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.size(8.dp))
            GroupChips(group, { group = it })
            LazyColumn(contentPadding = PaddingValues(bottom = 88.dp)) {
                items(filtered, key = { it.id }) { e ->
                    Row(
                        Modifier.fillMaxWidth().clickable { openExercise(e.id) }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ExerciseThumb(e.name, e.muscleGroup, 52.dp)
                        Spacer(Modifier.size(12.dp))
                        Column {
                            Text(e.name, style = MaterialTheme.typography.bodyLarge)
                            Text(e.muscleGroup, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    HorizontalDivider()
                }
            }
        }
    }
    if (creating) ExerciseFormDialog(
        title = "Novo exercício", initialName = query.trim(), initialGroup = group ?: "Outros",
        onDismiss = { creating = false },
        onSave = { name, g -> creating = false; vm.createExercise(name, g) },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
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
            TopAppBar(
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } },
                title = {
                    Column {
                        Text(e.name, maxLines = 1, fontWeight = FontWeight.Bold)
                        Text(e.muscleGroup, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                actions = {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Mais") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Editar") }, onClick = { menu = false; editing = true })
                        DropdownMenuItem(text = { Text("Juntar com outro exercício") }, onClick = { menu = false; merging = true })
                        DropdownMenuItem(
                            text = { Text("Excluir", color = MaterialTheme.colorScheme.error) },
                            onClick = { menu = false; confirmDelete = true },
                        )
                    }
                },
            )
        },
    ) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(16.dp)) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer), border = com.hiago.forja.ui.theme.BordaCard) {
                    ExerciseDemo(e.name, e.muscleGroup, Modifier.fillMaxWidth().height(300.dp))
                    Text(
                        "Arraste para os lados para girar",
                        Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
                Spacer(Modifier.size(12.dp))
                stall?.let {
                    Spacer(Modifier.size(12.dp))
                    StallCard(it)
                }
                Spacer(Modifier.size(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("Maior carga", bests?.let { "${fmtKg(it.bestKg)} kg" } ?: "–", Modifier.weight(1f))
                    StatTile("1RM estimado", bests?.let { "${fmtKg(Math.round(it.best1rm * 10) / 10.0)} kg" } ?: "–", Modifier.weight(1f))
                }
                bests?.let { b ->
                    Row(Modifier.fillMaxWidth().padding(top = 2.dp)) {
                        Text("em ${fmtDate(b.bestKgDate)}", Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("em ${fmtDate(b.best1rmDate)}", Modifier.weight(1f).padding(start = 8.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.size(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("Melhor série", bests?.bestSetText ?: "–", Modifier.weight(1f))
                    StatTile("Treinos", sessions.size.toString(), Modifier.weight(1f))
                }
                bests?.let { b ->
                    Text(
                        "em ${fmtDate(b.bestSetDate)}", Modifier.padding(top = 2.dp),
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                SectionTitle("Evolução")
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Progress.Metric.entries.forEach { m ->
                        FilterChip(selected = metric == m, onClick = { metric = m }, label = { Text(m.label) })
                    }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    chartPeriods.forEachIndexed { i, (label, _) ->
                        FilterChip(selected = periodIdx == i, onClick = { periodIdx = i }, label = { Text(label) })
                    }
                }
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
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                SectionTitle("Histórico")
                if (sessions.isEmpty()) Text("Ainda sem séries registradas.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(sessions.reversed(), key = { it.first().workoutId }) { s ->
                Card(
                    Modifier.fillMaxWidth().padding(bottom = 8.dp).clickable { openWorkout(s.first().workoutId) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer), border = com.hiago.forja.ui.theme.BordaCard,
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text(fmtDate(s.first().startTime), fontWeight = FontWeight.SemiBold)
                        Text(
                            s.joinToString("   ") { "${fmtKg(it.weightKg)}×${it.reps}" },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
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
    Card(
        modifier.fillMaxWidth().let { if (onClick != null) it.clickable(onClick = onClick) else it },
        colors = CardDefaults.cardColors(containerColor = Color(0x26FFC23D)),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x66FFC23D)),
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(
                if (onClick != null) "${s.exerciseName}: estagnado" else "Estagnado",
                fontWeight = FontWeight.Bold, color = Color(0xFFFFC23D),
            )
            Text(
                "${s.sessionsSince} treinos e ${s.weeks} semanas sem passar do 1RM de ${fmtKg(Math.round(s.best1rm * 10) / 10.0)} kg (${fmtDate(s.sinceDate)}).",
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.size(4.dp))
            Text(s.tip, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
