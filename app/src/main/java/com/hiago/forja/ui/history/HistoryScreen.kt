package com.hiago.forja.ui.history

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hiago.forja.MainViewModel
import com.hiago.forja.PtBr
import com.hiago.forja.backup.AutoBackup
import com.hiago.forja.data.WorkoutSummary
import com.hiago.forja.fmtDay
import com.hiago.forja.fmtDuration
import com.hiago.forja.fmtVolume
import com.hiago.forja.toLocalDate
import com.hiago.forja.ui.components.BackHeader
import com.hiago.forja.ui.components.Chevron
import com.hiago.forja.ui.components.ConfirmDialog
import com.hiago.forja.ui.components.ForjaCard
import com.hiago.forja.ui.components.ForjaSheet
import com.hiago.forja.ui.components.ForjaSwitch
import com.hiago.forja.ui.components.GradientButton
import com.hiago.forja.ui.components.Hint
import com.hiago.forja.ui.components.ListCard
import com.hiago.forja.ui.components.Metric
import com.hiago.forja.ui.components.OptionRow
import com.hiago.forja.ui.components.RowDivider
import com.hiago.forja.ui.components.SecondaryButton
import com.hiago.forja.ui.components.SectionTitle
import com.hiago.forja.ui.components.TabHeader
import com.hiago.forja.ui.theme.BordaDestaque
import com.hiago.forja.ui.theme.Laranja
import com.hiago.forja.ui.theme.Vermelho
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.launch

private val monthFmt = DateTimeFormatter.ofPattern("MMMM 'de' yyyy", PtBr)

@Composable
fun HistoryScreen(vm: MainViewModel, openWorkout: (Long) -> Unit, openImport: () -> Unit, openCalendar: () -> Unit = {}) {
    val list by vm.summaries.collectAsStateWithLifecycle()
    val now = YearMonth.now()
    val thisMonth = remember(list, now) { list.count { YearMonth.from(it.workout.startTime.toLocalDate()) == now } }
    val monthName = DateTimeFormatter.ofPattern("MMMM", PtBr).format(now)
    Scaffold(
        topBar = {
            TabHeader("Histórico", if (thisMonth == 1) "1 treino em $monthName" else "$thisMonth treinos em $monthName") {
                IconButton(onClick = openCalendar) { Icon(Icons.Outlined.CalendarMonth, "Calendário") }
                IconButton(onClick = openImport) { Icon(Icons.Outlined.SaveAlt, "Backup e importação") }
            }
        },
    ) { pad ->
        if (list.isEmpty()) {
            Column(Modifier.fillMaxSize().padding(pad).padding(16.dp)) {
                Text("Nenhum treino ainda", style = MaterialTheme.typography.titleLarge)
                Hint("Termine um treino ou importe seu histórico do Hevy.", Modifier.padding(top = 4.dp, bottom = 16.dp))
                GradientButton("Importar do Hevy", openImport, Modifier.fillMaxWidth())
            }
            return@Scaffold
        }
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            var lastMonth: String? = null
            list.forEach { s ->
                val month = monthFmt.format(s.workout.startTime.toLocalDate()).replaceFirstChar { it.uppercase() }
                if (month != lastMonth) {
                    val first = lastMonth == null
                    lastMonth = month
                    item(key = "m-$month") { SectionTitle(month, first = first) }
                }
                item(key = s.workout.id) { WorkoutCard(s, fmtDay(s.workout.startTime)) { openWorkout(s.workout.id) } }
            }
        }
    }
}

/** Card de um treino feito (Histórico e Calendário). */
@Composable
fun WorkoutCard(s: WorkoutSummary, sub: String, onClick: () -> Unit) {
    ForjaCard(onClick = onClick, padding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(s.workout.title, style = MaterialTheme.typography.titleLarge.copy(fontSize = 21.sp, lineHeight = 25.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Hint(sub)
            }
            Chevron()
        }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Metric("Duração", fmtDuration((s.workout.endTime ?: s.workout.startTime) - s.workout.startTime))
            Metric("Volume", fmtVolume(s.volume))
            Metric("Exercícios", s.exerciseCount.toString())
            Metric("Séries", s.setCount.toString())
        }
    }
}

@Composable
fun ImportExportScreen(vm: MainViewModel, onBack: () -> Unit) {
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var hevyHelp by remember { mutableStateOf(false) }
    var pendingRestore by remember { mutableStateOf<Pair<Uri, String>?>(null) }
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

    Scaffold(topBar = { BackHeader("Backup e importação", onBack) }) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
            if (busy || message != null) ForjaCard(Modifier.padding(bottom = 8.dp), border = BordaDestaque) {
                Text(if (busy) "Processando…" else message.orEmpty(), style = MaterialTheme.typography.bodyMedium)
            }

            SectionTitle("Backup automático", first = true)
            ForjaCard {
                val on = auto.folder != null
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Folder, null, Modifier.size(24.dp), tint = if (on) Laranja else MaterialTheme.colorScheme.onSurfaceVariant)
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(if (on) auto.folderName else "Desligado", style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Hint(
                            when {
                                !on -> "Escolha uma pasta para ligar"
                                auto.lastAt > 0 -> "Último: ${fmtDay(auto.lastAt).lowercase()}"
                                else -> "Ainda não fez nenhum backup"
                            },
                        )
                    }
                    ForjaSwitch(
                        on, { if (it) folderPicker.launch(null) else { busy = true; message = null; vm.setAutoBackupFolder(null, ::done) } },
                        "Backup automático", enabled = !busy,
                    )
                }
                if (auto.lastError.isNotBlank()) Text("Último erro: ${auto.lastError}", Modifier.padding(top = 8.dp), color = Vermelho, style = MaterialTheme.typography.bodySmall)
                Hint(
                    if (on) "Uma vez por semana, com os ${AutoBackup.KEEP} mais recentes guardados na pasta."
                    else "Uma vez por semana, o Forja guarda um backup completo na pasta. Prefira uma que vá para a nuvem, como a do Google Drive.",
                    Modifier.padding(top = 12.dp, bottom = 14.dp),
                )
                if (on) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GradientButton("Fazer agora", { busy = true; message = null; vm.backupNow(::done) }, Modifier.weight(1f), enabled = !busy)
                    SecondaryButton("Trocar pasta", { folderPicker.launch(null) }, Modifier.weight(1f), enabled = !busy, minHeight = 54.dp)
                } else GradientButton("Escolher pasta", { folderPicker.launch(null) }, Modifier.fillMaxWidth(), enabled = !busy)
            }

            SectionTitle("Backup completo")
            ForjaCard {
                Hint("Um arquivo com treinos, exercícios, rotinas, medidas, metas e plano. Use para trocar de celular.", Modifier.padding(bottom = 14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryButton("Salvar", { fullExporter.launch("forja-backup-${LocalDate.now()}.json") }, Modifier.weight(1f), Icons.Outlined.Upload, enabled = !busy)
                    SecondaryButton(
                        "Restaurar", { fullPicker.launch(arrayOf("application/json", "application/octet-stream", "text/*", "*/*")) },
                        Modifier.weight(1f), Icons.Outlined.Download, enabled = !busy,
                    )
                }
            }

            SectionTitle("Hevy e planilhas")
            ListCard {
                OptionRow(Icons.Outlined.FileDownload, "Importar do Hevy", "Treinos repetidos são ignorados", enabled = !busy, onClick = { hevyHelp = true })
                RowDivider()
                OptionRow(
                    Icons.Outlined.FileUpload, "Exportar treinos em CSV", "Mesmo formato do Hevy", enabled = !busy,
                    onClick = { exporter.launch("forja-treinos-${LocalDate.now()}.csv") },
                )
            }
        }
    }

    if (hevyHelp) ForjaSheet("Importar do Hevy", { hevyHelp = false }) {
        Text(
            "1. No Hevy, abra Perfil, Configurações, Exportar e importar dados, Exportar treinos.\n" +
                "2. Salve o arquivo .csv no celular.\n" +
                "3. Escolha o arquivo no botão abaixo.",
            style = MaterialTheme.typography.bodyLarge,
        )
        Hint(
            "Os exercícios entram com o nome em português. Depois você pode renomear ou juntar com os do app: abra o exercício em Estatísticas, Recordes, e use o menu ⋮.",
            Modifier.padding(top = 10.dp, bottom = 16.dp),
        )
        GradientButton(
            "Escolher arquivo CSV",
            { hevyHelp = false; importer.launch(arrayOf("text/*", "application/csv", "application/vnd.ms-excel", "*/*")) },
            Modifier.fillMaxWidth(),
        )
    }

    pendingRestore?.let { (uri, summary) ->
        ConfirmDialog(
            title = "Restaurar backup?",
            text = "O arquivo tem $summary.\n\nTudo o que está no app agora será substituído pelo conteúdo do backup. " +
                "Se quiser garantir, salve um backup completo antes.",
            confirm = "Restaurar",
            onDismiss = { pendingRestore = null },
            onConfirm = { busy = true; message = null; vm.restoreFull(uri, ::done) },
        )
    }
}
