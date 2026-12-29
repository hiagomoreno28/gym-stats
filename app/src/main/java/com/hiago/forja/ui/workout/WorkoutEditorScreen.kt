package com.hiago.forja.ui.workout

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hiago.forja.MainViewModel
import com.hiago.forja.data.Bests
import com.hiago.forja.data.Exercise
import com.hiago.forja.data.RecordType
import com.hiago.forja.data.Records
import com.hiago.forja.data.SetType
import com.hiago.forja.data.SetWithExercise
import com.hiago.forja.data.Workout
import com.hiago.forja.data.WorkoutSet
import com.hiago.forja.fmtClock
import com.hiago.forja.fmtDay
import com.hiago.forja.fmtDuration
import com.hiago.forja.fmtKg
import com.hiago.forja.fmtTime
import com.hiago.forja.fmtVolume
import com.hiago.forja.timer.RestTimer
import com.hiago.forja.ui.components.BackHeader
import com.hiago.forja.ui.components.ChoiceRow
import com.hiago.forja.ui.components.ConfirmDialog
import com.hiago.forja.ui.components.ExercisePickerDialog
import com.hiago.forja.ui.components.ForjaCard
import com.hiago.forja.ui.components.ForjaSheet
import com.hiago.forja.ui.components.ForjaSnackbarHost
import com.hiago.forja.ui.components.GradientButton
import com.hiago.forja.ui.components.Hint
import com.hiago.forja.ui.components.LinkButton
import com.hiago.forja.ui.components.Metric
import com.hiago.forja.ui.components.NumberField
import com.hiago.forja.ui.components.OptionRow
import com.hiago.forja.ui.components.ReplaceExerciseDialog
import com.hiago.forja.ui.components.RowDivider
import com.hiago.forja.ui.components.SecondaryButton
import com.hiago.forja.ui.components.TextInputDialog
import com.hiago.forja.ui.components.telaEstreita
import com.hiago.forja.ui.demo.ExerciseDemoDialog
import com.hiago.forja.ui.demo.ExerciseThumb
import com.hiago.forja.ui.theme.Azul
import com.hiago.forja.ui.theme.Campo
import com.hiago.forja.ui.theme.CantoCampo
import com.hiago.forja.ui.theme.CantoPequeno
import com.hiago.forja.ui.theme.Laranja
import com.hiago.forja.ui.theme.LaranjaClaro
import com.hiago.forja.ui.theme.Linha
import com.hiago.forja.ui.theme.NumeroGrande
import com.hiago.forja.ui.theme.Ouro
import com.hiago.forja.ui.theme.Painel
import com.hiago.forja.ui.theme.Rotulo
import com.hiago.forja.ui.theme.Verde
import com.hiago.forja.ui.theme.VerdeCampo
import com.hiago.forja.ui.theme.VerdeFundo
import com.hiago.forja.ui.theme.Vermelho
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun WorkoutEditorScreen(
    vm: MainViewModel,
    workoutId: Long,
    onBack: () -> Unit,
    openWorkout: (Long) -> Unit,
    openRoutine: (Long) -> Unit,
    openExercise: (Long) -> Unit,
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
                "Recorde! ${ev.exerciseName}: ${h.type.label} ${fmtKg(Math.round(h.value * 10) / 10.0)}$unit " +
                    "(antes ${fmtKg(Math.round(h.previous * 10) / 10.0)}$unit)",
                withDismissAction = true,
            )
        }
    }

    val narrow = telaEstreita
    // a próxima série a fazer ganha o contorno laranja
    val nextSetId = if (active) groups.flatten().firstOrNull { !it.set.done }?.set?.id else null
    val elapsed = if (active) fmtClock((now - w.startTime) / 1000) else fmtDuration((w.endTime ?: w.startTime) - w.startTime)

    Scaffold(
        snackbarHost = { ForjaSnackbarHost(snackbar) },
        topBar = {
            Column {
                BackHeader(
                    w.title, onBack, subtitle = if (active) "" else "${fmtDay(w.startTime)} · ${fmtTime(w.startTime)}",
                    onTitleClick = { renaming = true },
                ) { IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Mais opções do treino") } }
                Row(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (narrow) 10.dp else 16.dp),
                ) {
                    val number = if (narrow || elapsed.length > 5) 20 else 24
                    Metric("Duração", elapsed, size = number, color = if (active) Laranja else MaterialTheme.colorScheme.onSurface)
                    Metric("Volume", fmtVolume(volume), size = number)
                    Metric("Séries", "${doneSets.count { !it.set.isWarmup }}", size = number)
                    Spacer(Modifier.weight(1f))
                    if (active) GradientButton("Finalizar", { confirmFinish = true }, compact = true)
                }
                HorizontalDivider(color = Linha)
            }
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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (w.notes.isNotBlank()) item {
                Text(
                    w.notes, Modifier.fillMaxWidth().clickable { editingNotes = true }.padding(vertical = 4.dp),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(groups, key = { it.first().set.exerciseOrder.toString() + "-" + it.first().set.exerciseId }) { group ->
                ExerciseBlock(vm, w, group, exercises, active, nextSetId, isFirst = group === groups.first(), isLast = group === groups.last(), openExercise = openExercise)
            }
            item {
                SecondaryButton("Adicionar exercício", { picker = true }, Modifier.fillMaxWidth(), Icons.Default.Add)
                if (active && sets.isNotEmpty()) Hint(
                    "Ao finalizar, séries não marcadas são descartadas.",
                    Modifier.fillMaxWidth().padding(top = 10.dp), align = TextAlign.Center,
                )
            }
        }
    }

    if (menu) ForjaSheet(w.title, { menu = false }) {
        OptionRow(Icons.Outlined.Edit, "Renomear", onClick = { menu = false; renaming = true })
        RowDivider()
        OptionRow(Icons.Outlined.EditNote, "Anotações", onClick = { menu = false; editingNotes = true })
        RowDivider()
        OptionRow(Icons.Outlined.BookmarkAdd, "Salvar como rotina", onClick = { menu = false; vm.saveWorkoutAsRoutine(w, openRoutine) })
        RowDivider()
        if (!active) {
            OptionRow(Icons.Outlined.Share, "Ver resumo e compartilhar", onClick = { menu = false; openSummary(w.id) })
            RowDivider()
            OptionRow(
                Icons.Outlined.Replay, "Repetir este treino", if (activeWorkout != null) "Finalize o treino aberto antes" else "",
                enabled = activeWorkout == null, onClick = { menu = false; vm.repeatWorkout(w, openWorkout) },
            )
            RowDivider()
        }
        OptionRow(Icons.Outlined.Delete, if (active) "Descartar treino" else "Excluir treino", danger = true, onClick = { menu = false; confirmDelete = true })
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
            else if (pending > 0) (if (pending == 1) "1 série não marcada será descartada." else "$pending séries não marcadas serão descartadas.") else "Todas as séries estão marcadas. Bom treino!",
            confirm = "Finalizar",
            danger = false,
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
private fun ExerciseBlock(
    vm: MainViewModel,
    w: Workout,
    group: List<SetWithExercise>,
    exercises: List<Exercise>,
    active: Boolean,
    nextSetId: Long?,
    isFirst: Boolean,
    isLast: Boolean,
    openExercise: (Long) -> Unit,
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
    var typeLabel by remember { mutableStateOf("1") }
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

    ForjaCard(padding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ExerciseThumb(first.exerciseName, first.muscleGroup, 48.dp, Modifier.clickable(onClickLabel = "Ver o movimento") { demoOpen = true })
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    first.exerciseName, Modifier.clickable { demoOpen = true }, style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    SmallAction(Icons.Outlined.Timer, restLabel(first.exerciseRest, restDefault).removeSuffix(" (padrão)")) { restDialog = true }
                    SmallAction(Icons.Outlined.EditNote, first.exerciseNote.ifBlank { "Nota" }, Modifier.weight(1f, fill = false)) { noteDialog = true }
                }
            }
            IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Opções de ${first.exerciseName}", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        Row(Modifier.padding(top = 6.dp, bottom = 2.dp, start = 4.dp, end = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            HeaderCell("Série", Modifier.width(36.dp))
            HeaderCell("Anterior", Modifier.weight(1.3f))
            HeaderCell("kg", Modifier.weight(1f))
            HeaderCell("Reps", Modifier.weight(1f))
            Spacer(Modifier.width(44.dp))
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
                SetRow(
                    vm, s, label, prev, active, isRecord = Records.hits(s.set, bests).isNotEmpty(), isNext = s.set.id == nextSetId,
                    workoutStart = w.startTime, onLabelClick = { typeSheetFor = s.set; typeLabel = label },
                )
            }
        }
        LinkButton("Adicionar série", { vm.addSet(w, exerciseId, order) }, Modifier.fillMaxWidth(), Icons.Default.Add)
    }

    if (menu) ForjaSheet(first.exerciseName, { menu = false }) {
        OptionRow(Icons.Outlined.Insights, "Ver movimento e evolução", onClick = { menu = false; openExercise(exerciseId) })
        RowDivider()
        OptionRow(Icons.Outlined.SwapHoriz, "Substituir exercício", onClick = { menu = false; replacing = true })
        RowDivider()
        OptionRow(Icons.Outlined.Timer, "Tempo de descanso", restLabel(first.exerciseRest, restDefault), onClick = { menu = false; restDialog = true })
        RowDivider()
        OptionRow(Icons.Outlined.EditNote, "Nota do exercício", first.exerciseNote, onClick = { menu = false; noteDialog = true })
        RowDivider()
        if (!isFirst) {
            OptionRow(Icons.Outlined.ArrowUpward, "Mover para cima", onClick = { menu = false; vm.moveExercise(w.id, order, -1) })
            RowDivider()
        }
        if (!isLast) {
            OptionRow(Icons.Outlined.ArrowDownward, "Mover para baixo", onClick = { menu = false; vm.moveExercise(w.id, order, 1) })
            RowDivider()
        }
        OptionRow(Icons.Outlined.Delete, "Remover exercício", danger = true, onClick = { menu = false; confirmRemove = true })
    }

    typeSheetFor?.let { set ->
        ForjaSheet("Tipo de série", { typeSheetFor = null }) {
            listOf(
                Triple("W", "Aquecimento", SetType.WARMUP),
                Triple(typeLabel.takeIf { set.setType == SetType.NORMAL } ?: "1", "Normal", SetType.NORMAL),
                Triple("F", "Até a falha", SetType.FAILURE),
                Triple("D", "Drop set", SetType.DROP),
            ).forEach { (badge, text, type) ->
                val selected = set.setType == type
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 54.dp)
                        .selectable(selected, role = Role.RadioButton) { vm.setSetType(set.id, type); typeSheetFor = null },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(badge, Modifier.width(24.dp), color = typeColor(type), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                    Spacer(Modifier.width(14.dp))
                    Text(text, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium))
                    if (selected) Icon(Icons.Default.Check, "Escolhido", Modifier.size(22.dp), tint = Laranja)
                }
                RowDivider()
            }
            OptionRow(Icons.Outlined.Delete, "Remover série", danger = true, onClick = { vm.deleteSet(set.id); typeSheetFor = null })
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
        ForjaSheet("E as séries já feitas?", { replaceWith = null }) {
            Text(
                "Você já marcou $doneCount de ${group.size} séries em ${first.exerciseName}.",
                Modifier.padding(bottom = 16.dp), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            GradientButton("Manter as feitas", { replace(keepDone = true) }, Modifier.fillMaxWidth())
            Hint("As que faltam vão para $newName.", Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 16.dp), align = TextAlign.Center)
            SecondaryButton("Passar todas para $newName", { replace(keepDone = false) }, Modifier.fillMaxWidth())
        }
    }
    if (confirmRemove) ConfirmDialog(
        title = "Remover ${first.exerciseName}?",
        text = "Todas as séries deste exercício neste treino serão apagadas.",
        confirm = "Remover",
        onDismiss = { confirmRemove = false },
        onConfirm = { vm.removeExercise(w.id, order, first.exerciseName) },
    )
}

/** Ação pequena embaixo do nome do exercício (descanso, nota). */
@Composable
private fun SmallAction(icon: ImageVector, text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Row(modifier.clickable(onClick = onClick).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(16.dp), tint = color)
        Spacer(Modifier.width(4.dp))
        Text(text, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium), color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun typeColor(type: String): Color = when (type) {
    SetType.WARMUP -> Ouro
    SetType.FAILURE -> Vermelho
    SetType.DROP -> Azul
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
    ForjaSheet("Tempo de descanso", onDismiss, subtitle = "Vale para este exercício em todos os treinos") {
        LazyColumn(Modifier.weight(1f, fill = false).heightIn(max = 460.dp)) {
            items(options) { o ->
                val label = when (o) {
                    null -> "Usar o padrão (${fmtRest(default)})"
                    0 -> "Desligado"
                    else -> fmtRest(o)
                }
                ChoiceRow(label, selected = o == current, onClick = { onPick(o) })
                RowDivider()
            }
        }
    }
}

@Composable
private fun HeaderCell(text: String, modifier: Modifier) {
    Text(
        text, modifier, textAlign = TextAlign.Center, maxLines = 1,
        style = Rotulo, color = MaterialTheme.colorScheme.onSurfaceVariant,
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
    isNext: Boolean,
    workoutStart: Long,
    onLabelClick: () -> Unit,
) {
    val set = s.set
    val fieldBg = if (set.done) VerdeCampo else Campo
    Row(
        Modifier.fillMaxWidth().background(if (set.done) VerdeFundo else Color.Transparent, CantoCampo).padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(width = 36.dp, height = 44.dp).clip(CantoPequeno).clickable(onClickLabel = "Tipo de série", onClick = onLabelClick),
            contentAlignment = Alignment.Center,
        ) {
            if (isRecord) Icon(Icons.Outlined.EmojiEvents, "Recorde", Modifier.size(20.dp), tint = Ouro)
            else Text(label, style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, lineHeight = 24.sp), color = typeColor(set.setType))
        }
        Text(
            prev?.let { "${fmtKg(it.weightKg)} × ${it.reps}" } ?: "–",
            Modifier.weight(1.3f).clickable(enabled = prev != null, onClickLabel = "Copiar para esta série") {
                prev?.let { vm.copyIntoSet(set.id, it.weightKg, it.reps) }
            }.padding(vertical = 12.dp),
            textAlign = TextAlign.Center, maxLines = 1,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        NumberField(
            initial = if (set.weightKg == 0.0) "" else fmtKg(set.weightKg),
            onChange = { vm.setWeight(set.id, it.toDoubleOrNull() ?: 0.0) },
            decimal = true, modifier = Modifier.weight(1f), background = fieldBg,
            placeholder = prev?.let { fmtKg(it.weightKg) } ?: "–", description = "Carga em kg da série $label",
        )
        NumberField(
            initial = if (set.reps == 0) "" else set.reps.toString(),
            onChange = { vm.setReps(set.id, it.toIntOrNull() ?: 0) },
            decimal = false, modifier = Modifier.weight(1f), background = fieldBg,
            placeholder = set.targetReps.ifBlank { prev?.reps?.toString() ?: "–" }, description = "Repetições da série $label",
        )
        Box(
            Modifier.size(44.dp).clip(CantoPequeno).background(if (set.done) Verde else Campo)
                .then(if (isNext) Modifier.border(2.dp, Laranja, CantoPequeno) else Modifier)
                .toggleable(set.done, role = Role.Checkbox) { vm.toggleDone(set, s.exerciseRest, active, s.exerciseName, workoutStart) },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Default.Check, if (set.done) "Série feita" else "Marcar série", Modifier.size(22.dp),
                tint = when {
                    set.done -> MaterialTheme.colorScheme.background
                    isNext -> Laranja
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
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
    val running = remaining != null
    Column(Modifier.background(Painel)) {
        HorizontalDivider(color = if (running) Laranja else Linha, thickness = if (running) 2.dp else 1.dp)
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(if (running) "Descanso" else "Descanso padrão", style = Rotulo, color = if (running) LaranjaClaro else MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                Text(fmtClock((remaining ?: default).toLong()), style = NumeroGrande, color = if (running) Laranja else MaterialTheme.colorScheme.onSurface)
            }
            SecondaryButton("−15 s", onMinus)
            SecondaryButton("+15 s", onPlus)
            if (running) SecondaryButton("Pular", onSkip, accent = true) else SecondaryButton("Iniciar", onStart, accent = true)
        }
    }
}
