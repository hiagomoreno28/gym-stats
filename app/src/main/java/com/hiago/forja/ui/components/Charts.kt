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
import androidx.compose.ui.graphics.nativeCanvas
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
                    val strong = highlightLast && i == n - 1
                    val top = if (strong) color else color.copy(alpha = 0.75f)
                    val bottom = if (strong) color.copy(alpha = 0.55f) else color.copy(alpha = 0.2f)
                    drawRoundRect(
                        androidx.compose.ui.graphics.Brush.verticalGradient(listOf(top, bottom), startY = size.height - h, endY = size.height),
                        Offset(x, size.height - h), Size(bw, h), CornerRadius(4.dp.toPx()),
                    )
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
                // área preenchida com degradê embaixo da linha
                val area = Path().apply {
                    addPath(path)
                    lineTo(pts.last().x, size.height)
                    lineTo(pts.first().x, size.height)
                    close()
                }
                drawPath(area, androidx.compose.ui.graphics.Brush.verticalGradient(listOf(color.copy(alpha = 0.35f), color.copy(alpha = 0f))))
                drawPath(path, color, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
                pts.forEach { drawCircle(color, 3.dp.toPx(), it) }
                drawCircle(color.copy(alpha = 0.3f), 8.dp.toPx(), pts.last())
                drawCircle(color, 4.5.dp.toPx(), pts.last())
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

/**
 * Gráfico de radar com duas séries (atual e anterior).
 * [axes] em sentido horário começando no canto superior esquerdo.
 */
@Composable
fun RadarChart(
    axes: List<String>,
    current: List<Double>,
    previous: List<Double>,
    modifier: Modifier = Modifier,
    currentColor: Color = MaterialTheme.colorScheme.primary,
    previousColor: Color = Color(0xFF9A9AA0),
) {
    val grid = MaterialTheme.colorScheme.outlineVariant
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val density = androidx.compose.ui.platform.LocalDensity.current
    val textPx = with(density) { 13.dp.toPx() }
    val max = (current + previous).maxOrNull()?.takeIf { it > 0 } ?: 1.0
    Canvas(modifier.fillMaxWidth().height(300.dp)) {
        val n = axes.size
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = minOf(size.width, size.height) / 2f * 0.72f
        fun angle(i: Int) = Math.toRadians(-120.0 + 360.0 / n * i)
        fun point(i: Int, frac: Double) = Offset(
            (cx + r * frac * kotlin.math.cos(angle(i))).toFloat(),
            (cy + r * frac * kotlin.math.sin(angle(i))).toFloat(),
        )
        // grade
        for (level in 1..5) {
            val p = Path()
            for (i in 0 until n) {
                val pt = point(i, level / 5.0)
                if (i == 0) p.moveTo(pt.x, pt.y) else p.lineTo(pt.x, pt.y)
            }
            p.close()
            drawPath(p, grid, style = Stroke(1.dp.toPx()))
        }
        for (i in 0 until n) drawLine(grid, Offset(cx, cy), point(i, 1.0), 1.dp.toPx())

        fun series(values: List<Double>, color: Color) {
            val p = Path()
            values.forEachIndexed { i, v ->
                val pt = point(i, (v / max).coerceIn(0.0, 1.0))
                if (i == 0) p.moveTo(pt.x, pt.y) else p.lineTo(pt.x, pt.y)
            }
            p.close()
            drawPath(p, color.copy(alpha = 0.28f))
            drawPath(p, color, style = Stroke(2.dp.toPx()))
        }
        series(previous, previousColor)
        series(current, currentColor)

        val paint = android.graphics.Paint().apply {
            isAntiAlias = true
            textSize = textPx
            this.color = android.graphics.Color.argb(
                (labelColor.alpha * 255).toInt(), (labelColor.red * 255).toInt(),
                (labelColor.green * 255).toInt(), (labelColor.blue * 255).toInt(),
            )
            textAlign = android.graphics.Paint.Align.CENTER
        }
        axes.forEachIndexed { i, label ->
            val pt = point(i, 1.2)
            drawContext.canvas.nativeCanvas.drawText(label, pt.x, pt.y + textPx / 3f, paint)
        }
    }
}
