package com.hiago.forja.ui.routines

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.hiago.forja.ui.components.ConfirmDialog
import com.hiago.forja.data.RoutineExerciseWithName
import com.hiago.forja.ui.components.ExercisePickerDialog
import com.hiago.forja.ui.components.ReplaceExerciseDialog
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoutineEditorScreen(vm: MainViewModel, routineId: Long, onBack: () -> Unit) {
    val routine by remember(routineId) { vm.dao.routine(routineId) }.collectAsStateWithLifecycle(null)
    val items by remember(routineId) { vm.dao.routineItems(routineId) }.collectAsStateWithLifecycle(emptyList())
    val exercises by vm.exercises.collectAsStateWithLifecycle()
    val r = routine ?: return

    var name by remember(r.id) { mutableStateOf(r.name) }
    var notes by remember(r.id) { mutableStateOf(r.notes) }
    var picker by remember { mutableStateOf(false) }
    var replacing by remember { mutableStateOf<RoutineExerciseWithName?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    // salva automaticamente meio segundo depois de parar de digitar
    LaunchedEffect(name, notes) {
        delay(500)
        if (name.isNotBlank() && (name != r.name || notes != r.notes)) vm.updateRoutine(r.copy(name = name.trim(), notes = notes.trim()))
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } },
                title = { Text("Editar rotina") },
                actions = { IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Default.Delete, "Excluir rotina") } },
            )
        },
    ) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                OutlinedTextField(name, { name = it }, label = { Text("Nome") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.size(8.dp))
                OutlinedTextField(notes, { notes = it }, label = { Text("Anotações") }, modifier = Modifier.fillMaxWidth())
            }
            itemsIndexed(items, key = { _, it -> it.item.id }) { index, it ->
                val item = it.item
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer), border = com.hiago.forja.ui.theme.BordaCard) {
                    Column(Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(it.exerciseName, Modifier.weight(1f), fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                            IconButton(onClick = { vm.moveRoutineItem(r.id, index, -1) }, enabled = index > 0) { Icon(Icons.Default.KeyboardArrowUp, "Subir") }
                            IconButton(onClick = { vm.moveRoutineItem(r.id, index, 1) }, enabled = index < items.size - 1) { Icon(Icons.Default.KeyboardArrowDown, "Descer") }
                            IconButton(onClick = { vm.removeRoutineItem(r.id, item.id) }) { Icon(Icons.Default.Close, "Remover") }
                        }
                        SetsLine(
                            label = "Aquecimento", badge = "W", count = item.warmupSets, range = item.warmupRange, rangeHint = "6-8",
                            onCount = { c -> vm.updateRoutineItem(item.copy(warmupSets = c)) },
                            onRange = { v -> vm.updateRoutineItem(item.copy(warmupRange = v)) },
                            min = 0, key = "w${item.id}",
                        )
                        SetsLine(
                            label = "Séries", badge = "1", count = item.targetSets, range = item.repRange, rangeHint = "8-12",
                            onCount = { c -> vm.updateRoutineItem(item.copy(targetSets = c)) },
                            onRange = { v -> vm.updateRoutineItem(item.copy(repRange = v)) },
                            min = 1, key = "s${item.id}",
                        )
                        TextButton(onClick = { replacing = it }) {
                            Icon(Icons.Default.SwapHoriz, null, Modifier.size(20.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("Substituir exercício")
                        }
                    }
                }
            }
            item {
                OutlinedButton(onClick = { picker = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Add, null)
                    Spacer(Modifier.size(8.dp))
                    Text("Adicionar exercícios")
                }
                Text(
                    "Ao iniciar a rotina, as cargas vêm preenchidas com o que você fez da última vez. A faixa de reps (ex.: 8-12) aparece como meta no campo de reps.",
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
        onConfirm = { ids -> picker = false; vm.addRoutineItems(r.id, ids) },
        onCreate = { n, g, cb -> vm.createExercise(n, g, cb) },
    )
    replacing?.let { old ->
        ReplaceExerciseDialog(
            exercises = exercises, currentId = old.item.exerciseId,
            onDismiss = { replacing = null },
            onPick = { id -> replacing = null; vm.replaceRoutineItem(r.id, old.item.id, id, old.exerciseName) },
            onCreate = { n, g, cb -> vm.createExercise(n, g, cb) },
        )
    }
    if (confirmDelete) ConfirmDialog(
        title = "Excluir rotina?",
        text = "Os treinos já feitos com ela continuam no histórico.",
        confirm = "Excluir",
        onDismiss = { confirmDelete = false },
        onConfirm = { vm.deleteRoutine(r, onBack) },
    )
}

@Composable
private fun SetsLine(
    label: String,
    badge: String,
    count: Int,
    range: String,
    rangeHint: String,
    onCount: (Int) -> Unit,
    onRange: (String) -> Unit,
    min: Int,
    key: String,
) {
    var text by remember(key) { mutableStateOf(range) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            badge, Modifier.size(24.dp), fontWeight = FontWeight.Bold,
            color = if (badge == "W") androidx.compose.ui.graphics.Color(0xFFFFB020) else MaterialTheme.colorScheme.onSurface,
        )
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        IconButton(onClick = { onCount(count - 1) }, enabled = count > min) { Icon(Icons.Default.Remove, "Menos") }
        Text("$count", fontWeight = FontWeight.SemiBold)
        IconButton(onClick = { onCount(count + 1) }) { Icon(Icons.Default.Add, "Mais") }
        OutlinedTextField(
            value = text,
            onValueChange = { v -> if (v.matches(Regex("[0-9\\- ]{0,7}"))) { text = v; onRange(v.trim()) } },
            placeholder = { Text(rangeHint) },
            label = { Text("reps") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            modifier = Modifier.width(96.dp),
        )
    }
}
