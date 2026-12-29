package com.hiago.forja.ui.stats

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hiago.forja.MainViewModel
import com.hiago.forja.data.RecordType
import com.hiago.forja.fmtDayMonth
import com.hiago.forja.fmtKg
import com.hiago.forja.fmtVolume
import com.hiago.forja.ui.components.BackHeader
import com.hiago.forja.ui.components.ChipRow
import com.hiago.forja.ui.components.ExerciseRow
import com.hiago.forja.ui.components.Hint
import com.hiago.forja.ui.components.LinkButton
import com.hiago.forja.ui.components.ListCardItem
import com.hiago.forja.ui.components.SectionTitle
import com.hiago.forja.ui.components.telaEstreita
import com.hiago.forja.ui.exercises.StallCard
import com.hiago.forja.ui.theme.NumeroGrande
import com.hiago.forja.ui.theme.Ouro

private fun fmtRecord(type: RecordType, v: Double) = when (type) {
    RecordType.SET_VOLUME -> fmtVolume(v)
    else -> "${fmtKg(Math.round(v * 10) / 10.0)} kg"
}

/** Recordes com data (os mais recentes primeiro), melhores marcas por exercício e exercícios estagnados. */
@Composable
fun RecordsScreen(vm: MainViewModel, onBack: () -> Unit, openExercise: (Long) -> Unit, openWorkout: (Long) -> Unit) {
    val days by vm.workoutDays.collectAsStateWithLifecycle()
    val overview by produceState<MainViewModel.ProgressOverview?>(null, days) { value = vm.progressOverview() }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var showAll by remember { mutableStateOf(false) }

    val exercises by vm.exercises.collectAsStateWithLifecycle()
    val groupOf = remember(exercises) { exercises.associate { it.id to it.muscleGroup } }

    Scaffold(topBar = { BackHeader("Recordes", onBack) }) { pad ->
        val o = overview
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
            if (o == null) {
                item { Hint("Calculando…") }
                return@LazyColumn
            }
            item { ChipRow(listOf("Recentes", "Por exercício"), tab, { tab = it }, Modifier.padding(bottom = 12.dp)) }
            if (tab == 0) {
                val events = o.events.asReversed()
                val shown = if (showAll) events else events.take(RECENT)
                val more = events.size > RECENT
                if (events.isEmpty()) item { Hint("Ainda sem recordes. Eles aparecem quando você supera uma marca de um exercício que já fez antes.") }
                itemsIndexed(shown, key = { _, it -> "ev-${it.workoutId}-${it.exerciseId}-${it.type}" }) { i, ev ->
                    ListCardItem(i == 0, i == shown.lastIndex && !more) {
                        ExerciseRow(
                            ev.exerciseName, groupOf[ev.exerciseId] ?: "Outros", "${ev.type.label} · ${fmtDayMonth(ev.date)}",
                            onClick = { openWorkout(ev.workoutId) },
                        ) {
                            Column(horizontalAlignment = Alignment.End) {
                                Text(fmtRecord(ev.type, ev.value), style = NumeroGrande.copy(fontSize = 20.sp, lineHeight = 24.sp), color = Ouro)
                                Hint("antes ${fmtRecord(ev.type, ev.previous).removeSuffix(" kg")}")
                            }
                        }
                    }
                }
                if (more) item {
                    ListCardItem(first = false, last = true) {
                        LinkButton(if (showAll) "Mostrar menos" else "Ver todos (${events.size})", { showAll = !showAll }, Modifier.fillMaxWidth())
                    }
                }
                if (o.stalls.isNotEmpty()) {
                    item {
                        SectionTitle("Estagnados")
                        Hint("Sem superar o 1RM há pelo menos 3 treinos e 3 semanas.", Modifier.padding(bottom = 10.dp))
                    }
                    items(o.stalls, key = { "stall-${it.exerciseId}" }) { s -> StallCard(s, Modifier.padding(bottom = 8.dp)) { openExercise(s.exerciseId) } }
                }
            } else {
                if (o.bests.isEmpty()) item { Hint("Suas melhores marcas aparecem aqui depois do primeiro treino.") }
                itemsIndexed(o.bests, key = { _, it -> "best-${it.exerciseId}" }) { i, b ->
                    ListCardItem(i == 0, i == o.bests.lastIndex) {
                        ExerciseRow(b.exerciseName, groupOf[b.exerciseId] ?: "Outros", "", onClick = { openExercise(b.exerciseId) }, extra = {
                            BestLine("Maior carga", "${fmtKg(b.bestKg)} kg", b.bestKgDate)
                            BestLine(if (telaEstreita) "1RM est." else "1RM estimado", "${fmtKg(Math.round(b.best1rm * 10) / 10.0)} kg", b.best1rmDate)
                            BestLine("Melhor série", b.bestSetText, b.bestSetDate)
                        })
                    }
                }
            }
        }
    }
}

private const val RECENT = 12

@Composable
private fun BestLine(label: String, value: String, date: Long) {
    Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Hint(label, Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.titleSmall)
        Hint(fmtDayMonth(date), Modifier.width(78.dp), align = TextAlign.End)
    }
}
