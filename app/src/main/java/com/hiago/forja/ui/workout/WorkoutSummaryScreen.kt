package com.hiago.forja.ui.workout

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hiago.forja.MainViewModel
import com.hiago.forja.fmtDay
import com.hiago.forja.fmtDuration
import com.hiago.forja.fmtKg
import com.hiago.forja.fmtTime
import com.hiago.forja.fmtVolume
import com.hiago.forja.repo.WorkoutReport
import com.hiago.forja.share.ShareCard
import com.hiago.forja.ui.components.BackHeader
import com.hiago.forja.ui.components.BottomActions
import com.hiago.forja.ui.components.ChipRow
import com.hiago.forja.ui.components.Delta
import com.hiago.forja.ui.components.ExerciseRow
import com.hiago.forja.ui.components.ForjaSheet
import com.hiago.forja.ui.components.GradientButton
import com.hiago.forja.ui.components.Hint
import com.hiago.forja.ui.components.ListCard
import com.hiago.forja.ui.components.RowDivider
import com.hiago.forja.ui.components.SecondaryButton
import com.hiago.forja.ui.components.SectionTitle
import com.hiago.forja.ui.components.StatTile
import com.hiago.forja.ui.theme.BordaCard
import com.hiago.forja.ui.theme.CantoCampo
import com.hiago.forja.ui.theme.CantoCard
import com.hiago.forja.ui.theme.Ouro
import com.hiago.forja.ui.theme.OuroFundo
import com.hiago.forja.ui.theme.Painel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun WorkoutSummaryScreen(vm: MainViewModel, workoutId: Long, onClose: () -> Unit, openExercise: (Long) -> Unit) {
    val report by produceState<WorkoutReport?>(null, workoutId) { value = vm.buildReport(workoutId) }
    var sharing by remember { mutableStateOf(false) }
    report?.let { if (sharing) ShareDialog(it) { sharing = false } }

    Scaffold(
        topBar = {
            BackHeader("Resumo do treino", onClose, close = true) {
                if (report != null) IconButton(onClick = { sharing = true }) { Icon(Icons.Outlined.Share, "Compartilhar") }
            }
        },
        bottomBar = {
            if (report != null) BottomActions {
                SecondaryButton("Compartilhar", { sharing = true }, Modifier.weight(1f), Icons.Outlined.Share, minHeight = 54.dp)
                GradientButton("Concluir", onClose, Modifier.weight(1f))
            }
        },
    ) { pad ->
        val r = report ?: return@Scaffold
        LazyColumn(
            Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(r.workout.title, style = MaterialTheme.typography.displaySmall.copy(fontSize = 40.sp, lineHeight = 44.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("${fmtDay(r.workout.startTime)} · ${fmtTime(r.workout.startTime)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            item { RecordsBanner(r.recordCount) }
            item {
                Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val tile = Modifier.weight(1f).fillMaxHeight()
                    StatTile("Duração", fmtDuration(r.durationMs), tile, r.prevDurationMs?.let { p -> Delta.of((r.durationMs - p).toDouble(), null) { fmtDuration(it.toLong()) } })
                    StatTile("Volume", fmtVolume(r.volume), tile, r.prevVolume?.let { p -> Delta.of(r.volume - p, true) { fmtVolume(it) } })
                    StatTile("Séries", r.sets.toString(), tile, r.prevSets?.let { p -> Delta.of((r.sets - p).toDouble(), true) { it.toInt().toString() } })
                }
                r.previous?.let { Hint("Comparado com ${it.title} de ${fmtDay(it.startTime).lowercase()}", Modifier.padding(top = 8.dp)) }
            }
            if (r.exercises.isNotEmpty()) item {
                SectionTitle("Exercícios", first = true)
                ListCard {
                    r.exercises.forEachIndexed { i, e ->
                        if (i > 0) RowDivider()
                        ExerciseRow(
                            e.name, e.group, "${e.sets} ${if (e.sets == 1) "série" else "séries"} · melhor ${e.bestSet}",
                            onClick = { openExercise(e.exerciseId) },
                        )
                        e.records.forEach { h ->
                            Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.EmojiEvents, null, Modifier.size(18.dp), tint = Ouro)
                                Text(h.type.label, Modifier.weight(1f).padding(start = 8.dp), style = MaterialTheme.typography.bodyMedium)
                                Text("${fmtKg(Math.round(h.value * 10) / 10.0)} kg", style = MaterialTheme.typography.titleSmall, color = Ouro)
                                Hint(" antes ${fmtKg(Math.round(h.previous * 10) / 10.0)}")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecordsBanner(count: Int) {
    val some = count > 0
    Row(
        Modifier.fillMaxWidth().background(if (some) OuroFundo else Painel, CantoCard).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.EmojiEvents, null, Modifier.size(32.dp), tint = if (some) Ouro else MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.padding(start = 12.dp)) {
            Text(
                when (count) { 0 -> "Nenhum recorde hoje"; 1 -> "1 recorde novo"; else -> "$count recordes novos" },
                style = MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp, lineHeight = 26.sp), color = if (some) Ouro else MaterialTheme.colorScheme.onSurface,
            )
            Text(if (some) "Mandou bem. Os detalhes estão abaixo." else "Consistência também conta. Bom treino!", style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun ShareDialog(r: com.hiago.forja.repo.WorkoutReport, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var format by remember { mutableStateOf(ShareCard.Format.FEED) }
    val bmp by produceState<android.graphics.Bitmap?>(null, format) {
        value = withContext(Dispatchers.Default) { ShareCard.render(r, format) }
    }
    val scope = rememberCoroutineScope()
    ForjaSheet("Compartilhar treino", onDismiss) {
        ChipRow(ShareCard.Format.entries.map { it.label }, format.ordinal, { format = ShareCard.Format.entries[it] })
        Box(
            Modifier.fillMaxWidth().padding(vertical = 16.dp).height(380.dp),
            contentAlignment = Alignment.Center,
        ) {
            val b = bmp
            if (b == null) CircularProgressIndicator()
            else Image(
                b.asImageBitmap(), "Prévia da imagem",
                Modifier.fillMaxHeight().aspectRatio(format.w / format.h.toFloat(), matchHeightConstraintsFirst = true).clip(CantoCampo).border(BordaCard, CantoCampo),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (ShareCard.canSave) SecondaryButton(
                "Salvar",
                {
                    bmp?.let { b ->
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) { ShareCard.saveToGallery(ctx, b, r) }
                            Toast.makeText(ctx, if (ok) "Salvo em Imagens/Forja" else "Não consegui salvar", Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                Modifier.weight(1f), Icons.Outlined.Download, enabled = bmp != null, minHeight = 54.dp,
            )
            GradientButton(
                "Compartilhar",
                {
                    bmp?.let { b ->
                        scope.launch {
                            runCatching { ctx.startActivity(withContext(Dispatchers.IO) { ShareCard.shareIntent(ctx, b, r) }) }
                                .onFailure { Toast.makeText(ctx, "Não consegui compartilhar", Toast.LENGTH_SHORT).show() }
                        }
                    }
                },
                Modifier.weight(1.4f), Icons.Outlined.Share, enabled = bmp != null,
            )
        }
    }
}
