@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.hiago.forja.ui.trainer

import android.widget.Toast
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Healing
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.filled.ViewWeek
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hiago.forja.MainViewModel
import com.hiago.forja.generator.RoutineGenerator as RG
import com.hiago.forja.ui.components.ConfirmDialog
import com.hiago.forja.ui.components.ExercisePickerDialog
import com.hiago.forja.ui.theme.Rotulo

private class Opt(val label: String, val hint: String = "")

@Composable
fun ProgramSettingsScreen(vm: MainViewModel, onBack: () -> Unit, openScience: () -> Unit, openNew: () -> Unit) {
    val ctx = LocalContext.current
    val plan by vm.trainerPlan.collectAsStateWithLifecycle()
    val exercises by vm.exercises.collectAsStateWithLifecycle()
    val p = plan
    val input = p?.input ?: RG.Input(RG.Goal.HYPERTROPHY, p?.days ?: 4, 0, RG.Time.MEDIUM, RG.Equip.GYM, RG.Focus.NONE)
    var busy by remember { mutableStateOf(false) }
    var dialog by remember { mutableStateOf<String?>(null) }
    var confirm by remember { mutableStateOf<String?>(null) }

    fun apply(new: RG.Input, restart: Boolean = false) {
        busy = true
        vm.updatePlanSettings(new) {
            if (restart) vm.restartPlan()
            busy = false
            Toast.makeText(ctx, "Programa atualizado", Toast.LENGTH_SHORT).show()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } },
                title = { Text("Configurações do programa") },
            )
        },
    ) { pad ->
        if (p == null) {
            Column(Modifier.padding(pad).padding(16.dp)) {
                Text("Nenhum programa ativo.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = openNew) { Text("Montar um programa") }
            }
            return@Scaffold
        }
        val split = RG.splitsFor(input.days).getOrNull(input.split)
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                Column(Modifier.padding(16.dp)) {
                    Text("Seu programa", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Programa ${split?.label ?: p.split} de ${input.days} dias para ${input.goal.label.lowercase()}. " +
                            (split?.hint ?: "") + ".",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (busy) Text("Atualizando…", Modifier.padding(top = 6.dp), color = MaterialTheme.colorScheme.primary)
                }
            }
            item { Header("Ajustar meu programa") }
            item { SettingRow(Icons.Default.Speed, "Nível", input.level.label) { dialog = "level" } }
            item { SettingRow(Icons.Default.FitnessCenter, "Equipamento", input.equip.label) { dialog = "equip" } }
            item { SettingRow(Icons.Default.TrackChanges, "Grupo muscular de foco", if (input.focus == RG.Focus.NONE) "Sem foco" else input.focus.label) { dialog = "focus" } }
            item { SettingRow(Icons.Default.Schedule, "Duração do treino", input.time.label) { dialog = "time" } }
            item { SettingRow(Icons.Default.Timer, "Descanso entre séries", input.rest.label) { dialog = "rest" } }
            item { SettingRow(Icons.Default.Shuffle, "Variedade do programa", input.variety.label) { dialog = "variety" } }
            item {
                SettingRow(Icons.Default.DirectionsRun, "Cardio", if (input.cardio) "10 min no fim de cada treino" else "Desligado", trailing = {
                    Switch(checked = input.cardio, onCheckedChange = { apply(input.copy(cardio = it)) })
                }) { apply(input.copy(cardio = !input.cardio)) }
            }
            item {
                val names = exercises.filter { RG.normalize(it.name) in input.excluded }.map { it.name }
                SettingRow(Icons.Default.Block, "Exercícios excluídos", if (names.isEmpty()) "Nenhum" else names.take(1).joinToString() + if (names.size > 1) " + mais ${names.size - 1}" else "") { dialog = "excluded" }
            }
            item { SettingRow(Icons.Default.Healing, "Lesões", if (input.injuries.isEmpty()) "Nenhuma" else input.injuries.joinToString { it.label }) { dialog = "injuries" } }

            item { Header("Começar um programa novo") }
            item { SettingRow(Icons.Default.ViewWeek, "Tipo de divisão", split?.label ?: p.split) { dialog = "split" } }
            item { SettingRow(Icons.Default.Flag, "Objetivo", input.goal.label) { dialog = "goal" } }
            item { SettingRow(Icons.Default.CalendarMonth, "Frequência", "${input.days} por semana") { dialog = "days" } }
            item { SettingRow(Icons.Default.Refresh, "Reiniciar programa", "Volta para a semana 1 com os mesmos treinos") { confirm = "restart" } }
            item { SettingRow(Icons.Default.Delete, "Excluir programa", "Apaga o programa e as rotinas dele", danger = true) { confirm = "delete" } }

            item { Header("Sobre o Trainer") }
            item { SettingRow(Icons.AutoMirrored.Filled.MenuBook, "Como o Trainer decide", "A ciência por trás de cada escolha") { openScience() } }
        }
    }

    when (dialog) {
        "level" -> Choose("Nível", { dialog = null }, RG.Level.entries.map { Opt(it.label, it.hint) }, input.level.ordinal) { apply(input.copy(level = RG.Level.entries[it])) }
        "equip" -> Choose("Equipamento", { dialog = null }, RG.Equip.entries.map { Opt(it.label) }, input.equip.ordinal) { apply(input.copy(equip = RG.Equip.entries[it])) }
        "focus" -> Choose("Grupo muscular de foco", { dialog = null }, RG.Focus.entries.map { Opt(if (it == RG.Focus.NONE) "Sem foco" else it.label) }, input.focus.ordinal) { apply(input.copy(focus = RG.Focus.entries[it])) }
        "time" -> Choose("Duração do treino", { dialog = null }, RG.Time.entries.map { Opt(it.label, "${it.exercises} exercícios por treino") }, input.time.ordinal) { apply(input.copy(time = RG.Time.entries[it])) }
        "rest" -> Choose("Descanso entre séries", { dialog = null }, RG.Rest.entries.map { Opt(it.label, it.hint) }, input.rest.ordinal) { apply(input.copy(rest = RG.Rest.entries[it])) }
        "variety" -> Choose("Variedade do programa", { dialog = null }, RG.Variety.entries.map { Opt(it.label, it.hint) }, input.variety.ordinal) { apply(input.copy(variety = RG.Variety.entries[it])) }
        "goal" -> Choose("Objetivo", { dialog = null }, RG.Goal.entries.map { Opt(it.label, it.hint) }, input.goal.ordinal) { apply(input.copy(goal = RG.Goal.entries[it]), restart = true) }
        "days" -> Choose("Frequência", { dialog = null }, (2..6).map { Opt("$it dias por semana", RG.splitsFor(it).joinToString(" ou ") { s -> s.label }) }, input.days - 2) {
            apply(input.copy(days = it + 2, split = 0), restart = true)
        }
        "split" -> {
            val splits = RG.splitsFor(input.days)
            Choose("Tipo de divisão", { dialog = null }, splits.map { Opt(it.label, it.hint) }, input.split) { apply(input.copy(split = it), restart = true) }
        }
        "injuries" -> MultiChoose("Lesões", { dialog = null }, "O Trainer evita exercícios que costumam forçar essas regiões.", RG.Injury.entries.map { it.label }, input.injuries.map { it.ordinal }.toSet()) { sel ->
            apply(input.copy(injuries = sel.map { RG.Injury.entries[it] }.toSet()))
        }
        "excluded" -> ExcludedDialog(
            vm, input.excluded, onDismiss = { dialog = null },
            onSave = { apply(input.copy(excluded = it)) },
        )
    }

    when (confirm) {
        "restart" -> ConfirmDialog(
            "Reiniciar programa?", "Volta para a semana 1. Os treinos e o histórico continuam iguais.", "Reiniciar",
            onDismiss = { confirm = null }, onConfirm = { confirm = null; vm.restartPlan() },
        )
        "delete" -> ConfirmDialog(
            "Excluir programa?", "As rotinas deste programa serão apagadas. Seu histórico de treinos continua.", "Excluir",
            onDismiss = { confirm = null }, onConfirm = { confirm = null; vm.deletePlan(); onBack() },
        )
    }
}


@Composable
private fun Header(text: String) {
    Text(
        text.uppercase(), Modifier.padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 6.dp),
        style = Rotulo, color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun SettingRow(
    icon: ImageVector, title: String, value: String, danger: Boolean = false,
    trailing: (@Composable () -> Unit)? = null, onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
        Icon(icon, null, tint = if (danger) color else MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.size(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = color)
            Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
        }
        if (trailing != null) trailing()
        else if (!danger) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    HorizontalDivider(Modifier.padding(start = 56.dp), color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun Choose(title: String, onClose: () -> Unit, options: List<Opt>, selected: Int, onPick: (Int) -> Unit) {
    AlertDialog(
        onDismissRequest = { onClose() },
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                options.forEachIndexed { i, o ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onClose(); if (i != selected) onPick(i) }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = i == selected, onClick = { onClose(); if (i != selected) onPick(i) })
                        Column {
                            Text(o.label, style = MaterialTheme.typography.bodyLarge)
                            if (o.hint.isNotBlank()) Text(o.hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onClose() }) { Text("Fechar") } },
    )
}

@Composable
private fun MultiChoose(title: String, onClose: () -> Unit, text: String, options: List<String>, selected: Set<Int>, onSave: (Set<Int>) -> Unit) {
    val sel = remember { mutableStateListOf<Int>().apply { addAll(selected) } }
    AlertDialog(
        onDismissRequest = { onClose() },
        title = { Text(title) },
        text = {
            Column {
                Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                options.forEachIndexed { i, o ->
                    Row(
                        Modifier.fillMaxWidth().clickable { if (i in sel) sel.remove(i) else sel.add(i) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = i in sel, onCheckedChange = { if (it) sel.add(i) else sel.remove(i) })
                        Text(o)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onClose(); if (sel.toSet() != selected) onSave(sel.toSet()) }) { Text("Salvar") } },
        dismissButton = { TextButton(onClick = { onClose() }) { Text("Cancelar") } },
    )
}

@Composable
private fun ExcludedDialog(vm: MainViewModel, excluded: Set<String>, onDismiss: () -> Unit, onSave: (Set<String>) -> Unit) {
    val exercises by vm.exercises.collectAsStateWithLifecycle()
    val sel = remember { mutableStateListOf<String>().apply { addAll(excluded) } }
    var picking by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Exercícios excluídos") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "O Trainer nunca vai colocar estes exercícios no seu programa.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.size(8.dp))
                if (sel.isEmpty()) Text("Nenhum.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                sel.forEach { key ->
                    val name = exercises.firstOrNull { RG.normalize(it.name) == key }?.name ?: key
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(name, Modifier.weight(1f))
                        IconButton(onClick = { sel.remove(key) }) { Icon(Icons.Default.Close, "Remover", tint = Color(0xFFFF6B6B)) }
                    }
                }
                TextButton(onClick = { picking = true }) { Text("Adicionar exercício") }
            }
        },
        confirmButton = { TextButton(onClick = { onDismiss(); onSave(sel.toSet()) }) { Text("Salvar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
    if (picking) ExercisePickerDialog(
        exercises = exercises, multiSelect = true,
        onDismiss = { picking = false },
        onConfirm = { ids ->
            picking = false
            exercises.filter { it.id in ids }.forEach { val k = RG.normalize(it.name); if (k !in sel) sel.add(k) }
        },
        onCreate = { name, g, cb -> vm.createExercise(name, g, cb) },
    )
}
