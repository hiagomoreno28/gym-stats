package com.hiago.forja.ui.calendar

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hiago.forja.MainViewModel
import com.hiago.forja.goals.Goals
import com.hiago.forja.weekStart
import java.time.LocalDate

private val dayLetters = listOf("S", "T", "Q", "Q", "S", "S", "D")

/** Cartão "Meta da semana" da tela Treino. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoalCard(vm: MainViewModel, openCalendar: () -> Unit) {
    val times by vm.workoutDays.collectAsStateWithLifecycle()
    val settings by vm.goalSettings.collectAsStateWithLifecycle()
    val st = remember(times, settings.target) { Goals.status(times, settings.target) }
    val today = LocalDate.now()
    val monday = weekStart(today)
    var pickTime by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer), border = com.hiago.forja.ui.theme.BordaCard) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("META DA SEMANA", style = com.hiago.forja.ui.theme.Rotulo, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text("${st.done}", style = com.hiago.forja.ui.theme.NumeroGrande.copy(fontSize = 44.sp, lineHeight = 46.sp), color = MaterialTheme.colorScheme.primary)
                        Text(
                            "/${st.target}  treinos" + if (st.done >= st.target) "  ✅" else "",
                            style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 2.dp, bottom = 5.dp),
                        )
                    }
                }
                IconButton(onClick = { vm.updateGoals(settings.copy(target = settings.target - 1)) }, enabled = settings.target > 1) {
                    Icon(Icons.Default.Remove, "Diminuir meta")
                }
                Text("${settings.target}", fontWeight = FontWeight.SemiBold)
                IconButton(onClick = { vm.updateGoals(settings.copy(target = settings.target + 1)) }, enabled = settings.target < 7) {
                    Icon(Icons.Default.Add, "Aumentar meta")
                }
            }
            Spacer(Modifier.size(8.dp))
            Box(Modifier.fillMaxWidth().height(8.dp).background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)) {
                val frac = (st.done.toFloat() / st.target).coerceIn(0f, 1f)
                if (frac > 0f) Box(Modifier.fillMaxWidth(frac).height(8.dp).background(com.hiago.forja.ui.theme.GradienteForja, CircleShape))
            }
            Spacer(Modifier.size(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                (0..6).forEach { i ->
                    val d = monday.plusDays(i.toLong())
                    val trained = d in st.trainedDays
                    val isToday = d == today
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(dayLetters[i], style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.size(4.dp))
                        Box(
                            Modifier.size(32.dp)
                                .background(
                                    if (trained) com.hiago.forja.ui.theme.GradienteForja
                                    else androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.surfaceVariant),
                                    CircleShape,
                                )
                                .then(if (isToday) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape) else Modifier),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (trained) Icon(Icons.Default.Check, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onPrimary)
                            else Text("${d.dayOfMonth}", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
            Spacer(Modifier.size(10.dp))
            Text(
                when {
                    st.streak == 0 -> "Bata a meta para começar uma sequência 🔥"
                    st.streak == 1 -> "🔥 1 semana batendo a meta"
                    else -> "🔥 ${st.streak} semanas seguidas batendo a meta"
                },
                style = MaterialTheme.typography.bodyMedium,
            )
            HorizontalDivider(Modifier.padding(vertical = 10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).clickable(enabled = settings.reminder) { pickTime = true }) {
                    Text("Lembrete", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        if (settings.reminder) "Todo dia às %02d:%02d, se faltar treino na semana (toque para mudar)".format(settings.hour, settings.minute)
                        else "Desligado",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = settings.reminder, onCheckedChange = { on ->
                    vm.updateGoals(settings.copy(reminder = on))
                    if (on && Build.VERSION.SDK_INT >= 33 &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    ) permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                })
            }
            TextButton(onClick = openCalendar, modifier = Modifier.padding(top = 4.dp)) {
                Icon(Icons.Default.CalendarMonth, null)
                Spacer(Modifier.size(6.dp))
                Text("Ver calendário")
            }
        }
    }

    if (pickTime) {
        val state = rememberTimePickerState(settings.hour, settings.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { pickTime = false },
            title = { Text("Horário do lembrete") },
            text = { TimePicker(state) },
            confirmButton = {
                TextButton(onClick = {
                    pickTime = false
                    vm.updateGoals(settings.copy(hour = state.hour, minute = state.minute))
                }) { Text("Salvar") }
            },
            dismissButton = { TextButton(onClick = { pickTime = false }) { Text("Cancelar") } },
        )
    }
}

