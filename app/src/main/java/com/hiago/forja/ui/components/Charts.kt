package com.hiago.forja.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** Gráfico de barras simples. [labels] aparecem embaixo (pode ter strings vazias para pular). */
@Composable
fun BarChart(
    values: List<Double>,
    labels: List<String>,
    valueLabel: (Double) -> String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    highlightLast: Boolean = true,
) {
    val max = (values.maxOrNull() ?: 0.0).coerceAtLeast(1e-9)
    val track = MaterialTheme.colorScheme.surfaceVariant
    Column(modifier) {
        Text(
            "máx. " + valueLabel(values.maxOrNull() ?: 0.0),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Canvas(Modifier.fillMaxWidth().height(140.dp).padding(top = 6.dp)) {
            if (values.isEmpty()) return@Canvas
            val n = values.size
            val gap = 6.dp.toPx()
            val bw = (size.width - gap * (n - 1)) / n
            values.forEachIndexed { i, v ->
                val x = i * (bw + gap)
                drawRoundRect(track, Offset(x, 0f), Size(bw, size.height), CornerRadius(4.dp.toPx()))
                val h = (v / max * size.height).toFloat()
                if (h > 0f) {
                    val c = if (highlightLast && i == n - 1) color else color.copy(alpha = 0.6f)
                    drawRoundRect(c, Offset(x, size.height - h), Size(bw, h), CornerRadius(4.dp.toPx()))
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            labels.forEach {
                Text(
                    it, Modifier.weight(1f), textAlign = TextAlign.Center, maxLines = 1,
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Linha simples com pontos. */
@Composable
fun LineChart(
    values: List<Double>,
    startLabel: String,
    endLabel: String,
    valueLabel: (Double) -> String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    val grid = MaterialTheme.colorScheme.outlineVariant
    val min = values.minOrNull() ?: 0.0
    val max = values.maxOrNull() ?: 0.0
    Column(modifier) {
        Row(Modifier.fillMaxWidth()) {
            Text("máx. ${valueLabel(max)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            Text("mín. ${valueLabel(min)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Box(Modifier.fillMaxWidth().height(160.dp).padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
            if (values.size < 2) {
                Text("Poucos dados ainda", color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else Canvas(Modifier.matchParentSize()) {
                val range = (max - min).takeIf { it > 1e-9 } ?: 1.0
                for (k in 0..3) {
                    val y = size.height * k / 3f
                    drawLine(grid, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                }
                val pts = values.mapIndexed { i, v ->
                    Offset(
                        size.width * i / (values.size - 1).toFloat(),
                        (size.height - (v - min) / range * size.height).toFloat(),
                    )
                }
                val path = Path().apply {
                    moveTo(pts[0].x, pts[0].y)
                    pts.drop(1).forEach { lineTo(it.x, it.y) }
                }
                drawPath(path, color, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
                pts.forEach { drawCircle(color, 3.5.dp.toPx(), it) }
            }
        }
        Row(Modifier.fillMaxWidth()) {
            Text(startLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            Text(endLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Barras horizontais com rótulo (ex.: séries por grupo muscular). */
@Composable
fun HorizontalBars(items: List<Pair<String, Double>>, valueLabel: (Double) -> String, modifier: Modifier = Modifier) {
    val max = (items.maxOfOrNull { it.second } ?: 0.0).coerceAtLeast(1e-9)
    val color = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceVariant
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { (label, v) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, Modifier.weight(0.3f), style = MaterialTheme.typography.bodySmall, maxLines = 1)
                Canvas(Modifier.weight(0.55f).height(14.dp)) {
                    drawRoundRect(track, cornerRadius = CornerRadius(7.dp.toPx()))
                    val w = (v / max * size.width).toFloat()
                    if (w > 0f) drawRoundRect(color, size = Size(w, size.height), cornerRadius = CornerRadius(7.dp.toPx()))
                }
                Text(valueLabel(v), Modifier.weight(0.15f), textAlign = TextAlign.End, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
