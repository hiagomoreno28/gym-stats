package com.hiago.forja.ui.history

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ImportExport
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hiago.forja.MainViewModel
import com.hiago.forja.fmtDate
import com.hiago.forja.fmtDuration
import com.hiago.forja.fmtVolume
import com.hiago.forja.ui.components.SectionTitle
import com.hiago.forja.PtBr
import com.hiago.forja.toLocalDate
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val monthFmt = DateTimeFormatter.ofPattern("MMMM 'de' yyyy", PtBr)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(vm: MainViewModel, openWorkout: (Long) -> Unit, openImport: () -> Unit, openCalendar: () -> Unit = {}) {
    val list by vm.summaries.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Histórico", style = MaterialTheme.typography.headlineMedium) },
                actions = {
                    IconButton(onClick = openCalendar) { Icon(Icons.Default.CalendarMonth, "Calendário") }
                    IconButton(onClick = openImport) { Icon(Icons.Default.ImportExport, "Importar / exportar") }
                },
            )
        },
    ) { pad ->
        if (list.isEmpty()) {
            Column(Modifier.fillMaxSize().padding(pad).padding(24.dp)) {
                Text("Nenhum treino ainda.", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.size(8.dp))
                Text("Termine um treino ou importe seu histórico do Hevy.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.size(16.dp))
                Button(onClick = openImport) { Text("Importar do Hevy") }
            }
            return@Scaffold
        }
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            var lastMonth: String? = null
            list.forEach { s ->
                val month = monthFmt.format(s.workout.startTime.toLocalDate()).replaceFirstChar { it.uppercase() }
                if (month != lastMonth) {
                    lastMonth = month
                    item(key = "m-$month") { SectionTitle(month) }
                }
                item(key = s.workout.id) {
                    Card(
                        Modifier.fillMaxWidth().clickable { openWorkout(s.workout.id) },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer), border = com.hiago.forja.ui.theme.BordaCard,
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Text(s.workout.title, style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp, lineHeight = 26.sp), maxLines = 1)
                            Text(fmtDate(s.workout.startTime), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.size(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                                Metric("Duração", fmtDuration((s.workout.endTime ?: s.workout.startTime) - s.workout.startTime))
                                Metric("Volume", fmtVolume(s.volume))
                                Metric("Exercícios", s.exerciseCount.toString())
                                Metric("Séries", s.setCount.toString())
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Metric(label: String, value: String) {
    Column {
        Text(label.uppercase(), style = com.hiago.forja.ui.theme.Rotulo.copy(fontSize = 10.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp, lineHeight = 22.sp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportExportScreen(vm: MainViewModel, onBack: () -> Unit) {
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) { busy = true; message = null; vm.importHevy(uri) { busy = false; message = it } }
    }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) { busy = true; message = null; vm.exportCsv(uri) { busy = false; message = it } }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } },
                title = { Text("Importar e exportar") },
            )
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(16.dp)) {
            SectionTitle("Importar do Hevy")
            Text(
                "1. No app do Hevy, abra Perfil → Configurações → Exportar e importar dados → Exportar treinos.\n" +
                    "2. Salve o arquivo .csv no celular (ou mande para você mesmo).\n" +
                    "3. Toque no botão abaixo e escolha o arquivo.\n\n" +
                    "Treinos que já foram importados antes são ignorados, então pode importar de novo sem duplicar. " +
                    "Os exercícios do Hevy entram com o nome em inglês; depois você pode renomear ou juntar com os do app " +
                    "na aba Exercícios.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.size(12.dp))
            Button(onClick = { importer.launch(arrayOf("text/*", "application/csv", "application/vnd.ms-excel", "*/*")) }, enabled = !busy) {
                Icon(Icons.Default.Download, null)
                Spacer(Modifier.size(8.dp))
                Text("Escolher arquivo CSV")
            }
            SectionTitle("Backup")
            Text(
                "Salva todos os seus treinos num arquivo CSV (mesmo formato do Hevy). " +
                    "Faça isso de vez em quando: se precisar reinstalar o app, é só importar esse arquivo.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.size(12.dp))
            OutlinedButton(onClick = { exporter.launch("forja-backup-${LocalDate.now()}.csv") }, enabled = !busy) {
                Icon(Icons.Default.Upload, null)
                Spacer(Modifier.size(8.dp))
                Text("Exportar backup")
            }
            Spacer(Modifier.size(16.dp))
            if (busy) Text("Processando…")
            message?.let {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Text(it, Modifier.padding(16.dp))
                }
            }
        }
    }
}
