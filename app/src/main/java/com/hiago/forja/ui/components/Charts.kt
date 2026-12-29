package com.hiago.forja.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hiago.forja.ui.theme.Laranja

/** Barras simples: a última (período atual) em laranja vivo, as outras apagadas. Rótulos vazios são pulados. */
@Composable
fun BarChart(values: List<Double>, labels: List<String>, modifier: Modifier = Modifier) {
    val max = (values.maxOrNull() ?: 0.0).coerceAtLeast(1e-9)
    val grid = MaterialTheme.colorScheme.outlineVariant
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().height(130.dp)) {
            if (values.isEmpty()) return@Canvas
            val n = values.size
            val gap = (if (n > 30) 2.dp else 6.dp).toPx()
            val bw = (size.width - gap * (n - 1)) / n
            val r = CornerRadius(minOf(4.dp.toPx(), bw / 3))
            values.forEachIndexed { i, v ->
                val x = i * (bw + gap)
                val h = (v / max * size.height).toFloat()
                if (h > 0f) drawPath(
                    Path().apply { addRoundRect(RoundRect(x, size.height - h, x + bw, size.height, topLeftCornerRadius = r, topRightCornerRadius = r)) },
                    if (i == n - 1) Laranja else BarraApagada,
                )
            }
            drawLine(grid, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
        }
        val shown = labels.filter { it.isNotEmpty() }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) { shown.forEach { Hint(it) } }
    }
}

private val BarraApagada = Color(0xFF8A430F)

/** Linha simples, com o ponto atual marcado. */
@Composable
fun LineChart(
    values: List<Double>,
    startLabel: String,
    endLabel: String,
    valueLabel: (Double) -> String,
    modifier: Modifier = Modifier,
) {
    if (values.size < 2) {
        Box(modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) { Hint("Poucos dados ainda. O gráfico aparece a partir de dois registros.", align = TextAlign.Center) }
        return
    }
    val grid = MaterialTheme.colorScheme.outlineVariant
    val min = values.min()
    val max = values.max()
    Column(modifier) {
        Hint(valueLabel(max))
        Canvas(Modifier.fillMaxWidth().height(130.dp).padding(vertical = 4.dp)) {
            drawLine(grid, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx())
            drawLine(grid, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
            val side = 5.dp.toPx()
            val range = max - min
            val pts = values.mapIndexed { i, v ->
                val frac = if (range > 1e-9) (v - min) / range else 0.5
                Offset(side + (size.width - 2 * side) * i / (values.size - 1), (size.height - side - frac * (size.height - 2 * side)).toFloat())
            }
            val path = Path().apply {
                moveTo(pts[0].x, pts[0].y)
                pts.drop(1).forEach { lineTo(it.x, it.y) }
            }
            drawPath(path, Laranja, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawCircle(Laranja, 5.dp.toPx(), pts.last())
        }
        Row(Modifier.fillMaxWidth()) {
            Hint(startLabel, Modifier.weight(1f))
            Hint(valueLabel(min), Modifier.weight(1f), align = TextAlign.Center)
            Hint(endLabel, Modifier.weight(1f), align = TextAlign.End)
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
    val labelColor = MaterialTheme.colorScheme.onSurface
    val density = LocalDensity.current
    val textPx = with(density) { 13.dp.toPx() }
    val max = (current + previous).maxOrNull()?.takeIf { it > 0 } ?: 1.0
    Canvas(modifier.fillMaxWidth().height(260.dp)) {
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
        for (level in 1..3) {
            val p = Path()
            for (i in 0 until n) {
                val pt = point(i, level / 3.0)
                if (i == 0) p.moveTo(pt.x, pt.y) else p.lineTo(pt.x, pt.y)
            }
            p.close()
            drawPath(p, grid, style = Stroke(1.dp.toPx()))
        }

        fun series(values: List<Double>, color: Color, dashed: Boolean) {
            val p = Path()
            values.forEachIndexed { i, v ->
                val pt = point(i, (v / max).coerceIn(0.0, 1.0))
                if (i == 0) p.moveTo(pt.x, pt.y) else p.lineTo(pt.x, pt.y)
            }
            p.close()
            if (!dashed) drawPath(p, color.copy(alpha = 0.25f))
            val dash = if (dashed) PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())) else null
            drawPath(p, color, style = Stroke((if (dashed) 1.5.dp else 2.5.dp).toPx(), pathEffect = dash))
        }
        series(current, currentColor, dashed = false)
        series(previous, previousColor, dashed = true)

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
