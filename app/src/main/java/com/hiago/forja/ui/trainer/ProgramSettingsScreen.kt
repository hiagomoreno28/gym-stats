package com.hiago.forja.ui.trainer

import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsRun
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Healing
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material.icons.outlined.ViewWeek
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hiago.forja.MainViewModel
import com.hiago.forja.generator.RoutineGenerator as RG
import com.hiago.forja.ui.components.BackHeader
import com.hiago.forja.ui.components.CheckMark
import com.hiago.forja.ui.components.Chevron
import com.hiago.forja.ui.components.ChoiceRow
import com.hiago.forja.ui.components.ConfirmDialog
import com.hiago.forja.ui.components.ExercisePickerDialog
import com.hiago.forja.ui.components.ExerciseRow
import com.hiago.forja.ui.components.ForjaSheet
import com.hiago.forja.ui.components.ForjaSwitch
import com.hiago.forja.ui.components.GradientButton
import com.hiago.forja.ui.components.Hint
import com.hiago.forja.ui.components.ListCard
import com.hiago.forja.ui.components.OptionRow
import com.hiago.forja.ui.components.RowDivider
import com.hiago.forja.ui.components.SecondaryButton
import com.hiago.forja.ui.components.SectionTitle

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

    Scaffold(topBar = { BackHeader("Configurações do programa", onBack) }) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
            if (p == null) {
                Text("Nenhum programa ativo", style = MaterialTheme.typography.titleLarge)
                Hint("Monte um para o Trainer acompanhar seus treinos.", Modifier.padding(top = 4.dp, bottom = 16.dp))
                GradientButton("Montar um programa", openNew, Modifier.fillMaxWidth())
                return@Scaffold
            }
            val split = RG.splitsFor(input.days).getOrNull(input.split)

            SectionTitle("Ajustar meu programa", first = true) { if (busy) Hint("Atualizando…") }
            ListCard {
                SettingRow(Icons.Outlined.Speed, "Nível", input.level.label) { dialog = "level" }
                RowDivider()
                SettingRow(Icons.Outlined.FitnessCenter, "Equipamento", input.equip.label) { dialog = "equip" }
                RowDivider()
                SettingRow(Icons.Outlined.TrackChanges, "Grupo muscular de foco", if (input.focus == RG.Focus.NONE) "Sem foco" else input.focus.label) { dialog = "focus" }
                RowDivider()
                SettingRow(Icons.Outlined.Schedule, "Duração do treino", input.time.label) { dialog = "time" }
                RowDivider()
                SettingRow(Icons.Outlined.Timer, "Descanso entre séries", input.rest.label) { dialog = "rest" }
                RowDivider()
                SettingRow(Icons.Outlined.Shuffle, "Variedade do programa", input.variety.label) { dialog = "variety" }
                RowDivider()
                OptionRow(
                    Icons.AutoMirrored.Outlined.DirectionsRun, "Cardio", if (input.cardio) "10 min no fim de cada treino" else "Desligado",
                    onClick = { apply(input.copy(cardio = !input.cardio)) },
                ) { ForjaSwitch(input.cardio, { apply(input.copy(cardio = it)) }, "Cardio") }
                RowDivider()
                val names = exercises.filter { RG.normalize(it.name) in input.excluded }.map { it.name }
                SettingRow(Icons.Outlined.Block, "Exercícios excluídos", if (names.isEmpty()) "Nenhum" else names.first() + if (names.size > 1) " e mais ${names.size - 1}" else "") { dialog = "excluded" }
                RowDivider()
                SettingRow(Icons.Outlined.Healing, "Lesões", if (input.injuries.isEmpty()) "Nenhuma" else input.injuries.joinToString { it.label }) { dialog = "injuries" }
            }

            SectionTitle("Começar um programa novo")
            ListCard {
                SettingRow(Icons.Outlined.ViewWeek, "Tipo de divisão", split?.label ?: p.split) { dialog = "split" }
                RowDivider()
                SettingRow(Icons.Outlined.Flag, "Objetivo", input.goal.label) { dialog = "goal" }
                RowDivider()
                SettingRow(Icons.Outlined.CalendarMonth, "Frequência", "${input.days} por semana") { dialog = "days" }
                RowDivider()
                SettingRow(Icons.Outlined.Refresh, "Reiniciar programa", "Volta para a semana 1") { confirm = "restart" }
                RowDivider()
                SettingRow(Icons.Outlined.StopCircle, "Encerrar plano", "As rotinas continuam salvas") { confirm = "end" }
                RowDivider()
                OptionRow(Icons.Outlined.Delete, "Excluir programa", "Apaga o programa e as rotinas dele", danger = true, onClick = { confirm = "delete" })
            }

            SectionTitle("Sobre o Trainer")
            ListCard { SettingRow(Icons.AutoMirrored.Outlined.MenuBook, "Como o Trainer decide", "A ciência por trás de cada escolha", openScience) }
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
            "Reiniciar programa?", "Volta para a semana 1. Os treinos e o histórico continuam iguais.", "Reiniciar", danger = false,
            onDismiss = { confirm = null }, onConfirm = { confirm = null; vm.restartPlan() },
        )
        "end" -> ConfirmDialog(
            "Encerrar plano?", "As rotinas continuam salvas na aba Treino. Só o acompanhamento do Trainer é encerrado.", "Encerrar",
            onDismiss = { confirm = null }, onConfirm = { confirm = null; vm.endPlan(); onBack() },
        )
        "delete" -> ConfirmDialog(
            "Excluir programa?", "As rotinas deste programa serão apagadas. Seu histórico de treinos continua.", "Excluir",
            onDismiss = { confirm = null }, onConfirm = { confirm = null; vm.deletePlan(); onBack() },
        )
    }
}

@Composable
private fun SettingRow(icon: ImageVector, title: String, value: String, onClick: () -> Unit) = OptionRow(icon, title, value, onClick) { Chevron() }

@Composable
private fun Choose(title: String, onClose: () -> Unit, options: List<Opt>, selected: Int, onPick: (Int) -> Unit) {
    ForjaSheet(title, onClose) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            options.forEachIndexed { i, o ->
                if (i > 0) RowDivider()
                ChoiceRow(o.label, o.hint, i == selected) { onClose(); if (i != selected) onPick(i) }
            }
        }
    }
}

@Composable
private fun MultiChoose(title: String, onClose: () -> Unit, text: String, options: List<String>, selected: Set<Int>, onSave: (Set<Int>) -> Unit) {
    val sel = remember { mutableStateListOf<Int>().apply { addAll(selected) } }
    ForjaSheet(title, onClose) {
        Hint(text, Modifier.padding(bottom = 6.dp))
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            options.forEachIndexed { i, o ->
                if (i > 0) RowDivider()
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 52.dp).toggleable(i in sel, role = Role.Checkbox) { if (it) sel.add(i) else sel.remove(i) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(o, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    CheckMark(i in sel)
                }
            }
        }
        GradientButton("Salvar", { onClose(); if (sel.toSet() != selected) onSave(sel.toSet()) }, Modifier.fillMaxWidth().padding(top = 12.dp))
    }
}

@Composable
private fun ExcludedDialog(vm: MainViewModel, excluded: Set<String>, onDismiss: () -> Unit, onSave: (Set<String>) -> Unit) {
    val exercises by vm.exercises.collectAsStateWithLifecycle()
    val sel = remember { mutableStateListOf<String>().apply { addAll(excluded) } }
    var picking by remember { mutableStateOf(false) }
    ForjaSheet("Exercícios excluídos", onDismiss) {
        Hint("O Trainer nunca coloca estes exercícios no seu programa.", Modifier.padding(bottom = 6.dp))
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            sel.forEach { key ->
                val e = exercises.firstOrNull { RG.normalize(it.name) == key }
                ExerciseRow(e?.name ?: key, e?.muscleGroup ?: "Outros", e?.muscleGroup.orEmpty()) {
                    IconButton(onClick = { sel.remove(key) }) { Icon(Icons.Default.Close, "Tirar ${e?.name ?: key} da lista", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                RowDivider()
            }
        }
        SecondaryButton("Adicionar exercício", { picking = true }, Modifier.fillMaxWidth().padding(top = 12.dp), Icons.Default.Add)
        GradientButton("Salvar", { onDismiss(); onSave(sel.toSet()) }, Modifier.fillMaxWidth().padding(top = 8.dp))
    }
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
