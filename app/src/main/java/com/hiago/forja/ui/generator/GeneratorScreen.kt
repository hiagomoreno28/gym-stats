package com.hiago.forja.ui.generator

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hiago.forja.MainViewModel
import com.hiago.forja.generator.RoutineGenerator
import com.hiago.forja.generator.RoutineGenerator.Equip
import com.hiago.forja.generator.RoutineGenerator.Focus
import com.hiago.forja.generator.RoutineGenerator.Goal
import com.hiago.forja.generator.RoutineGenerator.Time
import com.hiago.forja.ui.components.BackHeader
import com.hiago.forja.ui.components.BottomActions
import com.hiago.forja.ui.components.Chevron
import com.hiago.forja.ui.components.ChipFlow
import com.hiago.forja.ui.components.ChoiceRow
import com.hiago.forja.ui.components.ExerciseRow
import com.hiago.forja.ui.components.ForjaCard
import com.hiago.forja.ui.components.ForjaSheet
import com.hiago.forja.ui.components.GradientButton
import com.hiago.forja.ui.components.Hint
import com.hiago.forja.ui.components.LinkButton
import com.hiago.forja.ui.components.ListCard
import com.hiago.forja.ui.components.OptionRow
import com.hiago.forja.ui.components.RowDivider
import com.hiago.forja.ui.components.SectionTitle

@Composable
fun GeneratorScreen(vm: MainViewModel, onBack: () -> Unit, onSaved: () -> Unit) {
    val ctx = LocalContext.current
    val known by produceState<List<RoutineGenerator.Known>?>(null) { value = vm.generatorKnown() }
    var goal by remember { mutableStateOf(Goal.HYPERTROPHY) }
    var days by remember { mutableIntStateOf(4) }
    var split by remember { mutableIntStateOf(0) }
    var time by remember { mutableStateOf(Time.MEDIUM) }
    var equip by remember { mutableStateOf(Equip.GYM) }
    var focus by remember { mutableStateOf(Focus.NONE) }
    var sheet by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    val input = RoutineGenerator.Input(goal, days, split, time, equip, focus)
    var plan by remember(input, known) {
        mutableStateOf(known?.let { RoutineGenerator.generate(input, it) } ?: emptyList())
    }
    val splits = RoutineGenerator.splitsFor(days)

    Scaffold(
        topBar = { BackHeader("Montar plano", onBack) },
        bottomBar = {
            BottomActions {
                GradientButton(
                    if (plan.size == 1) "Salvar 1 rotina" else "Salvar ${plan.size} rotinas",
                    {
                        saving = true
                        vm.saveGenerated(plan, input) { n ->
                            Toast.makeText(ctx, "Plano criado com $n rotinas", Toast.LENGTH_SHORT).show()
                            onSaved()
                        }
                    },
                    Modifier.fillMaxWidth(), enabled = plan.isNotEmpty() && !saving,
                )
            }
        },
    ) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                SectionTitle("Objetivo", first = true)
                ChipFlow(Goal.entries.map { it.label }, goal.ordinal, { goal = Goal.entries[it] })
                Hint(goal.hint, Modifier.padding(top = 8.dp))

                SectionTitle("Dias por semana")
                ChipFlow((2..6).map { "$it" }, days - 2, { days = it + 2; split = 0 })

                SectionTitle("Divisão")
                ChipFlow(splits.map { it.label }, split, { split = it })
                Hint(splits.getOrNull(split)?.hint.orEmpty(), Modifier.padding(top = 8.dp))

                SectionTitle("Prioridade")
                ChipFlow(Focus.entries.map { it.label }, focus.ordinal, { focus = Focus.entries[it] })

                SectionTitle("Mais opções")
                ListCard {
                    OptionRow(Icons.Outlined.Schedule, "Tempo por treino", time.label, onClick = { sheet = "time" }) { Chevron() }
                    RowDivider()
                    OptionRow(Icons.Outlined.FitnessCenter, "Equipamento", equip.label, onClick = { sheet = "equip" }) { Chevron() }
                }

                SectionTitle("Sua divisão") {
                    LinkButton("Variar", {
                        plan = plan.map { d -> d.copy(items = d.items.map { it.copy(index = it.index + (0..2).random()) }) }
                    }, icon = Icons.Default.Shuffle)
                }
                if (known == null) Hint("Carregando seus exercícios…")
            }
            itemsIndexed(plan, key = { i, d -> "$i-${d.name}" }) { di, d ->
                DayCard(d) { ii ->
                    plan = plan.mapIndexed { i, day ->
                        if (i != di) day else day.copy(items = day.items.mapIndexed { j, it -> if (j == ii) it.copy(index = it.index + 1) else it })
                    }
                }
            }
        }
    }

    when (sheet) {
        "time" -> ForjaSheet("Tempo por treino", { sheet = null }) {
            Time.entries.forEach { t -> ChoiceRow(t.label, "${t.exercises} exercícios por treino", t == time) { time = t; sheet = null } }
        }
        "equip" -> ForjaSheet("Equipamento", { sheet = null }) {
            Equip.entries.forEach { e -> ChoiceRow(e.label, selected = e == equip) { equip = e; sheet = null } }
        }
    }
}

@Composable
private fun DayCard(d: RoutineGenerator.Day, onSwap: (Int) -> Unit) {
    ForjaCard(padding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp)) {
        Text(d.name, style = MaterialTheme.typography.titleLarge.copy(fontSize = 21.sp, lineHeight = 25.sp))
        Hint(d.subtitle, Modifier.padding(bottom = 8.dp))
        d.items.forEachIndexed { i, item ->
            RowDivider()
            val c = item.choice
            val sub = listOfNotNull(
                "${item.sets} × ${item.reps}",
                if (item.warmup > 0) "${item.warmup} ${if (item.warmup == 1) "aquecimento" else "aquecimentos"}" else null,
                if (c.existingId == null) "novo para você" else null,
            ).joinToString(" · ")
            ExerciseRow(c.name, c.group, sub) {
                if (item.choices.size > 1) IconButton(onClick = { onSwap(i) }) {
                    Icon(Icons.Default.SwapHoriz, "Trocar ${c.name}", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
