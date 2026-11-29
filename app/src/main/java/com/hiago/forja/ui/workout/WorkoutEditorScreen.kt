package com.hiago.forja.ui.workout

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hiago.forja.MainViewModel
import com.hiago.forja.data.SetWithExercise
import com.hiago.forja.data.Workout
import com.hiago.forja.fmtClock
import com.hiago.forja.fmtDate
import com.hiago.forja.fmtDuration
import com.hiago.forja.fmtKg
import com.hiago.forja.fmtTime
import com.hiago.forja.fmtVolume
import com.hiago.forja.ui.components.ConfirmDialog
import com.hiago.forja.ui.components.ExercisePickerDialog
import com.hiago.forja.ui.components.NumberField
import com.hiago.forja.ui.components.TextInputDialog
import com.hiago.forja.ui.theme.Verde
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkoutEditorScreen(
    vm: MainViewModel,
    workoutId: Long,
    onBack: () -> Unit,
    openWorkout: (Long) -> Unit,
    openRoutine: (Long) -> Unit,
) {
    val workout by remember(workoutId) { vm.dao.workout(workoutId) }.collectAsStateWithLifecycle(null)
    val sets by remember(workoutId) { vm.dao.setsForWorkout(workoutId) }.collectAsStateWithLifecycle(emptyList())
    val exercises by vm.exercises.collectAsStateWithLifecycle()
    val rest by vm.restRemaining.collectAsStateWithLifecycle()
    val restDefault by vm.restDefault.collectAsStateWithLifecycle()
    val activeWorkout by vm.activeWorkout.collectAsStateWithLifecycle()

    val w = workout ?: return
    val active = w.endTime == null

    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    if (active) LaunchedEffect(w.id) { while (true) { now = System.currentTimeMillis(); delay(1000) } }

    var menu by remember { mutableStateOf(false) }
    var picker by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var editingNotes by remember { mutableStateOf(false) }
    var confirmFinish by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val groups = sets.groupBy { it.set.exerciseOrder }.toSortedMap().values.toList()
    val doneSets = sets.filter { it.set.done }
    val volume = doneSets.filter { !it.set.isWarmup }.sumOf { it.set.weightKg * it.set.reps }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } },
                title = {
                    Column(Modifier.clickable { renaming = true }) {
                        Text(w.title, maxLines = 1, fontWeight = FontWeight.Bold)
                        Text(
                            if (active) fmtClock((now - w.startTime) / 1000)
                            else "${fmtDate(w.startTime)} · ${fmtTime(w.startTime)} · ${fmtDuration((w.endTime ?: w.startTime) - w.startTime)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    if (active) Button(onClick = { confirmFinish = true }, modifier = Modifier.padding(end = 4.dp)) { Text("Finalizar") }
                    IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Mais") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Renomear") }, onClick = { menu = false; renaming = true })
                        DropdownMenuItem(text = { Text("Anotações") }, onClick = { menu = false; editingNotes = true })
                        DropdownMenuItem(text = { Text("Salvar como rotina") }, onClick = { menu = false; vm.saveWorkoutAsRoutine(w, openRoutine) })
                        if (!active) DropdownMenuItem(
                            text = { Text("Repetir este treino") },
                            enabled = activeWorkout == null,
                            onClick = { menu = false; vm.repeatWorkout(w, openWorkout) },
                        )
                        DropdownMenuItem(
                            text = { Text(if (active) "Descartar treino" else "Excluir treino", color = MaterialTheme.colorScheme.error) },
                            onClick = { menu = false; confirmDelete = true },
                        )
                    }
                },
            )
        },
        bottomBar = {
            if (active) RestBar(
                remaining = rest, default = restDefault,
                onMinus = { vm.adjustRest(-15) }, onPlus = { vm.adjustRest(15) },
                onStart = { vm.startRest() }, onSkip = { vm.skipRest() },
            )
        },
    ) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad).imePadding(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Volume: ${fmtVolume(volume)}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Séries: ${doneSets.size}/${sets.size}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (w.notes.isNotBlank()) Text(
                    w.notes, Modifier.padding(4.dp).clickable { editingNotes = true },
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            items(groups, key = { it.first().set.exerciseOrder.toString() + "-" + it.first().set.exerciseId }) { group ->
                ExerciseBlock(vm, w, group, active, isFirst = group === groups.first(), isLast = group === groups.last())
            }
            item {
                OutlinedButton(onClick = { picker = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Add, null)
                    Spacer(Modifier.size(8.dp))
                    Text("Adicionar exercício")
                }
                if (active && sets.isNotEmpty()) Text(
                    "Ao finalizar, séries não marcadas como feitas são descartadas.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }

    if (picker) ExercisePickerDialog(
        exercises = exercises, multiSelect = true,
        onDismiss = { picker = false },
        onConfirm = { ids -> picker = false; vm.addExercisesToWorkout(w, ids) },
        onCreate = { name, g, cb -> vm.createExercise(name, g, cb) },
    )
    if (renaming) TextInputDialog("Nome do treino", w.title, "Nome", onDismiss = { renaming = false }) {
        renaming = false
        if (it.isNotBlank()) vm.updateWorkout(w.copy(title = it.trim()))
    }
    if (editingNotes) TextInputDialog("Anotações", w.notes, "Anotações", singleLine = false, onDismiss = { editingNotes = false }) {
        editingNotes = false
        vm.updateWorkout(w.copy(notes = it.trim()))
    }
    if (confirmFinish) {
        val pending = sets.size - doneSets.size
        ConfirmDialog(
            title = "Finalizar treino?",
            text = if (doneSets.isEmpty()) "Nenhuma série foi marcada como feita. O treino vai ficar vazio."
            else if (pending > 0) "$pending série(s) não marcadas serão descartadas." else "Bom treino! 💪",
            confirm = "Finalizar",
            onDismiss = { confirmFinish = false },
            onConfirm = { vm.finishWorkout(w, onBack) },
        )
    }
    if (confirmDelete) ConfirmDialog(
        title = if (active) "Descartar treino?" else "Excluir treino?",
        text = "Isso não pode ser desfeito.",
        confirm = if (active) "Descartar" else "Excluir",
        onDismiss = { confirmDelete = false },
        onConfirm = { vm.deleteWorkout(w.id, onBack) },
    )
}

@Composable
private fun ExerciseBlock(
    vm: MainViewModel,
    w: Workout,
    group: List<SetWithExercise>,
    active: Boolean,
    isFirst: Boolean,
    isLast: Boolean,
) {
    val first = group.first()
    val order = first.set.exerciseOrder
    var menu by remember { mutableStateOf(false) }
    var confirmRemove by remember { mutableStateOf(false) }

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Column(Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    first.exerciseName, Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                )
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Opções") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        if (!isFirst) DropdownMenuItem(text = { Text("Mover para cima") }, onClick = { menu = false; vm.moveExercise(w.id, order, -1) })
                        if (!isLast) DropdownMenuItem(text = { Text("Mover para baixo") }, onClick = { menu = false; vm.moveExercise(w.id, order, 1) })
                        DropdownMenuItem(
                            text = { Text("Remover exercício", color = MaterialTheme.colorScheme.error) },
                            onClick = { menu = false; confirmRemove = true },
                        )
                    }
                }
            }
            Row(Modifier.padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                HeaderCell("SÉRIE", Modifier.width(48.dp))
                HeaderCell("KG", Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                HeaderCell("REPS", Modifier.weight(1f))
                HeaderCell("✓", Modifier.width(48.dp))
                Spacer(Modifier.width(36.dp))
            }
            var n = 0
            group.forEach { s ->
                val label = if (s.set.isWarmup) "A" else (++n).toString()
                key(s.set.id) { SetRow(vm, s, label, active) }
            }
            TextButton(onClick = { vm.addSet(w, first.set.exerciseId, order) }) {
                Icon(Icons.Default.Add, null)
                Spacer(Modifier.size(4.dp))
                Text("Adicionar série")
            }
        }
    }
    if (confirmRemove) ConfirmDialog(
        title = "Remover ${first.exerciseName}?",
        text = "Todas as séries deste exercício neste treino serão apagadas.",
        confirm = "Remover",
        onDismiss = { confirmRemove = false },
        onConfirm = { vm.removeExercise(w.id, order) },
    )
}

@Composable
private fun HeaderCell(text: String, modifier: Modifier) {
    Text(
        text, modifier, textAlign = TextAlign.Center,
        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun SetRow(vm: MainViewModel, s: SetWithExercise, label: String, active: Boolean) {
    val set = s.set
    val doneBg = if (set.done) Verde.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceContainerHigh
    Row(
        Modifier.fillMaxWidth().background(doneBg, RoundedCornerShape(8.dp)).padding(vertical = 3.dp, horizontal = 0.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.width(48.dp).clickable { vm.setWarmup(set.id, !set.isWarmup) }.padding(vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                label, fontWeight = FontWeight.Bold,
                color = if (set.isWarmup) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface,
            )
        }
        NumberField(
            initial = if (set.weightKg == 0.0) "" else fmtKg(set.weightKg),
            onChange = { vm.setWeight(set.id, it.toDoubleOrNull() ?: 0.0) },
            decimal = true, modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        NumberField(
            initial = if (set.reps == 0) "" else set.reps.toString(),
            onChange = { vm.setReps(set.id, it.toIntOrNull() ?: 0) },
            decimal = false, modifier = Modifier.weight(1f),
        )
        IconButton(onClick = { vm.toggleDone(set, active) }, modifier = Modifier.width(48.dp)) {
            Box(
                Modifier.size(30.dp).background(
                    if (set.done) Verde else MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp),
                ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Default.Check, "Feita", Modifier.size(20.dp),
                    tint = if (set.done) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        IconButton(onClick = { vm.deleteSet(set.id) }, modifier = Modifier.width(36.dp)) {
            Icon(Icons.Default.Close, "Apagar série", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun RestBar(
    remaining: Int?,
    default: Int,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    onStart: () -> Unit,
    onSkip: () -> Unit,
) {
    Surface(color = if (remaining != null) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer) {
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(if (remaining != null) "Descanso" else "Descanso padrão", style = MaterialTheme.typography.labelMedium)
                Text(
                    fmtClock((remaining ?: default).toLong()),
                    style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                )
            }
            TextButton(onClick = onMinus) { Text("-15s") }
            TextButton(onClick = onPlus) { Text("+15s") }
            if (remaining != null) Button(onClick = onSkip) { Text("Pular") }
            else OutlinedButton(onClick = onStart) { Text("Iniciar") }
        }
    }
}
