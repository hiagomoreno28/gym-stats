package com.hiago.forja.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.sp
import com.hiago.forja.ui.theme.GradienteForja
import com.hiago.forja.ui.theme.NumeroGrande
import com.hiago.forja.ui.theme.Rotulo
import com.hiago.forja.data.Exercise
import com.hiago.forja.data.Seed

/** Campo numérico compacto para kg/reps. Mantém o texto local enquanto você digita. */
@Composable
fun NumberField(
    initial: String,
    onChange: (String) -> Unit,
    decimal: Boolean,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    placeholder: String = "–",
) {
    var text by remember { mutableStateOf(initial) }
    // se o valor mudar por fora (ex.: copiar do "Anterior"), atualiza o campo
    LaunchedEffect(initial) {
        if ((text.toDoubleOrNull() ?: 0.0) != (initial.toDoubleOrNull() ?: 0.0)) text = initial
    }
    BasicTextField(
        value = text,
        onValueChange = { raw ->
            val t = raw.replace(',', '.')
            val ok = if (decimal) t.matches(Regex("\\d{0,4}(\\.\\d{0,2})?")) else t.matches(Regex("\\d{0,4}"))
            if (ok) { text = t; onChange(t) }
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number),
        textStyle = MaterialTheme.typography.titleLarge.copy(
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            fontSize = 19.sp,
            lineHeight = 22.sp,
        ),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        modifier = modifier
            .background(
                if (highlighted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                RoundedCornerShape(10.dp),
            )
            .padding(vertical = 8.dp, horizontal = 4.dp),
        decorationBox = { inner ->
            Box(contentAlignment = Alignment.Center) {
                if (text.isEmpty()) Text(placeholder, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
                inner()
            }
        },
    )
}

@Composable
fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer), border = com.hiago.forja.ui.theme.BordaCard,
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(label.uppercase(), style = Rotulo, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Spacer(Modifier.size(2.dp))
            Text(value, style = NumeroGrande.copy(fontSize = 28.sp, lineHeight = 30.sp), maxLines = 1)
        }
    }
}

/** Título de seção: caixa alta, espaçado, com um traço laranja. */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Row(modifier.padding(top = 20.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(width = 4.dp, height = 16.dp).background(GradienteForja, RoundedCornerShape(2.dp)))
        Spacer(Modifier.size(8.dp))
        Text(
            text.uppercase(),
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp, lineHeight = 22.sp, letterSpacing = 1.2.sp),
        )
    }
}

/** Botão principal com gradiente laranja. */
@Composable
fun GradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    enabled: Boolean = true,
) {
    Row(
        modifier
            .heightIn(min = 54.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (enabled) GradienteForja else androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.surfaceVariant))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        val color = if (enabled) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
        if (icon != null) {
            Icon(icon, null, tint = color)
            Spacer(Modifier.size(8.dp))
        }
        Text(text.uppercase(), style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, letterSpacing = 1.5.sp), color = color)
    }
}

@Composable
fun GroupChips(selected: String?, onSelect: (String?) -> Unit, includeAll: Boolean = true) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (includeAll) item {
            FilterChip(selected = selected == null, onClick = { onSelect(null) }, label = { Text("Todos") })
        }
        items(Seed.muscleGroups) { g ->
            FilterChip(selected = selected == g, onClick = { onSelect(g) }, label = { Text(g) })
        }
    }
}

/** Diálogo de busca para escolher um ou mais exercícios (ou criar um novo). */
@Composable
fun ExercisePickerDialog(
    exercises: List<Exercise>,
    multiSelect: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (List<Long>) -> Unit,
    onCreate: (name: String, group: String, onCreated: (Long) -> Unit) -> Unit,
    title: String = "Escolher exercício",
    /** grupo muscular que já vem filtrado ao abrir */
    initialGroup: String? = null,
) {
    var query by remember { mutableStateOf("") }
    var group by remember { mutableStateOf(initialGroup?.takeIf { it in Seed.muscleGroups }) }
    val picked = remember { mutableStateListOf<Long>() }
    var creating by remember { mutableStateOf(false) }
    val filtered = exercises.filter {
        (group == null || it.muscleGroup == group) && it.name.contains(query.trim(), ignoreCase = true)
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Card(
            Modifier.fillMaxWidth().padding(12.dp).heightIn(max = 640.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        ) {
            Column(Modifier.padding(16.dp)) {
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.size(8.dp))
                OutlinedTextField(
                    value = query, onValueChange = { query = it },
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    placeholder = { Text("Buscar") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.size(8.dp))
                GroupChips(group, { group = it })
                LazyColumn(Modifier.weight(1f, fill = false)) {
                    item {
                        Row(
                            Modifier.fillMaxWidth().clickable { creating = true }.padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Default.Add, null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.size(8.dp))
                            Text(
                                if (query.isBlank()) "Criar exercício" else "Criar \"${query.trim()}\"",
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        HorizontalDivider()
                    }
                    items(filtered, key = { it.id }) { e ->
                        val isPicked = e.id in picked
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                if (multiSelect) { if (isPicked) picked.remove(e.id) else picked.add(e.id) }
                                else onConfirm(listOf(e.id))
                            }.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(e.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(e.muscleGroup, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (isPicked) Icon(Icons.Default.Check, null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancelar") }
                    if (multiSelect) TextButton(onClick = { onConfirm(picked.toList()) }, enabled = picked.isNotEmpty()) {
                        Text("Adicionar (${picked.size})")
                    }
                }
            }
        }
    }

    if (creating) {
        ExerciseFormDialog(
            title = "Novo exercício",
            initialName = query.trim(),
            initialGroup = group ?: "Outros",
            onDismiss = { creating = false },
            onSave = { name, g ->
                creating = false
                onCreate(name, g) { id ->
                    if (multiSelect) picked.add(id) else onConfirm(listOf(id))
                }
            },
        )
    }
}

/** Escolher o exercício que entra no lugar de [currentId]. Abre já filtrado no mesmo grupo muscular. */
@Composable
fun ReplaceExerciseDialog(
    exercises: List<Exercise>,
    currentId: Long,
    onDismiss: () -> Unit,
    onPick: (Long) -> Unit,
    onCreate: (name: String, group: String, onCreated: (Long) -> Unit) -> Unit,
) {
    val current = exercises.firstOrNull { it.id == currentId }
    ExercisePickerDialog(
        exercises = exercises.filter { it.id != currentId }, multiSelect = false,
        onDismiss = onDismiss,
        onConfirm = { ids -> onPick(ids.first()) },
        onCreate = onCreate,
        title = if (current == null) "Substituir exercício" else "Substituir ${current.name}",
        initialGroup = current?.muscleGroup,
    )
}

@Composable
fun ExerciseFormDialog(
    title: String,
    initialName: String,
    initialGroup: String,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    var group by remember { mutableStateOf(initialGroup) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nome") }, singleLine = true)
                Spacer(Modifier.size(12.dp))
                Text("Grupo muscular", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.size(4.dp))
                GroupChips(group, { if (it != null) group = it }, includeAll = false)
            }
        },
        confirmButton = { TextButton(onClick = { onSave(name.trim(), group) }, enabled = name.isNotBlank()) { Text("Salvar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@Composable
fun ConfirmDialog(title: String, text: String, confirm: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = { onDismiss(); onConfirm() }) { Text(confirm, color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@Composable
fun TextInputDialog(title: String, initial: String, label: String, singleLine: Boolean = true, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var value by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(value = value, onValueChange = { value = it }, label = { Text(label) }, singleLine = singleLine, minLines = if (singleLine) 1 else 3) },
        confirmButton = { TextButton(onClick = { onSave(value) }) { Text("Salvar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}
