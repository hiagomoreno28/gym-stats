package com.hiago.forja.ui.demo

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.cos
import kotlin.math.sin

private val FloorColor = Color(0x33FFFFFF)
private val Outline = Color(0xFF0A0A0C)

/**
 * Demonstração 3D do exercício, desenhada em código: boneco articulado + equipamento,
 * com câmera girando devagar. Arraste para os lados para girar.
 */
@Composable
fun ExerciseDemo(
    name: String,
    group: String,
    modifier: Modifier = Modifier,
    animate: Boolean = true,
) {
    val demo = remember(name, group) { DemoLibrary.forExercise(name, group) }
    val highlight = remember(group) { highlightFor(group) }
    val frame = remember(demo) { demo.frame() }
    var dragYaw by remember { mutableFloatStateOf(0f) }

    val t: Float
    val sway: Float
    if (animate) {
        val tr = rememberInfiniteTransition(label = "demo")
        val tv by tr.animateFloat(0f, 1f, infiniteRepeatable(tween(demo.periodMs, easing = LinearEasing)), label = "t")
        val sv by tr.animateFloat(-1f, 1f, infiniteRepeatable(tween(6000, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "sway")
        t = tv; sway = sv
    } else {
        t = 0.5f; sway = 0f
    }

    val clipped = modifier.clipToBounds()
    val canvasModifier = if (animate) clipped.pointerInput(Unit) {
        detectHorizontalDragGestures { _, d -> dragYaw += d * 0.5f }
    } else clipped

    Canvas(canvasModifier) {
        val body = solve(demo.poseAt(t))
        drawScene(buildScene(demo, body, highlight), 35f + sway * 22f + dragYaw, frame, thin = !animate)
    }
}

private class Item(val a: Offset, val b: Offset, val width: Float, val color: Color, val depth: Float, val ball: Boolean)

private fun DrawScope.drawScene(prims: List<Prim>, yawDeg: Float, frame: Frame, thin: Boolean) {
    val yaw = Math.toRadians(yawDeg.toDouble()).toFloat()
    val pitch = Math.toRadians(14.0).toFloat()
    val cy = cos(yaw); val sy = sin(yaw); val cp = cos(pitch); val sp = sin(pitch)
    val camDist = frame.radius * 3.2f
    val focal = minOf(size.width, size.height) * 0.5f * camDist / (frame.radius * 1.05f)
    val cx = size.width / 2f
    val cyScreen = size.height / 2f

    fun project(v: V): Pair<Offset, Float> {
        val p = v - frame.center
        val x1 = p.x * cy + p.z * sy
        val z1 = -p.x * sy + p.z * cy
        val y2 = p.y * cp - z1 * sp
        val z2 = p.y * sp + z1 * cp
        val depth = camDist - z2
        return Offset(cx + x1 * focal / depth, cyScreen - y2 * focal / depth) to depth
    }

    // chão
    val fc = V(frame.center.x, 0f, frame.center.z)
    val ext = frame.radius * 0.9f
    for (i in 0..4) {
        val f = -ext + 2 * ext * i / 4
        drawLine(FloorColor, project(fc + V(f, 0f, -ext)).first, project(fc + V(f, 0f, ext)).first, 1.5f)
        drawLine(FloorColor, project(fc + V(-ext, 0f, f)).first, project(fc + V(ext, 0f, f)).first, 1.5f)
    }

    // sombra no chão
    run {
        val (c, _) = project(V(frame.center.x, 0f, frame.center.z))
        val r = frame.radius * focal / camDist * 0.55f
        drawOval(Color(0x55000000), Offset(c.x - r, c.y - r * 0.3f), androidx.compose.ui.geometry.Size(2 * r, r * 0.6f))
    }

    val items = prims.map { pr ->
        val (a, da) = project(pr.p)
        val (b, db) = project(pr.q)
        val d = (da + db) / 2f
        Item(a, b, pr.width * focal / d, Color(pr.color), d, pr.ball)
    }
    if (items.isEmpty()) return
    val near = items.minOf { it.depth }
    val far = items.maxOf { it.depth }
    val range = (far - near).takeIf { it > 1e-3f } ?: 1f
    val minW = if (thin) 1.2f else 2f
    items.sortedByDescending { it.depth }.forEach { item ->
        val shade = 1f - (item.depth - near) / range
        val col = lerp(lerp(item.color, Color.Black, 0.45f), item.color, 0.35f + 0.65f * shade)
        val w = maxOf(item.width, minW)
        // contorno escuro para separar braços, pernas e equipamento
        val edge = if (thin) 1.2f else 2.6f
        if (item.ball) drawCircle(Outline, w + edge * 0.5f, item.a)
        else drawLine(Outline, item.a, item.b, w + edge, cap = StrokeCap.Round)
        if (item.ball) drawCircle(col, w, item.a)
        else drawLine(col, item.a, item.b, w, cap = StrokeCap.Round)
    }
}

/** Miniatura parada (quadro do meio do movimento) num círculo. */
@Composable
fun ExerciseThumb(
    name: String,
    group: String,
    size: androidx.compose.ui.unit.Dp,
    background: Color = androidx.compose.material3.MaterialTheme.colorScheme.surfaceVariant,
) {
    androidx.compose.foundation.layout.Box(
        Modifier.size(size).clip(CircleShape).background(background),
    ) {
        ExerciseDemo(name, group, Modifier.fillMaxSize(), animate = false)
    }
}

/** Demonstração grande num diálogo (usada na tela de treino). */
@Composable
fun ExerciseDemoDialog(name: String, group: String, onDismiss: () -> Unit) {
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        androidx.compose.material3.Card(
            colors = androidx.compose.material3.CardDefaults.cardColors(
                containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerHigh,
            ),
        ) {
            androidx.compose.foundation.layout.Column(Modifier.padding(16.dp)) {
                androidx.compose.material3.Text(
                    name,
                    style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                )
                ExerciseDemo(name, group, Modifier.fillMaxWidth().height(320.dp))
                androidx.compose.material3.Text(
                    "Arraste para os lados para girar",
                    style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                    color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                )
                androidx.compose.material3.TextButton(onClick = onDismiss, modifier = Modifier.align(androidx.compose.ui.Alignment.End)) {
                    androidx.compose.material3.Text("Fechar")
                }
            }
        }
    }
}
