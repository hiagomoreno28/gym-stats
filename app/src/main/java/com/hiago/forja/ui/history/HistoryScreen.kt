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
import androidx.compose.material.icons.filled.Folder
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import kotlinx.coroutines.launch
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
    var pendingRestore by remember { mutableStateOf<Pair<android.net.Uri, String>?>(null) }
    val auto by vm.autoBackup.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    fun done(msg: String) { busy = false; message = msg }

    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) { busy = true; message = null; vm.importHevy(uri, ::done) }
    }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) { busy = true; message = null; vm.exportCsv(uri, ::done) }
    }
    val fullExporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) { busy = true; message = null; vm.exportFull(uri, ::done) }
    }
    val fullPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            vm.inspectFull(uri)
                .onSuccess { pendingRestore = uri to it.toString() }
                .onFailure { message = "Não deu para ler o arquivo: ${it.message}" }
        }
    }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) { busy = true; message = null; vm.setAutoBackupFolder(uri, ::done) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } },
                title = { Text("Backup e importação") },
            )
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(16.dp)) {
            message?.let {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Text(it, Modifier.padding(16.dp))
                }
                Spacer(Modifier.size(8.dp))
            }
            if (busy) Text("Processando…")

            SectionTitle("Backup automático")
            Text(
                "Uma vez por semana o Forja grava um backup completo numa pasta que você escolher (quando você abre o app " +
                    "ou finaliza um treino) e guarda os ${com.hiago.forja.backup.AutoBackup.KEEP} mais recentes. " +
                    "Escolha uma pasta que vá para a nuvem (por exemplo, uma pasta do Google Drive) para não perder nada se trocar de celular.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.size(8.dp))
            if (auto.folder != null) {
                Text("Pasta: ${auto.folderName}", fontWeight = FontWeight.SemiBold)
                Text(
                    if (auto.lastAt > 0) "Último backup: ${fmtDate(auto.lastAt)}" else "Ainda não fez nenhum backup.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (auto.lastError.isNotBlank()) Text("Último erro: ${auto.lastError}", color = MaterialTheme.colorScheme.error)
                Spacer(Modifier.size(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { busy = true; message = null; vm.backupNow(::done) }, enabled = !busy) { Text("Fazer agora") }
                    OutlinedButton(onClick = { folderPicker.launch(null) }, enabled = !busy) { Text("Trocar pasta") }
                }
                TextButton(onClick = { vm.setAutoBackupFolder(null, ::done) }, enabled = !busy) { Text("Desligar") }
            } else {
                Button(onClick = { folderPicker.launch(null) }, enabled = !busy) {
                    Icon(Icons.Default.Folder, null)
                    Spacer(Modifier.size(8.dp))
                    Text("Escolher pasta e ligar")
                }
            }

            SectionTitle("Backup completo")
            Text(
                "Um arquivo com tudo: treinos, séries, exercícios (com notas e descanso), rotinas, medições, meta semanal, " +
                    "lembrete, plano do Trainer e descanso padrão. Para trocar de celular, salve aqui e restaure no outro.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.size(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { fullExporter.launch("forja-backup-${LocalDate.now()}.json") }, enabled = !busy) {
                    Icon(Icons.Default.Upload, null)
                    Spacer(Modifier.size(8.dp))
                    Text("Salvar")
                }
                OutlinedButton(onClick = { fullPicker.launch(arrayOf("application/json", "application/octet-stream", "text/*", "*/*")) }, enabled = !busy) {
                    Icon(Icons.Default.Download, null)
                    Spacer(Modifier.size(8.dp))
                    Text("Restaurar")
                }
            }

            SectionTitle("Importar do Hevy")
            Text(
                "1. No app do Hevy, abra Perfil → Configurações → Exportar e importar dados → Exportar treinos.\n" +
                    "2. Salve o arquivo .csv no celular (ou mande para você mesmo).\n" +
                    "3. Toque no botão abaixo e escolha o arquivo.\n\n" +
                    "Treinos que já foram importados antes são ignorados, então pode importar de novo sem duplicar. " +
                    "Os exercícios do Hevy entram com o nome em português; depois você pode renomear ou juntar com os do app " +
                    "na aba Exercícios.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.size(12.dp))
            Button(onClick = { importer.launch(arrayOf("text/*", "application/csv", "application/vnd.ms-excel", "*/*")) }, enabled = !busy) {
                Icon(Icons.Default.Download, null)
                Spacer(Modifier.size(8.dp))
                Text("Escolher arquivo CSV")
            }

            SectionTitle("Exportar treinos em CSV")
            Text(
                "Só os treinos, no mesmo formato do Hevy: serve para abrir numa planilha ou levar para outro app. " +
                    "Para backup, prefira o backup completo acima.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.size(12.dp))
            OutlinedButton(onClick = { exporter.launch("forja-treinos-${LocalDate.now()}.csv") }, enabled = !busy) {
                Icon(Icons.Default.Upload, null)
                Spacer(Modifier.size(8.dp))
                Text("Exportar CSV")
            }
            Spacer(Modifier.size(24.dp))
        }
    }

    pendingRestore?.let { (uri, summary) ->
        com.hiago.forja.ui.components.ConfirmDialog(
            title = "Restaurar backup?",
            text = "O arquivo tem $summary.\n\nTudo o que está no app agora será substituído pelo conteúdo do backup. " +
                "Se quiser garantir, salve um backup completo antes.",
            confirm = "Restaurar",
            onDismiss = { pendingRestore = null },
            onConfirm = { busy = true; message = null; vm.restoreFull(uri, ::done) },
        )
    }
}
