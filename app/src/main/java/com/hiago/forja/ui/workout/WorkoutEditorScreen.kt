package com.hiago.forja.ui.workout

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.hiago.forja.timer.RestTimer
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import com.hiago.forja.data.SetType
import com.hiago.forja.data.Bests
import com.hiago.forja.data.Records
import com.hiago.forja.data.RecordType
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import com.hiago.forja.ui.demo.ExerciseDemoDialog
import com.hiago.forja.ui.demo.ExerciseThumb
import com.hiago.forja.data.WorkoutSet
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
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hiago.forja.MainViewModel
import com.hiago.forja.data.Exercise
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
import com.hiago.forja.ui.components.ReplaceExerciseDialog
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
    openSummary: (Long) -> Unit = {},
) {
    val workout by remember(workoutId) { vm.dao.workout(workoutId) }.collectAsStateWithLifecycle(null)
    val sets by remember(workoutId) { vm.dao.setsForWorkout(workoutId) }.collectAsStateWithLifecycle(emptyList())
    val exercises by vm.exercises.collectAsStateWithLifecycle()
    val rest by vm.restRemaining.collectAsStateWithLifecycle()
    val restDefault by vm.restDefault.collectAsStateWithLifecycle()
    val activeWorkout by vm.activeWorkout.collectAsStateWithLifecycle()

    val w = workout ?: return
    val active = w.endTime == null

    // pede permissão de notificação (Android 13+) para o timer aparecer na tela bloqueada
    val context = LocalContext.current
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) RestTimer.refresh(context)
    }
    LaunchedEffect(active) {
        if (active && Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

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

    // aviso de recorde
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        vm.prEvents.collect { ev ->
            val h = ev.hits.first()
            val unit = if (h.type == RecordType.SET_VOLUME) " kg" else " kg"
            snackbar.showSnackbar(
                "🏆 Recorde! ${ev.exerciseName}: ${h.type.label} ${fmtKg(Math.round(h.value * 10) / 10.0)}$unit " +
                    "(antes ${fmtKg(Math.round(h.previous * 10) / 10.0)}$unit)",
                withDismissAction = true,
            )
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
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
                            text = { Text("Ver resumo e compartilhar") },
                            onClick = { menu = false; openSummary(w.id) },
                        )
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
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp)) {
                    SummaryCell(
                        "Duração",
                        if (active) fmtClock((now - w.startTime) / 1000) else fmtDuration((w.endTime ?: w.startTime) - w.startTime),
                        highlight = active, modifier = Modifier.weight(1f),
                    )
                    SummaryCell("Volume", fmtVolume(volume), modifier = Modifier.weight(1f))
                    SummaryCell("Séries", "${doneSets.count { !it.set.isWarmup }}", modifier = Modifier.weight(1f))
                }
                HorizontalDivider(Modifier.padding(top = 8.dp))
                if (w.notes.isNotBlank()) Text(
                    w.notes, Modifier.padding(4.dp).clickable { editingNotes = true },
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            items(groups, key = { it.first().set.exerciseOrder.toString() + "-" + it.first().set.exerciseId }) { group ->
                ExerciseBlock(vm, w, group, exercises, active, isFirst = group === groups.first(), isLast = group === groups.last())
            }
            item {
                com.hiago.forja.ui.components.GradientButton("Adicionar exercício", { picker = true }, Modifier.fillMaxWidth(), Icons.Default.Add)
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
            onConfirm = { vm.finishWorkout(w) { openSummary(w.id) } },
        )
    }
    if (confirmDelete) ConfirmDialog(
        title = if (active) "Descartar treino?" else "Excluir treino?",
        text = "Dá para desfazer logo em seguida, no aviso que aparece embaixo.",
        confirm = if (active) "Descartar" else "Excluir",
        onDismiss = { confirmDelete = false },
        onConfirm = { vm.deleteWorkout(w.id, onBack) },
    )
}

@Composable
private fun SummaryCell(label: String, value: String, modifier: Modifier = Modifier, highlight: Boolean = false) {
    Column(modifier) {
        Text(label.uppercase(), style = com.hiago.forja.ui.theme.Rotulo, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value, style = com.hiago.forja.ui.theme.NumeroGrande.copy(fontSize = 28.sp, lineHeight = 30.sp), maxLines = 1,
            color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExerciseBlock(
    vm: MainViewModel,
    w: Workout,
    group: List<SetWithExercise>,
    exercises: List<Exercise>,
    active: Boolean,
    isFirst: Boolean,
    isLast: Boolean,
) {
    val first = group.first()
    val exerciseId = first.set.exerciseId
    val order = first.set.exerciseOrder
    var menu by remember { mutableStateOf(false) }
    var confirmRemove by remember { mutableStateOf(false) }
    var replacing by remember { mutableStateOf(false) }
    // exercício novo escolhido, esperando decidir o que fazer com as séries já feitas
    var replaceWith by remember { mutableStateOf<Long?>(null) }
    var restDialog by remember { mutableStateOf(false) }
    var noteDialog by remember { mutableStateOf(false) }
    var typeSheetFor by remember { mutableStateOf<WorkoutSet?>(null) }
    var demoOpen by remember { mutableStateOf(false) }
    val restDefault by vm.restDefault.collectAsStateWithLifecycle()

    // séries da última vez que este exercício foi feito (coluna "Anterior")
    // melhores marcas antes deste treino (para o troféu nas séries)
    val bests by produceState(Bests(null, null, null), exerciseId, w.startTime) {
        value = vm.dao.bestsBefore(exerciseId, w.startTime)
    }
    val previous by produceState(emptyList<WorkoutSet>(), exerciseId, w.id) {
        value = vm.dao.lastSetsFor(exerciseId, w.id)
    }
    val prevWarm = previous.filter { it.isWarmup }
    val prevWork = previous.filter { !it.isWarmup }

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer), border = com.hiago.forja.ui.theme.BordaCard) {
        Column(Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.padding(end = 10.dp).clickable { demoOpen = true }) {
                    ExerciseThumb(first.exerciseName, first.muscleGroup, 44.dp)
                }
                Text(
                    first.exerciseName, Modifier.weight(1f).clickable { demoOpen = true },
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 21.sp, lineHeight = 24.sp),
                )
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Opções") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Substituir exercício") }, onClick = { menu = false; replacing = true })
                        if (!isFirst) DropdownMenuItem(text = { Text("Mover para cima") }, onClick = { menu = false; vm.moveExercise(w.id, order, -1) })
                        if (!isLast) DropdownMenuItem(text = { Text("Mover para baixo") }, onClick = { menu = false; vm.moveExercise(w.id, order, 1) })
                        DropdownMenuItem(
                            text = { Text("Remover exercício", color = MaterialTheme.colorScheme.error) },
                            onClick = { menu = false; confirmRemove = true },
                        )
                    }
                }
            }
            if (first.exerciseNote.isNotBlank()) Text(
                first.exerciseNote,
                Modifier.padding(end = 8.dp, bottom = 4.dp).clickable { noteDialog = true },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(
                    onClick = { restDialog = true },
                    label = { Text("Descanso: " + restLabel(first.exerciseRest, restDefault)) },
                    leadingIcon = { Icon(Icons.Default.Timer, null, Modifier.size(18.dp)) },
                )
                AssistChip(
                    onClick = { noteDialog = true },
                    label = { Text(if (first.exerciseNote.isBlank()) "Nota" else "Editar nota") },
                    leadingIcon = { Icon(Icons.Default.EditNote, null, Modifier.size(18.dp)) },
                )
            }
            Row(Modifier.padding(end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                HeaderCell("SÉRIE", Modifier.width(44.dp))
                HeaderCell("ANTERIOR", Modifier.weight(1.3f))
                HeaderCell("KG", Modifier.weight(1f))
                Spacer(Modifier.width(6.dp))
                HeaderCell("REPS", Modifier.weight(1f))
                HeaderCell("✓", Modifier.width(48.dp))
            }
            var n = 0
            var warmIdx = 0
            var workIdx = 0
            group.forEach { s ->
                val type = s.set.setType
                val prev = if (type == SetType.WARMUP) prevWarm.getOrNull(warmIdx++) else prevWork.getOrNull(workIdx++)
                val label = when (type) {
                    SetType.WARMUP -> "W"
                    SetType.FAILURE -> "F"
                    SetType.DROP -> "D"
                    else -> (++n).toString()
                }
                key(s.set.id) {
                    SetRow(vm, s, label, prev, active, isRecord = Records.hits(s.set, bests).isNotEmpty(), workoutStart = w.startTime, onLabelClick = { typeSheetFor = s.set })
                }
            }
            TextButton(onClick = { vm.addSet(w, exerciseId, order) }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Add, null)
                Spacer(Modifier.size(4.dp))
                Text("Adicionar série")
            }
        }
    }

    typeSheetFor?.let { set ->
        ModalBottomSheet(onDismissRequest = { typeSheetFor = null }) {
            Text(
                "Tipo de série", Modifier.fillMaxWidth().padding(bottom = 8.dp),
                textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium,
            )
            HorizontalDivider()
            val options = listOf(
                Triple("W", "Série de aquecimento", SetType.WARMUP),
                Triple("1", "Série normal", SetType.NORMAL),
                Triple("F", "Série até a falha", SetType.FAILURE),
                Triple("D", "Drop set", SetType.DROP),
            )
            options.forEach { (badge, text, type) ->
                Row(
                    Modifier.fillMaxWidth()
                        .clickable { vm.setSetType(set.id, type); typeSheetFor = null }
                        .background(if (set.setType == type) MaterialTheme.colorScheme.surfaceContainerHighest else Color.Transparent)
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(badge, Modifier.width(40.dp), color = typeColor(type), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                    Text(text, style = MaterialTheme.typography.bodyLarge)
                }
            }
            Row(
                Modifier.fillMaxWidth()
                    .clickable { vm.deleteSet(set.id); typeSheetFor = null }
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.Close, null, Modifier.width(40.dp), tint = MaterialTheme.colorScheme.error)
                Text("Remover série", style = MaterialTheme.typography.bodyLarge)
            }
            Spacer(Modifier.size(24.dp))
        }
    }
    if (demoOpen) ExerciseDemoDialog(first.exerciseName, first.muscleGroup) { demoOpen = false }
    if (restDialog) RestPickerDialog(
        current = first.exerciseRest, default = restDefault,
        onDismiss = { restDialog = false },
        onPick = { restDialog = false; vm.setExerciseRest(exerciseId, it) },
    )
    if (noteDialog) TextInputDialog(
        "Nota de ${first.exerciseName}", first.exerciseNote, "Ex.: banco na posição 4",
        singleLine = false, onDismiss = { noteDialog = false },
    ) { noteDialog = false; vm.setExerciseNote(exerciseId, it) }
    val doneCount = group.count { it.set.done }
    if (replacing) ReplaceExerciseDialog(
        exercises = exercises, currentId = exerciseId,
        onDismiss = { replacing = false },
        onPick = { id ->
            replacing = false
            // só pergunta se parte das séries já foi feita; treino do histórico é correção, troca tudo
            if (active && doneCount in 1 until group.size) replaceWith = id
            else vm.replaceExercise(w.id, order, id, first.exerciseName)
        },
        onCreate = { name, g, cb -> vm.createExercise(name, g, cb) },
    )
    replaceWith?.let { id ->
        val newName = exercises.firstOrNull { it.id == id }?.name ?: "o novo exercício"
        fun replace(keepDone: Boolean) { replaceWith = null; vm.replaceExercise(w.id, order, id, first.exerciseName, keepDone) }
        AlertDialog(
            onDismissRequest = { replaceWith = null },
            title = { Text("E as séries já feitas?") },
            text = {
                Text(
                    "Você já marcou $doneCount de ${group.size} séries em ${first.exerciseName}. " +
                        "Dá para manter essas e fazer só as que faltam em $newName, ou passar todas para $newName.",
                )
            },
            confirmButton = { TextButton(onClick = { replace(keepDone = true) }) { Text("Manter as feitas") } },
            dismissButton = { TextButton(onClick = { replace(keepDone = false) }) { Text("Passar todas") } },
        )
    }
    if (confirmRemove) ConfirmDialog(
        title = "Remover ${first.exerciseName}?",
        text = "Todas as séries deste exercício neste treino serão apagadas.",
        confirm = "Remover",
        onDismiss = { confirmRemove = false },
        onConfirm = { vm.removeExercise(w.id, order, first.exerciseName) },
    )
}

@Composable
private fun typeColor(type: String): Color = when (type) {
    SetType.WARMUP -> Color(0xFFFFB020)
    SetType.FAILURE -> Color(0xFFFF5A4E)
    SetType.DROP -> Color(0xFF4F9BFF)
    else -> MaterialTheme.colorScheme.onSurface
}

private fun restLabel(seconds: Int?, default: Int): String = when {
    seconds == 0 -> "desligado"
    seconds == null -> fmtRest(default) + " (padrão)"
    else -> fmtRest(seconds)
}

private fun fmtRest(seconds: Int): String {
    val m = seconds / 60
    val s = seconds % 60
    return when {
        m == 0 -> "${s}s"
        s == 0 -> "${m}min"
        else -> "${m}min ${s}s"
    }
}

@Composable
private fun RestPickerDialog(current: Int?, default: Int, onDismiss: () -> Unit, onPick: (Int?) -> Unit) {
    val options: List<Int?> = listOf(null, 0) + (listOf(30, 45, 60, 75, 90, 105, 120, 135, 150, 165, 180, 210, 240, 270, 300))
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Descanso deste exercício") },
        text = {
            LazyColumn {
                items(options) { o ->
                    val label = when (o) {
                        null -> "Usar o padrão (${fmtRest(default)})"
                        0 -> "Desligado"
                        else -> fmtRest(o)
                    }
                    Row(
                        Modifier.fillMaxWidth().clickable { onPick(o) }.padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(label, Modifier.weight(1f), color = if (o == current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                        if (o == current) Icon(Icons.Default.Check, null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fechar") } },
    )
}

@Composable
private fun HeaderCell(text: String, modifier: Modifier) {
    Text(
        text, modifier, textAlign = TextAlign.Center, maxLines = 1,
        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun SetRow(
    vm: MainViewModel,
    s: SetWithExercise,
    label: String,
    prev: WorkoutSet?,
    active: Boolean,
    isRecord: Boolean,
    workoutStart: Long,
    onLabelClick: () -> Unit,
) {
    val set = s.set
    val doneBg = if (set.done) Verde.copy(alpha = 0.10f) else Color.Transparent
    Row(
        Modifier.fillMaxWidth().background(doneBg, RoundedCornerShape(8.dp)).padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.width(44.dp).padding(end = 4.dp)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(10.dp))
                .clickable(onClick = onLabelClick).padding(vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (isRecord) Icon(Icons.Default.EmojiEvents, "Recorde", Modifier.size(20.dp), tint = Color(0xFFFFC23D))
            else Text(label, style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp, lineHeight = 20.sp), color = typeColor(set.setType))
        }
        Text(
            prev?.let { "${fmtKg(it.weightKg)}kg × ${it.reps}" } ?: "–",
            Modifier.weight(1.3f).clickable(enabled = prev != null) {
                prev?.let { vm.copyIntoSet(set.id, it.weightKg, it.reps) }
            }.padding(vertical = 8.dp),
            textAlign = TextAlign.Center, maxLines = 1,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        NumberField(
            initial = if (set.weightKg == 0.0) "" else fmtKg(set.weightKg),
            onChange = { vm.setWeight(set.id, it.toDoubleOrNull() ?: 0.0) },
            decimal = true, modifier = Modifier.weight(1f),
            placeholder = prev?.let { fmtKg(it.weightKg) } ?: "–",
        )
        Spacer(Modifier.width(6.dp))
        NumberField(
            initial = if (set.reps == 0) "" else set.reps.toString(),
            onChange = { vm.setReps(set.id, it.toIntOrNull() ?: 0) },
            decimal = false, modifier = Modifier.weight(1f),
            placeholder = set.targetReps.ifBlank { prev?.reps?.toString() ?: "–" },
        )
        IconButton(onClick = { vm.toggleDone(set, s.exerciseRest, active, s.exerciseName, workoutStart) }, modifier = Modifier.width(48.dp)) {
            Box(
                Modifier.size(34.dp).background(
                    if (set.done) Verde else MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(10.dp),
                ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Default.Check, "Feita", Modifier.size(20.dp),
                    tint = if (set.done) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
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
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Column {
        HorizontalDivider(color = if (remaining != null) MaterialTheme.colorScheme.primary else com.hiago.forja.ui.theme.Linha, thickness = if (remaining != null) 2.dp else 1.dp)
        Row(
            Modifier.fillMaxWidth()
                .background(if (remaining != null) com.hiago.forja.ui.theme.GradienteCard else androidx.compose.ui.graphics.SolidColor(Color.Transparent))
                .navigationBarsPadding().padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    if (remaining != null) "DESCANSO" else "DESCANSO PADRÃO", style = com.hiago.forja.ui.theme.Rotulo,
                    color = if (remaining != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    fmtClock((remaining ?: default).toLong()),
                    style = com.hiago.forja.ui.theme.NumeroGrande,
                    color = if (remaining != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )
            }
            TextButton(onClick = onMinus) { Text("-15s") }
            TextButton(onClick = onPlus) { Text("+15s") }
            if (remaining != null) Button(onClick = onSkip) { Text("Pular") }
            else OutlinedButton(onClick = onStart) { Text("Iniciar") }
        }
        }
    }
}
