package com.hiago.forja.ui.generator

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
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
import com.hiago.forja.ui.components.GradientButton
import com.hiago.forja.ui.components.SectionTitle
import com.hiago.forja.ui.demo.ExerciseThumb
import com.hiago.forja.ui.theme.BordaCard
import com.hiago.forja.ui.theme.Rotulo

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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
    var saving by remember { mutableStateOf(false) }

    val input = RoutineGenerator.Input(goal, days, split, time, equip, focus)
    var plan by remember(input, known) {
        mutableStateOf(known?.let { RoutineGenerator.generate(input, it) } ?: emptyList())
    }
    val splits = RoutineGenerator.splitsFor(days)

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } },
                title = { Text("Gerar rotinas") },
            )
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                Column(Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp)) {
                    GradientButton(
                        if (plan.size == 1) "Salvar 1 rotina" else "Salvar ${plan.size} rotinas",
                        {
                            saving = true
                            vm.saveGenerated(plan, input) { n ->
                                Toast.makeText(ctx, "Plano criado com $n rotinas", Toast.LENGTH_SHORT).show()
                                onSaved()
                            }
                        },
                        Modifier.fillMaxWidth(), Icons.Default.AutoAwesome, enabled = plan.isNotEmpty() && !saving,
                    )
                }
            }
        },
    ) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(16.dp)) {
            item {
                Text(
                    "Escolha como você treina e o Forja monta a divisão, os exercícios, as séries e as repetições. " +
                        "Ele prefere os exercícios que você já faz. Depois de salvar, dá para editar cada rotina normalmente.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
                SectionTitle("Objetivo")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Goal.entries.forEach { g -> FilterChip(goal == g, { goal = g }, label = { Text(g.label) }) }
                }
                Hint(goal.hint)

                SectionTitle("Dias por semana")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (2..6).forEach { d -> FilterChip(days == d, { days = d; split = 0 }, label = { Text("$d dias") }) }
                }

                SectionTitle("Divisão")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    splits.forEachIndexed { i, s -> FilterChip(split == i, { split = i }, label = { Text(s.label) }) }
                }
                Hint(splits.getOrNull(split)?.hint ?: "")

                SectionTitle("Tempo por treino")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Time.entries.forEach { t -> FilterChip(time == t, { time = t }, label = { Text(t.label) }) }
                }

                SectionTitle("Equipamento")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Equip.entries.forEach { e -> FilterChip(equip == e, { equip = e }, label = { Text(e.label) }) }
                }

                SectionTitle("Prioridade")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Focus.entries.forEach { f -> FilterChip(focus == f, { focus = f }, label = { Text(f.label) }) }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    SectionTitle("Sua divisão", Modifier.weight(1f))
                    TextButton(onClick = {
                        plan = plan.map { d -> d.copy(items = d.items.map { it.copy(index = it.index + (0..2).random()) }) }
                    }) {
                        Icon(Icons.Default.Casino, null, Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Variar")
                    }
                }
                if (known == null) Text("Carregando seus exercícios…", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            itemsIndexed(plan, key = { i, d -> "$i-${d.name}" }) { di, d ->
                DayCard(d) { ii ->
                    plan = plan.mapIndexed { i, day ->
                        if (i != di) day else day.copy(items = day.items.mapIndexed { j, it -> if (j == ii) it.copy(index = it.index + 1) else it })
                    }
                }
                Spacer(Modifier.size(12.dp))
            }
        }
    }
}

@Composable
private fun Hint(text: String) {
    if (text.isNotBlank()) Text(
        text, Modifier.padding(top = 6.dp),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun DayCard(d: RoutineGenerator.Day, onSwap: (Int) -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer), border = BordaCard) {
        Column(Modifier.padding(vertical = 12.dp)) {
            Column(Modifier.padding(horizontal = 16.dp)) {
                Text(d.name, style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp))
                Text(d.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.size(6.dp))
            d.items.forEachIndexed { i, item ->
                if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                val c = item.choice
                Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    ExerciseThumb(c.name, c.group, 40.dp)
                    Spacer(Modifier.size(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(c.name, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "${item.sets} × ${item.reps}" + if (item.warmup > 0) "  ·  ${item.warmup} aquec." else "",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary,
                            )
                            if (c.existingId == null) {
                                Spacer(Modifier.size(8.dp))
                                Text(
                                    "NOVO", style = Rotulo.copy(fontSize = 9.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(4.dp))
                                        .padding(horizontal = 5.dp, vertical = 1.dp),
                                )
                            }
                        }
                    }
                    if (item.choices.size > 1) IconButton(onClick = { onSwap(i) }) {
                        Icon(Icons.Default.SwapHoriz, "Trocar exercício", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
