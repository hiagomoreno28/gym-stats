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
import com.hiago.forja.ui.components.ExercisePickerDialog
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
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
                    Row(Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(it.exerciseName, fontWeight = FontWeight.SemiBold)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { vm.setRoutineTargetSets(it.item, it.item.targetSets - 1) }) { Icon(Icons.Default.Remove, "Menos séries") }
                                Text("${it.item.targetSets} séries")
                                IconButton(onClick = { vm.setRoutineTargetSets(it.item, it.item.targetSets + 1) }) { Icon(Icons.Default.Add, "Mais séries") }
                            }
                        }
                        IconButton(onClick = { vm.moveRoutineItem(r.id, index, -1) }, enabled = index > 0) { Icon(Icons.Default.KeyboardArrowUp, "Subir") }
                        IconButton(onClick = { vm.moveRoutineItem(r.id, index, 1) }, enabled = index < items.size - 1) { Icon(Icons.Default.KeyboardArrowDown, "Descer") }
                        IconButton(onClick = { vm.removeRoutineItem(r.id, it.item.id) }) { Icon(Icons.Default.Close, "Remover") }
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
                    "Ao iniciar a rotina, as cargas e repetições vêm preenchidas com o que você fez da última vez.",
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
    if (confirmDelete) ConfirmDialog(
        title = "Excluir rotina?",
        text = "Os treinos já feitos com ela continuam no histórico.",
        confirm = "Excluir",
        onDismiss = { confirmDelete = false },
        onConfirm = { vm.deleteRoutine(r, onBack) },
    )
}
