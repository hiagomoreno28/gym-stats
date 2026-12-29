package com.hiago.forja.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hiago.forja.data.Exercise
import com.hiago.forja.data.Seed
import com.hiago.forja.ui.theme.Campo
import com.hiago.forja.ui.theme.CantoPequeno

/**
 * Campo numérico compacto para kg/reps. Mantém o texto local enquanto você digita.
 * Mostra vírgula nos decimais e devolve em [onChange] sempre com ponto.
 */
@Composable
fun NumberField(
    initial: String,
    onChange: (String) -> Unit,
    decimal: Boolean,
    modifier: Modifier = Modifier,
    background: Color = Campo,
    placeholder: String = "–",
    description: String = "",
) {
    fun num(s: String) = s.replace(',', '.').toDoubleOrNull() ?: 0.0
    var text by remember { mutableStateOf(initial) }
    // se o valor mudar por fora (ex.: copiar do "Anterior"), atualiza o campo
    LaunchedEffect(initial) { if (num(text) != num(initial)) text = initial }
    val style = MaterialTheme.typography.titleLarge.copy(
        color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center, fontSize = 20.sp, lineHeight = 24.sp,
    )
    BasicTextField(
        value = text,
        onValueChange = { raw ->
            val t = raw.replace('.', ',')
            val ok = if (decimal) t.matches(Regex("\\d{0,4}(,\\d{0,2})?")) else t.matches(Regex("\\d{0,4}"))
            if (ok) { text = t; onChange(t.replace(',', '.')) }
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number),
        textStyle = style,
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        modifier = modifier.semantics { if (description.isNotEmpty()) contentDescription = description },
        decorationBox = { inner ->
            Box(
                Modifier.fillMaxWidth().height(44.dp).background(background, CantoPequeno).padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (text.isEmpty()) Text(placeholder, style = style, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                inner()
            }
        },
    )
}

@Composable
fun GroupChips(selected: String?, onSelect: (String?) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item { ForjaChip("Todos", selected == null, { onSelect(null) }) }
        items(Seed.muscleGroups) { g -> ForjaChip(g, selected == g, { onSelect(g) }) }
    }
}

/** Escolher um ou mais exercícios (ou criar um novo). */
@Composable
fun ExercisePickerDialog(
    exercises: List<Exercise>,
    multiSelect: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (List<Long>) -> Unit,
    onCreate: (name: String, group: String, onCreated: (Long) -> Unit) -> Unit,
    title: String = if (multiSelect) "Adicionar exercícios" else "Escolher exercício",
    subtitle: String = "",
    /** grupo muscular que já vem filtrado ao abrir */
    initialGroup: String? = null,
) {
    var query by remember { mutableStateOf("") }
    var group by remember { mutableStateOf(initialGroup?.takeIf { it in Seed.muscleGroups }) }
    val picked = remember { mutableStateListOf<Long>() }
    var creating by remember { mutableStateOf(false) }
    val filtered = remember(exercises, group, query) {
        exercises.filter { (group == null || it.muscleGroup == group) && it.name.contains(query.trim(), ignoreCase = true) }
    }

    ForjaSheet(title, onDismiss, subtitle) {
        Column(Modifier.fillMaxHeight(0.86f)) {
            SearchField(query, { query = it })
            Spacer(Modifier.size(10.dp))
            GroupChips(group, { group = it })
            LazyColumn(Modifier.weight(1f)) {
                item(key = "novo") {
                    OptionRow(
                        Icons.Default.Add, if (query.isBlank()) "Criar exercício" else "Criar \"${query.trim()}\"",
                        onClick = { creating = true }, accent = true,
                    )
                }
                items(filtered, key = { it.id }) { e ->
                    val isPicked = e.id in picked
                    RowDivider()
                    ExerciseRow(
                        e.name, e.muscleGroup, e.muscleGroup,
                        onClick = {
                            if (multiSelect) { if (isPicked) picked.remove(e.id) else picked.add(e.id) } else onConfirm(listOf(e.id))
                        },
                        trailing = if (multiSelect) { { CheckMark(isPicked) } } else null,
                    )
                }
            }
            if (multiSelect) GradientButton(
                when (picked.size) { 0 -> "Escolha na lista"; 1 -> "Adicionar 1 exercício"; else -> "Adicionar ${picked.size} exercícios" },
                { onConfirm(picked.toList()) }, Modifier.fillMaxWidth().padding(top = 0.dp), enabled = picked.isNotEmpty(),
            )
        }
    }

    if (creating) ExerciseFormDialog(
        title = "Novo exercício",
        initialName = query.trim(),
        initialGroup = group ?: "Outros",
        onDismiss = { creating = false },
        onSave = { name, g ->
            creating = false
            onCreate(name, g) { id -> if (multiSelect) picked.add(id) else onConfirm(listOf(id)) }
        },
    )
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
        title = "Substituir exercício",
        subtitle = current?.let { "No lugar de ${it.name}" } ?: "",
        initialGroup = current?.muscleGroup,
    )
}

@OptIn(ExperimentalLayoutApi::class)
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
    ForjaSheet(title, onDismiss) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            ForjaField("Nome", name, { name = it }, Modifier.fillMaxWidth())
            Hint("Grupo muscular", Modifier.padding(top = 14.dp, bottom = 6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Seed.muscleGroups.forEach { g -> ForjaChip(g, group == g, { group = g }) }
            }
            Spacer(Modifier.size(18.dp))
            GradientButton("Salvar", { onSave(name.trim(), group) }, Modifier.fillMaxWidth(), enabled = name.isNotBlank())
        }
    }
}

/** Confirmar algo que apaga ou encerra. */
@Composable
fun ConfirmDialog(title: String, text: String, confirm: String, onDismiss: () -> Unit, danger: Boolean = true, onConfirm: () -> Unit) {
    ForjaSheet(title, onDismiss) {
        Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.size(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SecondaryButton("Cancelar", onDismiss, Modifier.weight(1f), minHeight = 54.dp)
            if (danger) DangerButton(confirm, { onDismiss(); onConfirm() }, Modifier.weight(1f))
            else GradientButton(confirm, { onDismiss(); onConfirm() }, Modifier.weight(1f))
        }
    }
}

/** Botão vermelho das confirmações que apagam. */
@Composable
fun DangerButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier.heightIn(min = 54.dp).background(Color(0xFF3A1717), shape).clickable(onClick = onClick).padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = MaterialTheme.typography.titleSmall, color = Color(0xFFFF9B9B)) }
}

@Composable
fun TextInputDialog(title: String, initial: String, label: String, singleLine: Boolean = true, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var value by remember { mutableStateOf(initial) }
    ForjaSheet(title, onDismiss) {
        ForjaField(label, value, { value = it }, Modifier.fillMaxWidth(), singleLine = singleLine, minLines = if (singleLine) 1 else 3)
        Spacer(Modifier.size(16.dp))
        GradientButton("Salvar", { onSave(value) }, Modifier.fillMaxWidth())
    }
}
