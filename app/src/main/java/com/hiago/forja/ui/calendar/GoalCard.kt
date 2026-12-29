package com.hiago.forja.ui.calendar

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hiago.forja.MainViewModel
import com.hiago.forja.goals.Goals
import com.hiago.forja.ui.components.Chevron
import com.hiago.forja.ui.components.ForjaCard
import com.hiago.forja.ui.components.ForjaSheet
import com.hiago.forja.ui.components.ForjaSwitch
import com.hiago.forja.ui.components.GradientButton
import com.hiago.forja.ui.components.ListCard
import com.hiago.forja.ui.components.RowDivider
import com.hiago.forja.ui.components.Stepper
import com.hiago.forja.ui.components.TextRow
import com.hiago.forja.ui.theme.Campo
import com.hiago.forja.ui.theme.CantoPequeno
import com.hiago.forja.ui.theme.Laranja
import com.hiago.forja.ui.theme.LaranjaClaro
import com.hiago.forja.ui.theme.NumeroGrande
import com.hiago.forja.ui.theme.Rotulo
import com.hiago.forja.weekStart
import java.time.LocalDate
import kotlinx.coroutines.launch

private val dayLetters = listOf("S", "T", "Q", "Q", "S", "S", "D")

/** Card "Meta da semana" da tela Treino. Toque para abrir o calendário, onde a meta é ajustada. */
@Composable
fun GoalCard(vm: MainViewModel, openCalendar: () -> Unit) {
    val times by vm.workoutDays.collectAsStateWithLifecycle()
    val settings by vm.goalSettings.collectAsStateWithLifecycle()
    val st = remember(times, settings.target) { Goals.status(times, settings.target) }
    val today = LocalDate.now()
    val monday = weekStart(today)

    ForjaCard(onClick = openCalendar) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Meta da semana", style = Rotulo, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row {
                    Text("${st.done}", Modifier.alignByBaseline(), style = NumeroGrande.copy(fontSize = 34.sp, lineHeight = 36.sp))
                    Text(
                        " de ${st.target} ${if (st.target == 1) "treino" else "treinos"}", Modifier.alignByBaseline(),
                        style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                    )
                }
            }
            if (st.streak > 0) {
                Icon(Icons.Outlined.LocalFireDepartment, null, Modifier.size(18.dp), tint = Laranja)
                Text(
                    if (st.streak == 1) "1 semana" else "${st.streak} semanas" + if (LocalConfiguration.current.screenWidthDp >= 400) " seguidas" else "",
                    Modifier.padding(start = 4.dp, end = 4.dp), style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                )
            }
            Chevron()
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            (0..6).forEach { i ->
                val d = monday.plusDays(i.toLong())
                val trained = d in st.trainedDays
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(dayLetters[i], Modifier.padding(bottom = 4.dp), style = Rotulo, color = if (d == today) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
                    Box(
                        Modifier.size(36.dp).background(if (trained) Laranja else Campo, CantoPequeno)
                            .then(if (d == today) Modifier.border(2.dp, if (trained) LaranjaClaro else Laranja, CantoPequeno) else Modifier),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (trained) Icon(Icons.Default.Check, "Treinou", Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onPrimary)
                        else Text("${d.dayOfMonth}", style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp))
                    }
                }
            }
        }
    }
}

/** Meta semanal e lembrete, na tela Calendário. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoalSettingsCard(vm: MainViewModel) {
    val settings by vm.goalSettings.collectAsStateWithLifecycle()
    var pickTime by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    ListCard {
        TextRow("Treinos por semana", "") { Stepper(settings.target, { vm.updateGoals(settings.copy(target = it)) }, 1..7, "meta") }
        RowDivider()
        TextRow(
            "Lembrete",
            if (settings.reminder) "Todo dia às %02d:%02d, se faltar treino na semana. Toque para mudar.".format(settings.hour, settings.minute) else "Desligado",
            onClick = if (settings.reminder) ({ pickTime = true }) else null,
        ) {
            ForjaSwitch(settings.reminder, { on ->
                vm.updateGoals(settings.copy(reminder = on))
                if (on && Build.VERSION.SDK_INT >= 33 &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }, "Lembrete de treino")
        }
    }

    if (pickTime) {
        val state = rememberTimePickerState(settings.hour, settings.minute, is24Hour = true)
        ForjaSheet("Horário do lembrete", { pickTime = false }) {
            TimeInput(state, Modifier.align(Alignment.CenterHorizontally).padding(vertical = 8.dp))
            GradientButton("Salvar", {
                pickTime = false
                vm.updateGoals(settings.copy(hour = state.hour, minute = state.minute))
            }, Modifier.fillMaxWidth())
        }
    }
}
