package com.hiago.forja.ui.body

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hiago.forja.MainViewModel
import com.hiago.forja.data.BodyLog
import com.hiago.forja.fmtDate
import com.hiago.forja.fmtDay
import com.hiago.forja.fmtShort
import com.hiago.forja.toLocalDate
import com.hiago.forja.ui.components.BackHeader
import com.hiago.forja.ui.components.Chevron
import com.hiago.forja.ui.components.ChipRow
import com.hiago.forja.ui.components.DangerButton
import com.hiago.forja.ui.components.Delta
import com.hiago.forja.ui.components.ForjaCard
import com.hiago.forja.ui.components.ForjaField
import com.hiago.forja.ui.components.ForjaSheet
import com.hiago.forja.ui.components.GradientButton
import com.hiago.forja.ui.components.Hint
import com.hiago.forja.ui.components.LineChart
import com.hiago.forja.ui.components.LinkButton
import com.hiago.forja.ui.components.ListCardItem
import com.hiago.forja.ui.components.PeriodPicker
import com.hiago.forja.ui.components.SecondaryButton
import com.hiago.forja.ui.components.SectionTitle
import com.hiago.forja.ui.components.StatTile
import com.hiago.forja.ui.components.TextRow
import com.hiago.forja.ui.demo.ARM
import com.hiago.forja.ui.demo.THIGH
import com.hiago.forja.ui.theme.Laranja
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale
import kotlin.math.abs

/** Medida que pode ser vista no gráfico. */
enum class BodyMetric(val label: String, val unit: String, val get: (BodyLog) -> Double?) {
    WEIGHT("Peso", "kg", { it.weightKg }),
    FAT("Gordura", "%", { it.bodyFat }),
    LEAN("Massa magra", "kg", { b -> b.weightKg?.let { w -> b.bodyFat?.let { w * (1 - it / 100) } } }),
    WAIST("Cintura", "cm", { it.waist }),
    CHEST("Peito", "cm", { it.chest }),
    ARM("Braço", "cm", { it.arm }),
    THIGH("Coxa", "cm", { it.thigh }),
    HIP("Quadril", "cm", { it.hip }),
}

fun fmt1(v: Double): String = String.format(Locale("pt", "BR"), "%.1f", v).removeSuffix(",0")

private val ranges = listOf(30 to "1 mês", 90 to "3 meses", 180 to "6 meses", 365 to "1 ano", 0 to "Tudo")

/** Valor mais recente e quanto mudou desde ~[days] dias atrás. */
fun latestAndChange(logs: List<BodyLog>, metric: BodyMetric, days: Int = 30): Pair<Double, Double?>? {
    val pts = logs.mapNotNull { l -> metric.get(l)?.let { l.date to it } }
    val last = pts.lastOrNull() ?: return null
    val cutoff = last.first - days * 86_400_000L
    val base = pts.lastOrNull { it.first <= cutoff } ?: pts.firstOrNull { it.first >= cutoff }?.takeIf { it != last }
    return last.second to base?.let { last.second - it.second }
}

@Composable
fun BodyScreen(vm: MainViewModel, onBack: () -> Unit) {
    val logs by vm.bodyLogs.collectAsStateWithLifecycle()
    var metric by rememberSaveable { mutableStateOf(BodyMetric.WEIGHT) }
    var rangeIdx by rememberSaveable { mutableIntStateOf(2) }
    var editing by remember { mutableStateOf<BodyLog?>(null) }
    var creating by remember { mutableStateOf(false) }

    val days = ranges[rangeIdx].first
    val cutoff = if (days == 0) Long.MIN_VALUE else System.currentTimeMillis() - days * 86_400_000L
    val pts = logs.filter { it.date >= cutoff }.mapNotNull { l -> metric.get(l)?.let { l.date to it } }
    val weight = latestAndChange(logs, BodyMetric.WEIGHT)
    val fat = latestAndChange(logs, BodyMetric.FAT)
    val lean = latestAndChange(logs, BodyMetric.LEAN)

    Scaffold(
        topBar = {
            BackHeader("Corpo", onBack) {
                if (logs.isNotEmpty()) IconButton(onClick = { creating = true }) { Icon(Icons.Default.Add, "Novo registro", tint = Laranja) }
            }
        },
    ) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
            if (logs.isEmpty()) {
                item {
                    Text("Nenhum registro ainda", style = MaterialTheme.typography.titleLarge)
                    Hint("Anote seu peso e, se quiser, gordura e medidas. Nenhum campo é obrigatório.", Modifier.padding(top = 4.dp, bottom = 16.dp))
                    GradientButton("Fazer o primeiro registro", { creating = true }, Modifier.fillMaxWidth())
                }
                return@LazyColumn
            }
            item {
                Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChangeTile("Peso", weight, " kg", upIsGood = null, Modifier.weight(1f).fillMaxHeight())
                    ChangeTile("Gordura", fat, "%", upIsGood = false, Modifier.weight(1f).fillMaxHeight())
                    ChangeTile("Massa magra", lean, " kg", upIsGood = true, Modifier.weight(1f).fillMaxHeight())
                }
                Hint("Variação dos últimos 30 dias", Modifier.padding(top = 8.dp))
                SectionTitle("Evolução") { PeriodPicker(ranges.map { it.second }, rangeIdx) { rangeIdx = it } }
                ChipRow(BodyMetric.entries.map { it.label }, metric.ordinal, { metric = BodyMetric.entries[it] })
                ForjaCard(Modifier.padding(top = 10.dp)) {
                    LineChart(
                        values = pts.map { it.second },
                        startLabel = pts.firstOrNull()?.let { fmtShort(it.first.toLocalDate()) } ?: "",
                        endLabel = pts.lastOrNull()?.let { fmtShort(it.first.toLocalDate()) } ?: "",
                        valueLabel = { "${fmt1(it)} ${metric.unit}" },
                    )
                    if (pts.size >= 2) Text(
                        "${signed(pts.last().second - pts.first().second)} ${metric.unit} no período",
                        Modifier.padding(top = 10.dp), style = MaterialTheme.typography.bodyMedium,
                    )
                    if (metric == BodyMetric.LEAN) Hint("Peso sem a gordura. Só aparece nos registros com os dois valores.", Modifier.padding(top = 4.dp))
                }
                SectionTitle("Registros")
            }
            val recent = logs.reversed()
            itemsIndexed(recent, key = { _, l -> l.id }) { i, l ->
                ListCardItem(i == 0, i == recent.lastIndex) {
                    TextRow(fmtDay(l.date), listOf(summary(l), l.notes).filter { it.isNotBlank() }.joinToString("\n").ifBlank { "–" }, { editing = l }) { Chevron() }
                }
            }
        }
    }

    if (creating) BodyLogDialog(null, onDismiss = { creating = false }, onSave = { creating = false; vm.saveBodyLog(it) }, onDelete = null)
    editing?.let { l ->
        BodyLogDialog(
            l, onDismiss = { editing = null },
            onSave = { editing = null; vm.saveBodyLog(it) },
            onDelete = { editing = null; vm.deleteBodyLog(l.id) },
        )
    }
}

private fun summary(l: BodyLog): String = listOfNotNull(
    l.weightKg?.let { "${fmt1(it)} kg" },
    l.bodyFat?.let { "${fmt1(it)}% gordura" },
    l.waist?.let { "cintura ${fmt1(it)}" },
    l.chest?.let { "peito ${fmt1(it)}" },
    l.arm?.let { "braço ${fmt1(it)}" },
    l.thigh?.let { "coxa ${fmt1(it)}" },
    l.hip?.let { "quadril ${fmt1(it)}" },
).joinToString(" · ")

private fun signed(d: Double) = (if (d > 0) "+" else if (d < 0) "−" else "") + fmt1(abs(d))

@Composable
private fun ChangeTile(label: String, data: Pair<Double, Double?>?, unit: String, upIsGood: Boolean?, modifier: Modifier) =
    StatTile(label, data?.let { "${fmt1(it.first)}$unit" } ?: "–", modifier, data?.second?.let { d -> Delta.of(d, upIsGood) { "${fmt1(it)}$unit" } })

/** Data salva ao meio-dia local, para não "pular" de dia com fuso horário. */
private fun noon(date: LocalDate) = date.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BodyLogDialog(initial: BodyLog?, onDismiss: () -> Unit, onSave: (BodyLog) -> Unit, onDelete: (() -> Unit)?) {
    var date by remember { mutableStateOf(initial?.date?.toLocalDate() ?: LocalDate.now()) }
    var pickDate by remember { mutableStateOf(false) }
    fun s(v: Double?) = v?.let { fmt1(it) } ?: ""
    var weight by remember { mutableStateOf(s(initial?.weightKg)) }
    var fat by remember { mutableStateOf(s(initial?.bodyFat)) }
    var waist by remember { mutableStateOf(s(initial?.waist)) }
    var chest by remember { mutableStateOf(s(initial?.chest)) }
    var arm by remember { mutableStateOf(s(initial?.arm)) }
    var thigh by remember { mutableStateOf(s(initial?.thigh)) }
    var hip by remember { mutableStateOf(s(initial?.hip)) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    fun num(t: String) = t.replace(',', '.').trim().toDoubleOrNull()

    ForjaSheet(if (initial == null) "Novo registro" else "Editar registro", onDismiss) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SecondaryButton(fmtDate(noon(date)), { pickDate = true }, Modifier.fillMaxWidth(), Icons.Outlined.CalendarMonth)
            FieldPair { NumField("Peso (kg)", weight, Modifier.weight(1f)) { weight = it }; NumField("Gordura (%)", fat, Modifier.weight(1f)) { fat = it } }
            FieldPair { NumField("Cintura (cm)", waist, Modifier.weight(1f)) { waist = it }; NumField("Peito (cm)", chest, Modifier.weight(1f)) { chest = it } }
            FieldPair { NumField("Braço (cm)", arm, Modifier.weight(1f)) { arm = it }; NumField("Coxa (cm)", thigh, Modifier.weight(1f)) { thigh = it } }
            FieldPair { NumField("Quadril (cm)", hip, Modifier.weight(1f)) { hip = it }; ForjaField("Anotações", notes, { notes = it }, Modifier.weight(1f)) }
            Hint("Preencha só o que tiver.")
        }
        val filled = listOf(weight, fat, waist, chest, arm, thigh, hip).any { num(it) != null } || notes.isNotBlank()
        GradientButton(
            "Salvar",
            {
                onSave(
                    BodyLog(
                        id = initial?.id ?: 0, date = noon(date),
                        weightKg = num(weight), bodyFat = num(fat), waist = num(waist), chest = num(chest),
                        arm = num(arm), thigh = num(thigh), hip = num(hip), notes = notes.trim(),
                    ),
                )
            },
            Modifier.fillMaxWidth().padding(top = 12.dp), enabled = filled,
        )
        if (onDelete != null) DangerButton("Apagar registro", onDelete, Modifier.fillMaxWidth().padding(top = 4.dp))
    }

    if (pickDate) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                LinkButton("Escolher", {
                    state.selectedDateMillis?.let { date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                    pickDate = false
                })
            },
            dismissButton = { LinkButton("Cancelar", { pickDate = false }) },
        ) { DatePicker(state) }
    }
}

@Composable
private fun FieldPair(content: @Composable RowScope.() -> Unit) = Row(horizontalArrangement = Arrangement.spacedBy(8.dp), content = content)

@Composable
private fun NumField(label: String, value: String, modifier: Modifier, onChange: (String) -> Unit) = ForjaField(
    label, value, { if (it.matches(Regex("\\d{0,3}([.,]\\d{0,2})?"))) onChange(it) }, modifier,
    keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal),
)

/** Resumo em uma linha para a aba Estatísticas. */
fun bodySummary(logs: List<BodyLog>): String {
    val (last, change) = latestAndChange(logs, BodyMetric.WEIGHT) ?: return "Registrar peso e medidas"
    return "${fmt1(last)} kg" + (change?.let { " · ${signed(it)} kg em 30 dias" } ?: "")
}
