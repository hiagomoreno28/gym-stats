package com.hiago.forja.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hiago.forja.ui.demo.ExerciseThumb
import com.hiago.forja.ui.theme.BordaCard
import com.hiago.forja.ui.theme.Campo
import com.hiago.forja.ui.theme.CantoBotao
import com.hiago.forja.ui.theme.CantoCampo
import com.hiago.forja.ui.theme.CantoCard
import com.hiago.forja.ui.theme.CantoJanela
import com.hiago.forja.ui.theme.CantoPequeno
import com.hiago.forja.ui.theme.GradienteForja
import com.hiago.forja.ui.theme.Janela
import com.hiago.forja.ui.theme.Laranja
import com.hiago.forja.ui.theme.LaranjaApagado
import com.hiago.forja.ui.theme.LaranjaTexto
import com.hiago.forja.ui.theme.Linha
import com.hiago.forja.ui.theme.NumeroGrande
import com.hiago.forja.ui.theme.Ouro
import com.hiago.forja.ui.theme.OuroFundo
import com.hiago.forja.ui.theme.Painel
import com.hiago.forja.ui.theme.Rotulo
import com.hiago.forja.ui.theme.Verde
import com.hiago.forja.ui.theme.Vermelho

/*
 * Peças do padrão visual do Forja. Toda tela é montada com elas, para tudo ficar igual:
 *  - títulos: TabHeader nas abas, BackHeader nas telas internas, SectionTitle nas seções;
 *  - botões: um GradientButton por tela; o resto é SecondaryButton, LinkButton ou ícone;
 *  - listas: ListCard com linhas (ExerciseRow, OptionRow) separadas por RowDivider;
 *  - janelas: sempre ForjaSheet, que sobe de baixo.
 */

private val muted @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant

// ---------- títulos ----------

/** Topo das cinco abas: título grande, uma linha de apoio e ícones à direita. */
@Composable
fun TabHeader(title: String, subtitle: String, actions: @Composable RowScope.() -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(start = 16.dp, end = 6.dp, top = 14.dp, bottom = 12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineLarge, maxLines = 1)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        actions()
    }
}

/** Topo das telas internas: voltar (ou fechar), título e ícones. */
@Composable
fun BackHeader(
    title: String,
    onBack: () -> Unit,
    subtitle: String = "",
    close: Boolean = false,
    onTitleClick: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 6.dp, vertical = 8.dp).heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            if (close) Icon(Icons.Default.Close, "Fechar") else Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar")
        }
        Column(Modifier.weight(1f).let { if (onTitleClick != null) it.clickable(onClick = onTitleClick) else it }) {
            Text(
                title, Modifier.semantics { heading() }, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp, lineHeight = 28.sp),
            )
            if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = muted, maxLines = 1)
        }
        actions()
    }
}

/** Título de seção, com uma ação opcional à direita. */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, first: Boolean = false, action: @Composable (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(top = if (first) 0.dp else 16.dp).heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
        action?.invoke()
    }
}

/** Texto de apoio, em cinza. */
@Composable
fun Hint(text: String, modifier: Modifier = Modifier, align: TextAlign = TextAlign.Start) {
    if (text.isNotBlank()) Text(text, modifier, style = MaterialTheme.typography.bodySmall, color = muted, textAlign = align)
}

// ---------- botões ----------

/** Botão principal. Só um por tela. */
@Composable
fun GradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    compact: Boolean = false,
) {
    val color = if (enabled) MaterialTheme.colorScheme.onPrimary else muted
    // num celular estreito a letra diminui em vez de cortar o texto
    var scale by remember(text) { mutableFloatStateOf(1f) }
    Row(
        modifier
            .heightIn(min = if (compact) 44.dp else 54.dp)
            .clip(if (compact) CantoCampo else CantoBotao)
            .background(if (enabled) GradienteForja else SolidColor(Campo))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(22.dp), tint = color)
            Spacer(Modifier.width(10.dp))
        }
        Text(
            text.uppercase(), color = color, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.titleLarge.copy(fontSize = ((if (compact) 18 else 20) * scale).sp, letterSpacing = 0.8.sp),
            onTextLayout = { if (it.isLineEllipsized(0) && scale > 0.7f) scale *= 0.94f },
        )
    }
}

/** Botão cinza, para o que não é a ação principal. Com [accent], fica laranja escuro. */
@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    accent: Boolean = false,
    minHeight: Dp = 48.dp,
) {
    val color = when {
        !enabled -> muted
        accent -> LaranjaTexto
        else -> MaterialTheme.colorScheme.onSurface
    }
    Row(
        modifier.heightIn(min = minHeight).clip(CantoBotao)
            .background(if (accent && enabled) LaranjaApagado else Campo)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(20.dp), tint = color)
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.titleSmall, color = color, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** Ação em texto laranja, sem fundo. */
@Composable
fun LinkButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true) {
    val color = if (enabled) Laranja else muted
    Row(
        modifier.heightIn(min = 44.dp).clip(CantoPequeno).clickable(enabled = enabled, role = Role.Button, onClick = onClick).padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(20.dp), tint = color)
            Spacer(Modifier.width(6.dp))
        }
        Text(text, style = MaterialTheme.typography.titleSmall, color = color)
    }
}

/** Botão quadrado com ícone (iniciar rotina, menos e mais). */
@Composable
fun SquareIconButton(icon: ImageVector, description: String, onClick: () -> Unit, enabled: Boolean = true, accent: Boolean = false) {
    Box(
        Modifier.size(44.dp).clip(CantoCampo)
            .background(if (accent && enabled) LaranjaApagado else Campo)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon, description, Modifier.size(20.dp),
            tint = when {
                !enabled -> MaterialTheme.colorScheme.outline
                accent -> Laranja
                else -> MaterialTheme.colorScheme.onSurface
            },
        )
    }
}

/** Menos, número, mais. */
@Composable
fun Stepper(value: Int, onChange: (Int) -> Unit, range: IntRange, label: String, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        SquareIconButton(Icons.Default.Remove, "Diminuir $label", { onChange(value - 1) }, enabled = value > range.first)
        Text("$value", Modifier.widthIn(min = 32.dp), textAlign = TextAlign.Center, style = NumeroGrande.copy(fontSize = 22.sp, lineHeight = 24.sp))
        SquareIconButton(Icons.Default.Add, "Aumentar $label", { onChange(value + 1) }, enabled = value < range.last)
    }
}

@Composable
fun ForjaSwitch(checked: Boolean, onChange: (Boolean) -> Unit, description: String, enabled: Boolean = true) {
    Switch(
        checked, onChange, Modifier.semantics { contentDescription = description }, enabled = enabled,
        colors = SwitchDefaults.colors(
            checkedTrackColor = Laranja, checkedThumbColor = MaterialTheme.colorScheme.onPrimary, checkedBorderColor = Laranja,
            uncheckedTrackColor = Campo, uncheckedThumbColor = muted, uncheckedBorderColor = MaterialTheme.colorScheme.outline,
        ),
    )
}

/** Opção que fica marcada com contorno laranja. */
@Composable
fun ForjaChip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.heightIn(min = 40.dp).widthIn(min = 40.dp).clip(CantoCampo)
            .background(if (selected) LaranjaApagado else Campo)
            .then(if (selected) Modifier.border(1.5.dp, Laranja, CantoCampo) else Modifier)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text, maxLines = 1, color = if (selected) LaranjaTexto else MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp),
        )
    }
}

/** Fileira de opções que rola para o lado quando não cabe. */
@Composable
fun ChipRow(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEachIndexed { i, o -> ForjaChip(o, i == selected, { onSelect(i) }) }
    }
}

// ---------- cards e listas ----------

/** Card padrão. */
@Composable
fun ForjaCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    border: BorderStroke = BordaCard,
    padding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier.fillMaxWidth().clip(CantoCard).background(Painel).border(border, CantoCard)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(padding),
        content = content,
    )
}

/** Card que agrupa linhas de uma lista. */
@Composable
fun ListCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) =
    ForjaCard(modifier, padding = PaddingValues(horizontal = 16.dp, vertical = 4.dp), content = content)

/**
 * Pedaço de um [ListCard] para listas grandes, em que cada linha é um item da LazyColumn:
 * a primeira arredonda em cima e a última embaixo, então o conjunto parece um card só.
 */
@Composable
fun ListCardItem(first: Boolean, last: Boolean, content: @Composable ColumnScope.() -> Unit) {
    val shape = listShape(first, last)
    Column(Modifier.fillMaxWidth().clip(shape).background(Linha)) {
        // a borda é desenhada por linha: em cima só na primeira, embaixo só na última
        Column(
            Modifier.fillMaxWidth()
                .padding(start = 1.dp, end = 1.dp, top = if (first) 1.dp else 0.dp, bottom = if (last) 1.dp else 0.dp)
                .clip(shape).background(Painel)
                .padding(start = 15.dp, end = 15.dp, top = if (first) 4.dp else 0.dp, bottom = if (last) 4.dp else 0.dp),
        ) {
            content()
            if (!last) RowDivider()
        }
    }
}

private fun listShape(first: Boolean, last: Boolean): Shape {
    val top = if (first) 16.dp else 0.dp
    val bottom = if (last) 16.dp else 0.dp
    return androidx.compose.foundation.shape.RoundedCornerShape(top, top, bottom, bottom)
}

@Composable
fun RowDivider() = HorizontalDivider(color = Linha, thickness = 1.dp)

@Composable
fun Chevron() = Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)

/** Linha de exercício: miniatura 3D, nome em branco e um detalhe embaixo. Igual em todas as telas. */
@Composable
fun ExerciseRow(
    name: String,
    group: String,
    sub: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    extra: @Composable (ColumnScope.() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    Row(
        modifier.fillMaxWidth().let { if (onClick != null) it.clickable(onClick = onClick) else it }.padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ExerciseThumb(name, group, 48.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (sub.isNotBlank()) Text(sub, style = MaterialTheme.typography.bodySmall, color = muted)
            extra?.invoke(this)
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}

/** Linha só com texto: título e detalhe. */
@Composable
fun TextRow(title: String, sub: String, onClick: (() -> Unit)? = null, trailing: @Composable (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().let { if (onClick != null) it.clickable(onClick = onClick) else it }.padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (sub.isNotBlank()) Text(sub, style = MaterialTheme.typography.bodySmall, color = muted)
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}

/** Linha de menu ou de configuração: ícone, título, valor atual. */
@Composable
fun OptionRow(
    icon: ImageVector,
    title: String,
    sub: String = "",
    onClick: (() -> Unit)? = null,
    danger: Boolean = false,
    accent: Boolean = false,
    enabled: Boolean = true,
    trailing: @Composable (() -> Unit)? = null,
) {
    val color = when {
        !enabled -> MaterialTheme.colorScheme.outline
        danger -> Vermelho
        accent -> Laranja
        else -> MaterialTheme.colorScheme.onSurface
    }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 54.dp)
            .let { if (onClick != null) it.clickable(enabled = enabled, onClick = onClick) else it }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(22.dp), tint = if (danger || accent || !enabled) color else muted)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium), color = color)
            if (sub.isNotBlank()) Text(sub, style = MaterialTheme.typography.bodySmall, color = muted, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        trailing?.invoke()
    }
}

/** Opção de uma lista em que só uma fica marcada. */
@Composable
fun ChoiceRow(title: String, sub: String = "", selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).selectable(selected, role = Role.RadioButton, onClick = onClick).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (sub.isNotBlank()) Text(sub, style = MaterialTheme.typography.bodySmall, color = muted)
        }
        if (selected) Icon(Icons.Default.Check, "Escolhido", Modifier.size(22.dp), tint = Laranja)
    }
}

/** Caixinha de marcar. */
@Composable
fun CheckMark(checked: Boolean) {
    Box(
        Modifier.size(26.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
            .then(
                if (checked) Modifier.background(Laranja)
                else Modifier.border(2.dp, MaterialTheme.colorScheme.outline, androidx.compose.foundation.shape.RoundedCornerShape(8.dp)),
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) Icon(Icons.Default.Check, "Marcado", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onPrimary)
    }
}

// ---------- números ----------

/** Celular estreito (menos de 360 dp de largura): textos de apoio são encurtados. */
val telaEstreita @Composable get() = LocalConfiguration.current.screenWidthDp < 360

/** Rótulo pequeno com o número embaixo. Se o número não couber, a letra diminui. */
@Composable
fun Metric(label: String, value: String, modifier: Modifier = Modifier, size: Int = 20, color: Color = MaterialTheme.colorScheme.onSurface) {
    var scale by remember(value.length, size) { mutableFloatStateOf(1f) }
    Column(modifier) {
        Text(label, style = Rotulo, color = muted, maxLines = 1, softWrap = false, overflow = TextOverflow.Visible)
        Text(
            value, style = NumeroGrande.copy(fontSize = (size * scale).sp, lineHeight = (size + 3).sp), color = color, maxLines = 1, softWrap = false,
            onTextLayout = { if (it.didOverflowWidth && scale > 0.6f) scale *= 0.92f },
        )
    }
}

/** Variação em relação a antes. [good]: verde, vermelho ou, se null, neutro. */
class Delta(val text: String, val up: Boolean?, val good: Boolean?) {
    companion object {
        /** [upIsGood] null = mudar não é bom nem ruim (ex.: duração, peso). */
        fun of(value: Double, upIsGood: Boolean?, fmt: (Double) -> String): Delta {
            val text = fmt(kotlin.math.abs(value))
            return when {
                value == 0.0 -> Delta("igual", null, null)
                else -> Delta(text, value > 0, upIsGood?.let { it == (value > 0) })
            }
        }
    }
}

/** Card pequeno com um número, usado em todas as telas de números. */
@Composable
fun StatTile(label: String, value: String, modifier: Modifier = Modifier, delta: Delta? = null, note: String = "") {
    ForjaCard(modifier, padding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
        Metric(label, value, size = 26)
        if (delta != null) {
            val color = when (delta.good) {
                true -> Verde
                false -> Vermelho
                null -> muted
            }
            Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                if (delta.up != null) Icon(
                    if (delta.up) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward, if (delta.up) "Subiu" else "Caiu",
                    Modifier.size(14.dp), tint = color,
                )
                Text(delta.text, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium), color = color, maxLines = 1)
            }
        }
        if (note.isNotBlank()) Text(note, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp), color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Barra de progresso fina. */
@Composable
fun ForjaProgress(fraction: Float, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(Campo)) {
        val f = fraction.coerceIn(0f, 1f)
        if (f > 0f) Box(Modifier.fillMaxWidth(f).height(8.dp).background(Laranja, CircleShape))
    }
}

// ---------- campos ----------

@Composable
private fun FieldBox(value: String, placeholder: String, inner: @Composable () -> Unit) {
    Box {
        if (value.isEmpty() && placeholder.isNotEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        inner()
    }
}

@Composable
fun SearchField(value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, placeholder: String = "Buscar exercício") {
    BasicTextField(
        value, onChange, modifier.fillMaxWidth().semantics { contentDescription = placeholder }, singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(Laranja),
        decorationBox = { inner ->
            Row(Modifier.height(48.dp).background(Campo, CantoCampo).padding(start = 14.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Search, null, Modifier.size(20.dp), tint = muted)
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(1f)) { FieldBox(value, placeholder, inner) }
                if (value.isNotEmpty()) IconButton(onClick = { onChange("") }) { Icon(Icons.Default.Close, "Limpar busca", Modifier.size(18.dp), tint = muted) }
            }
        },
    )
}

/** Campo de texto com o rótulo em cima. */
@Composable
fun ForjaField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = true,
    minLines: Int = 1,
    keyboard: KeyboardOptions = KeyboardOptions.Default,
) {
    Column(modifier) {
        Text(label, Modifier.padding(bottom = 4.dp), style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium), color = muted)
        BasicTextField(
            value, onChange, Modifier.fillMaxWidth().semantics { contentDescription = label }, singleLine = singleLine, minLines = minLines, keyboardOptions = keyboard,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Medium),
            cursorBrush = SolidColor(Laranja),
            decorationBox = { inner ->
                Box(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).background(Campo, CantoCampo).padding(horizontal = 14.dp, vertical = 12.dp),
                    contentAlignment = Alignment.CenterStart,
                ) { FieldBox(value, placeholder, inner) }
            },
        )
    }
}

// ---------- janelas ----------

/** Janela que sobe de baixo. Substitui todos os diálogos do app. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForjaSheet(
    title: String,
    onDismiss: () -> Unit,
    subtitle: String = "",
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = CantoJanela,
        containerColor = Janela,
        dragHandle = {
            Box(Modifier.padding(top = 10.dp, bottom = 6.dp).size(width = 36.dp, height = 4.dp).background(MaterialTheme.colorScheme.outline, CircleShape))
        },
    ) {
        Column(Modifier.fillMaxWidth().imePadding().padding(start = 16.dp, end = 16.dp, bottom = 20.dp)) {
            Row(Modifier.padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp, lineHeight = 28.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, "Fechar", tint = muted) }
            }
            content()
        }
    }
}

/** Faixa fixa embaixo da tela, com o botão principal. */
@Composable
fun BottomActions(content: @Composable RowScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().background(BarraFundo).clickable(remember { MutableInteractionSource() }, indication = null) {}) {
        HorizontalDivider(color = Linha)
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, content = content,
        )
    }
}

/** Fundo da barra de abas e da faixa de ações. */
val BarraFundo = Color(0xFF0E0E11)

/** Aviso curto embaixo da tela ("Desfazer"), nas cores do app. */
@Composable
fun ForjaSnackbarHost(state: SnackbarHostState) {
    SnackbarHost(state) { data ->
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 12.dp).fillMaxWidth().clip(CantoBotao).background(Color(0xFF2C2C33)).padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(data.visuals.message, Modifier.weight(1f).padding(vertical = 12.dp), style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp), color = MaterialTheme.colorScheme.onSurface)
            data.visuals.actionLabel?.let { LinkButton(it, { data.performAction() }) }
            if (data.visuals.withDismissAction) IconButton(onClick = { data.dismiss() }) { Icon(Icons.Default.Close, "Fechar aviso", Modifier.size(20.dp), tint = muted) }
        }
    }
}

/** Escolha de período ao lado do título de uma seção: mostra o atual e abre a lista. */
@Composable
fun PeriodPicker(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(
        Modifier.heightIn(min = 44.dp).clip(CantoPequeno).clickable(role = Role.Button, onClickLabel = "Mudar o período") { open = true }.padding(start = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(options[selected], style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = muted)
        Icon(Icons.Default.KeyboardArrowDown, null, Modifier.size(20.dp), tint = muted)
    }
    if (open) ForjaSheet("Período", { open = false }) {
        options.forEachIndexed { i, o ->
            if (i > 0) RowDivider()
            ChoiceRow(o, selected = i == selected, onClick = { open = false; onSelect(i) })
        }
    }
}

/** Aviso dourado (exercício estagnado, descarga). */
@Composable
fun NoticeCard(icon: ImageVector, title: String, text: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, note: String = "") {
    Column(
        modifier.fillMaxWidth().clip(CantoCard).background(OuroFundo)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }.padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(20.dp), tint = Ouro)
            Spacer(Modifier.width(10.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, color = Ouro)
        }
        Text(text, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodyMedium)
        Hint(note, Modifier.padding(top = 4.dp))
    }
}

/** Opções que quebram para a linha de baixo. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChipFlow(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    FlowRow(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEachIndexed { i, o -> ForjaChip(o, i == selected, { onSelect(i) }) }
    }
}
