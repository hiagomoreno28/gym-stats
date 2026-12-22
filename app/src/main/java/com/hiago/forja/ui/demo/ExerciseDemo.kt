package com.hiago.forja.ui.demo

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog

/**
 * Demonstração 3D do exercício: corpo humano em movimento com os músculos trabalhados em laranja.
 * A câmera balança devagar; arraste para os lados para girar.
 */
@Composable
fun ExerciseDemo(name: String, group: String, modifier: Modifier = Modifier) {
    val demo = remember(name, group) { DemoLibrary.forExercise(name, group) }
    if (DemoEngine.broken) {
        Box(modifier, contentAlignment = Alignment.Center) {
            Text(
                "Este aparelho não conseguiu mostrar a animação.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }
    var view by remember { mutableStateOf<DemoView?>(null) }
    AndroidView(
        factory = { DemoView(it).also { v -> view = v } },
        modifier = modifier
            .clipToBounds()
            .semantics { contentDescription = "Demonstração de $name" }
            .pointerInput(Unit) { detectHorizontalDragGestures { _, d -> view?.turn(-d * 0.18f) } },
        update = { it.demo = demo },
    )
}

/** Miniatura parada (perto do fim do movimento) num círculo. */
@Composable
fun ExerciseThumb(name: String, group: String, size: Dp, background: Color = MaterialTheme.colorScheme.surfaceVariant) {
    val context = LocalContext.current
    val px = with(LocalDensity.current) { size.roundToPx() }
    Box(Modifier.size(size).clip(CircleShape).background(background)) {
        key(name, group, px) {
            val image by produceState(DemoEngine.cachedThumb(name, group, px)) {
                if (value == null) value = DemoEngine.thumb(context, name, group, px)
            }
            image?.let { b -> Image(remember(b) { b.asImageBitmap() }, contentDescription = null, Modifier.fillMaxSize().padding(2.dp)) }
        }
    }
}

/** Demonstração grande num diálogo (usada na tela de treino). */
@Composable
fun ExerciseDemoDialog(name: String, group: String, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
            Column(Modifier.padding(16.dp)) {
                Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                ExerciseDemo(name, group, Modifier.fillMaxWidth().height(340.dp))
                Text(
                    "Arraste para os lados para girar",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text("Fechar") }
            }
        }
    }
}
