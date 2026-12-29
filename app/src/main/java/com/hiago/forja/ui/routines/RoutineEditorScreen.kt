package com.hiago.forja.ui.routines

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hiago.forja.MainViewModel
import com.hiago.forja.data.RoutineExerciseWithName
import com.hiago.forja.ui.components.BackHeader
import com.hiago.forja.ui.components.ConfirmDialog
import com.hiago.forja.ui.components.ExercisePickerDialog
import com.hiago.forja.ui.components.ForjaCard
import com.hiago.forja.ui.components.ForjaField
import com.hiago.forja.ui.components.ForjaSheet
import com.hiago.forja.ui.components.Hint
import com.hiago.forja.ui.components.OptionRow
import com.hiago.forja.ui.components.ReplaceExerciseDialog
import com.hiago.forja.ui.components.RowDivider
import com.hiago.forja.ui.components.SecondaryButton
import com.hiago.forja.ui.components.SectionTitle
import com.hiago.forja.ui.components.Stepper
import com.hiago.forja.ui.components.telaEstreita
import com.hiago.forja.ui.demo.ExerciseThumb
import com.hiago.forja.ui.theme.BordaCard
import com.hiago.forja.ui.theme.BordaDestaque
import com.hiago.forja.ui.theme.Campo
import com.hiago.forja.ui.theme.CantoCampo
import com.hiago.forja.ui.theme.Laranja
import com.hiago.forja.ui.theme.Ouro
import kotlinx.coroutines.delay

@Composable
fun RoutineEditorScreen(vm: MainViewModel, routineId: Long, onBack: () -> Unit, openExercise: (Long) -> Unit) {
    val routine by remember(routineId) { vm.dao.routine(routineId) }.collectAsStateWithLifecycle(null)
    val saved by remember(routineId) { vm.dao.routineItems(routineId) }.collectAsStateWithLifecycle(emptyList())
    val exercises by vm.exercises.collectAsStateWithLifecycle()
    val r = routine ?: return
    val groupOf = remember(exercises) { exercises.associate { it.id to it.muscleGroup } }

    var name by remember(r.id) { mutableStateOf(r.name) }
    var notes by remember(r.id) { mutableStateOf(r.notes) }
    var picker by remember { mutableStateOf(false) }
    var menuFor by remember { mutableStateOf<RoutineExerciseWithName?>(null) }
    var replacing by remember { mutableStateOf<RoutineExerciseWithName?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    // arrastar: a ordem muda na tela na hora e só é gravada quando você solta
    val listState = rememberLazyListState()
    var order by remember { mutableStateOf<List<Long>?>(null) }
    var dragging by remember { mutableStateOf<Long?>(null) }
    var dragY by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(saved) { if (dragging == null) order = null }
    val items = order?.let { o -> saved.sortedBy { s -> o.indexOf(s.item.id).let { if (it < 0) Int.MAX_VALUE else it } } } ?: saved
    val ids by rememberUpdatedState(items.map { it.item.id })

    fun drag(id: Long, dy: Float) {
        dragY += dy
        val info = listState.layoutInfo.visibleItemsInfo
        // espera a lista redesenhar a última troca antes de calcular a próxima
        val drawn = info.map { it.key }.filter { it in ids }
        if (drawn != ids.filter { it in drawn }) return
        val me = info.firstOrNull { it.key == id } ?: return
        val center = me.offset + me.size / 2f + dragY
        val target = info.firstOrNull { it.key != id && it.key in ids && center > it.offset && center < it.offset + it.size } ?: return
        val list = ids.toMutableList()
        val from = list.indexOf(id)
        val to = list.indexOf(target.key as Long)
        if (from < 0 || to < 0) return
        list.add(to, list.removeAt(from))
        order = list
        // o card muda de lugar na lista; o deslocamento compensa para ele continuar embaixo do dedo
        val newOffset = if (to > from) target.offset + target.size - me.size else target.offset
        dragY -= newOffset - me.offset
    }

    fun drop(save: Boolean) {
        dragging = null
        dragY = 0f
        if (save) order?.let { vm.reorderRoutine(r.id, it) } else order = null
    }

    // salva automaticamente meio segundo depois de parar de digitar
    LaunchedEffect(name, notes) {
        delay(500)
        if (name.isNotBlank() && (name != r.name || notes != r.notes)) vm.updateRoutine(r.copy(name = name.trim(), notes = notes.trim()))
    }

    Scaffold(
        topBar = {
            BackHeader("Editar rotina", onBack) {
                IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Outlined.Delete, "Excluir rotina", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        },
    ) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad).imePadding(), state = listState,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                ForjaField("Nome", name, { name = it }, Modifier.fillMaxWidth())
                Spacer(Modifier.size(12.dp))
                ForjaField("Anotações", notes, { notes = it }, Modifier.fillMaxWidth(), singleLine = false)
                SectionTitle("Exercícios")
                if (items.isEmpty()) Hint("Nenhum exercício ainda. Adicione os que você faz neste treino.")
            }
            items(items, key = { it.item.id }) { it ->
                val item = it.item
                val held = dragging == item.id
                ForjaCard(
                    Modifier.zIndex(if (held) 1f else 0f).graphicsLayer { translationY = if (held) dragY else 0f },
                    border = if (held) BordaDestaque else BordaCard,
                    padding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 14.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ExerciseThumb(it.exerciseName, groupOf[item.exerciseId] ?: "Outros", 48.dp)
                        Text(
                            it.exerciseName, Modifier.weight(1f).padding(start = 12.dp),
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp), maxLines = 2, overflow = TextOverflow.Ellipsis,
                        )
                        Box(
                            Modifier.size(44.dp).pointerInput(item.id) {
                                detectDragGestures(
                                    onDragStart = { dragY = 0f; dragging = item.id },
                                    onDrag = { change, amount -> change.consume(); drag(item.id, amount.y) },
                                    onDragEnd = { drop(save = true) },
                                    onDragCancel = { drop(save = false) },
                                )
                            },
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Default.DragHandle, "Arrastar para mudar a ordem", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                        IconButton(onClick = { menuFor = it }) { Icon(Icons.Default.MoreVert, "Opções de ${it.exerciseName}", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    SetsLine(
                        label = if (telaEstreita) "Aquec." else "Aquecimento", color = Ouro, count = item.warmupSets, range = item.warmupRange,
                        onCount = { c -> vm.updateRoutineItem(item.copy(warmupSets = c)) },
                        onRange = { v -> vm.updateRoutineItem(item.copy(warmupRange = v)) },
                        limits = 0..10, key = "w${item.id}",
                    )
                    SetsLine(
                        label = "Séries", color = MaterialTheme.colorScheme.onSurface, count = item.targetSets, range = item.repRange,
                        onCount = { c -> vm.updateRoutineItem(item.copy(targetSets = c)) },
                        onRange = { v -> vm.updateRoutineItem(item.copy(repRange = v)) },
                        limits = 1..20, key = "s${item.id}",
                    )
                }
            }
            item {
                SecondaryButton("Adicionar exercícios", { picker = true }, Modifier.fillMaxWidth(), Icons.Default.Add)
                Hint("As cargas vêm da última vez que você treinou. A faixa de reps (ex.: 8-12) aparece como meta.", Modifier.padding(top = 10.dp))
            }
        }
    }

    menuFor?.let { m ->
        val index = items.indexOfFirst { it.item.id == m.item.id }
        ForjaSheet(m.exerciseName, { menuFor = null }) {
            OptionRow(Icons.Outlined.Insights, "Ver movimento e evolução", onClick = { menuFor = null; openExercise(m.item.exerciseId) })
            RowDivider()
            OptionRow(Icons.Outlined.SwapHoriz, "Substituir exercício", onClick = { menuFor = null; replacing = m })
            RowDivider()
            if (index > 0) {
                OptionRow(Icons.Outlined.ArrowUpward, "Mover para cima", onClick = { menuFor = null; vm.moveRoutineItem(r.id, index, -1) })
                RowDivider()
            }
            if (index in 0 until items.size - 1) {
                OptionRow(Icons.Outlined.ArrowDownward, "Mover para baixo", onClick = { menuFor = null; vm.moveRoutineItem(r.id, index, 1) })
                RowDivider()
            }
            OptionRow(Icons.Outlined.Delete, "Remover exercício", danger = true, onClick = { menuFor = null; vm.removeRoutineItem(r.id, m.item.id) })
        }
    }
    if (picker) ExercisePickerDialog(
        exercises = exercises, multiSelect = true,
        onDismiss = { picker = false },
        onConfirm = { chosen -> picker = false; vm.addRoutineItems(r.id, chosen) },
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
    color: Color,
    count: Int,
    range: String,
    onCount: (Int) -> Unit,
    onRange: (String) -> Unit,
    limits: IntRange,
    key: String,
) {
    var text by remember(key) { mutableStateOf(range) }
    val style = MaterialTheme.typography.titleSmall.copy(color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium), color = color, maxLines = 1)
        Stepper(count, onCount, limits, label.lowercase())
        Spacer(Modifier.width(6.dp))
        BasicTextField(
            value = text,
            onValueChange = { v -> if (v.matches(Regex("[0-9\\- ]{0,7}"))) { text = v; onRange(v.trim()) } },
            singleLine = true, textStyle = style, cursorBrush = SolidColor(Laranja),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            modifier = Modifier.width(66.dp).semantics { contentDescription = "Repetições, $label" },
            decorationBox = { inner ->
                Box(Modifier.fillMaxWidth().height(44.dp).background(Campo, CantoCampo).padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
                    if (text.isEmpty()) Text("reps", style = style, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    inner()
                }
            },
        )
    }
}
