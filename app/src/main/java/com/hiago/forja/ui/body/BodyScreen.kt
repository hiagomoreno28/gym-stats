package com.hiago.forja.ui.body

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hiago.forja.MainViewModel
import com.hiago.forja.data.BodyLog
import com.hiago.forja.fmtDate
import com.hiago.forja.fmtShort
import com.hiago.forja.toLocalDate
import com.hiago.forja.ui.components.LineChart
import com.hiago.forja.ui.components.SectionTitle
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale
import kotlin.math.abs

/** Medida que pode ser vista no gráfico. */
enum class Metric(val label: String, val unit: String, val get: (BodyLog) -> Double?) {
    WEIGHT("Peso", "kg", { it.weightKg }),
    FAT("% gordura", "%", { it.bodyFat }),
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
fun latestAndChange(logs: List<BodyLog>, metric: Metric, days: Int = 30): Pair<Double, Double?>? {
    val pts = logs.mapNotNull { l -> metric.get(l)?.let { l.date to it } }
    val last = pts.lastOrNull() ?: return null
    val cutoff = last.first - days * 86_400_000L
    val base = pts.lastOrNull { it.first <= cutoff } ?: pts.firstOrNull { it.first >= cutoff }?.takeIf { it != last }
    return last.second to base?.let { last.second - it.second }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BodyScreen(vm: MainViewModel, onBack: () -> Unit) {
    val logs by vm.bodyLogs.collectAsStateWithLifecycle()
    var metric by rememberSaveable { mutableStateOf(Metric.WEIGHT) }
    var rangeIdx by rememberSaveable { mutableIntStateOf(2) }
    var editing by remember { mutableStateOf<BodyLog?>(null) }
    var creating by remember { mutableStateOf(false) }

    val days = ranges[rangeIdx].first
    val cutoff = if (days == 0) Long.MIN_VALUE else System.currentTimeMillis() - days * 86_400_000L
    val pts = logs.filter { it.date >= cutoff }.mapNotNull { l -> metric.get(l)?.let { l.date to it } }
    val weight = latestAndChange(logs, Metric.WEIGHT)
    val fat = latestAndChange(logs, Metric.FAT)
    val lean = latestAndChange(logs, Metric.LEAN)

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } },
                title = { Text("Corpo") },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = { creating = true }, icon = { Icon(Icons.Default.Add, null) }, text = { Text("Registrar") })
        },
    ) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 96.dp)) {
            item {
                if (logs.isEmpty()) {
                    Text(
                        "Registre seu peso e, se quiser, % de gordura e medidas (cintura, peito, braço, coxa, quadril). " +
                            "Pode registrar só o que tiver; nenhum campo é obrigatório.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.size(12.dp))
                    OutlinedButton(onClick = { creating = true }) { Text("Fazer o primeiro registro") }
                    return@item
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChangeTile("Peso", weight, "kg", lowerIsGood = null, Modifier.weight(1f))
                    ChangeTile("% gordura", fat, "%", lowerIsGood = true, Modifier.weight(1f))
                    ChangeTile("Massa magra", lean, "kg", lowerIsGood = false, Modifier.weight(1f))
                }
                Text(
                    "Variação dos últimos 30 dias",
                    Modifier.padding(top = 4.dp),
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SectionTitle("Evolução")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(Metric.entries) { m -> FilterChip(selected = m == metric, onClick = { metric = m }, label = { Text(m.label) }) }
                }
                Spacer(Modifier.size(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ranges.indices.toList()) { i -> FilterChip(selected = i == rangeIdx, onClick = { rangeIdx = i }, label = { Text(ranges[i].second) }) }
                }
                Spacer(Modifier.size(8.dp))
                LineChart(
                    values = pts.map { it.second },
                    startLabel = pts.firstOrNull()?.let { fmtShort(it.first.toLocalDate()) } ?: "",
                    endLabel = pts.lastOrNull()?.let { fmtShort(it.first.toLocalDate()) } ?: "",
                    valueLabel = { "${fmt1(it)} ${metric.unit}" },
                )
                if (pts.size >= 2) {
                    val d = pts.last().second - pts.first().second
                    Text(
                        (if (d > 0) "+" else if (d < 0) "−" else "") + "${fmt1(abs(d))} ${metric.unit} no período",
                        style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
                    )
                }
                if (metric == Metric.LEAN) Text(
                    "Massa magra = peso × (1 − % gordura). Só aparece nos registros com os dois.",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SectionTitle("Registros")
            }
            items(logs.reversed(), key = { it.id }) { l ->
                Column(Modifier.fillMaxWidth().clickable { editing = l }.padding(vertical = 10.dp)) {
                    Text(fmtDate(l.date), fontWeight = FontWeight.SemiBold)
                    Text(
                        summary(l).ifBlank { "–" },
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (l.notes.isNotBlank()) Text(l.notes, style = MaterialTheme.typography.bodySmall)
                }
                HorizontalDivider()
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

@Composable
private fun ChangeTile(label: String, data: Pair<Double, Double?>?, unit: String, lowerIsGood: Boolean?, modifier: Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer), border = com.hiago.forja.ui.theme.BordaCard) {
        Column(Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(data?.let { "${fmt1(it.first)} $unit" } ?: "–", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            data?.second?.let { d ->
                val good = when {
                    d == 0.0 || lowerIsGood == null -> null
                    lowerIsGood -> d < 0
                    else -> d > 0
                }
                Text(
                    (if (d > 0) "+" else if (d < 0) "−" else "") + "${fmt1(abs(d))} $unit",
                    style = MaterialTheme.typography.bodySmall,
                    color = when (good) {
                        true -> Color(0xFF3DDC84)
                        false -> Color(0xFFFF6B6B)
                        null -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
    }
}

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

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Novo registro" else "Editar registro") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedButton(onClick = { pickDate = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(fmtDate(noon(date)))
                }
                Spacer(Modifier.size(8.dp))
                NumField("Peso (kg)", weight) { weight = it }
                NumField("% de gordura", fat) { fat = it }
                Text("Medidas (cm)", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumField("Cintura", waist, Modifier.weight(1f)) { waist = it }
                    NumField("Peito", chest, Modifier.weight(1f)) { chest = it }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumField("Braço", arm, Modifier.weight(1f)) { arm = it }
                    NumField("Coxa", thigh, Modifier.weight(1f)) { thigh = it }
                }
                NumField("Quadril", hip) { hip = it }
                OutlinedTextField(notes, { notes = it }, label = { Text("Anotações") }, modifier = Modifier.fillMaxWidth())
                if (onDelete != null) TextButton(onClick = onDelete) { Text("Apagar registro", color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    BodyLog(
                        id = initial?.id ?: 0, date = noon(date),
                        weightKg = num(weight), bodyFat = num(fat), waist = num(waist), chest = num(chest),
                        arm = num(arm), thigh = num(thigh), hip = num(hip), notes = notes.trim(),
                    ),
                )
            }) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )

    if (pickDate) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                    pickDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text("Cancelar") } },
        ) { DatePicker(state) }
    }
}

@Composable
private fun NumField(label: String, value: String, modifier: Modifier = Modifier.fillMaxWidth(), onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { if (it.matches(Regex("\\d{0,3}([.,]\\d{0,2})?"))) onChange(it) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier,
    )
}

/** Cartão resumido para a aba Estatísticas. */
@Composable
fun BodySummaryCard(vm: MainViewModel, open: () -> Unit) {
    val logs by vm.bodyLogs.collectAsStateWithLifecycle()
    val w = latestAndChange(logs, Metric.WEIGHT)
    Card(
        Modifier.fillMaxWidth().clickable(onClick = open),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer), border = com.hiago.forja.ui.theme.BordaCard,
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.MonitorWeight, null, Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Corpo", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (w == null) Text("Registrar peso e medidas", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                else {
                    Text("${fmt1(w.first)} kg", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    w.second?.let { d ->
                        Text(
                            (if (d > 0) "+" else if (d < 0) "−" else "") + "${fmt1(abs(d))} kg em 30 dias",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Text("Ver ›", color = MaterialTheme.colorScheme.primary)
        }
    }
}

