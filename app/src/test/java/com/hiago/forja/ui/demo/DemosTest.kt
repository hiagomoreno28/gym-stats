package com.hiago.forja.ui.demo

import com.hiago.forja.data.Seed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** As demonstrações são só contas até a hora de desenhar, então dá para conferir as poses sem celular. */
class DemosTest {
    private val named = Seed.exercises.map { it.name to it.muscleGroup } + listOf(
        "Bench Press (Barbell)" to "Peito", "Chest Fly (Dumbbell)" to "Peito", "Push Up" to "Peito",
        "Lat Pulldown (Cable)" to "Costas", "Bent Over Row (Barbell)" to "Costas", "Pull Up" to "Costas", "Remada na fita de suspensão" to "Costas",
        "Shoulder Press (Dumbbell)" to "Ombros", "Lateral Raise (Cable)" to "Ombros", "Halo em volta da cabeça (kettlebell)" to "Ombros",
        "Hammer Curl (Dumbbell)" to "Bíceps", "Rosca direta (fita de suspensão)" to "Bíceps", "Rosca de punho sentado" to "Bíceps",
        "Triceps Pushdown" to "Tríceps", "Skullcrusher (Dumbbell)" to "Tríceps", "Tríceps no banco" to "Tríceps",
        "Squat (Barbell)" to "Pernas", "Agachamento e empurrada na landmine" to "Pernas", "Levantamento terra sumô" to "Pernas",
        "Abdução de quadril deitado" to "Pernas", "Coice de glúteo no chão" to "Pernas", "Panturrilha no leg press" to "Pernas",
        "Prancha lateral" to "Abdômen", "Russian Twist" to "Abdômen", "Abdominal com roda" to "Abdômen",
        "Remo (máquina)" to "Cardio", "Pular corda" to "Cardio", "Burpee" to "Cardio", "Agachamento com salto" to "Pernas", "Corrida" to "Cardio", "Arranco" to "Outros",
    )

    private val demos = named.map { (n, g) -> n to DemoLibrary.forExercise(n, g) }

    @Test
    fun exerciciosConhecidosTemMovimentoProprio() {
        for ((n, d) in demos) assertFalse(n, d.id.startsWith("parado"))
    }

    @Test
    fun nomeDesconhecidoMostraOCorpoParadoComOGrupo() {
        val d = DemoLibrary.forExercise("Exercício inventado", "Bíceps")
        assertTrue(d.id.startsWith("parado"))
        assertEquals(setOf(Muscle.BICEPS), d.main)
        // "neck curl" não é rosca de bíceps
        assertTrue(DemoLibrary.forExercise("Lying Neck Curls", "Outros").id.startsWith("parado"))
    }

    @Test
    fun poses() {
        for ((n, d) in demos) {
            for (i in 0..24) {
                val rig = d.poseAt(i / 24f)
                val b = solve(rig)
                assertTrue("$n: osso inválido", b.bones.all { it.isFinite() })
                assertTrue("$n: pega impossível (${b.maxTwist} graus)", b.maxTwist < 165f)
                for (p in b.points()) assertTrue("$n: corpo abaixo do chão em ${p.y}", p.y > -0.03f)
                // as juntas não esticam os ossos
                assertEquals(n, UPPER_ARM, (b.elL - b.shL).len(), 0.002f)
                assertEquals(n, SHIN, (b.ankleR - b.kneeR).len(), 0.002f)
            }
            val f = d.frame()
            assertTrue(n, f.halfHeight in 0.2f..2.5f && f.radius in 0.2f..2.5f)
        }
    }

    @Test
    fun animacaoFechaOCiclo() {
        for ((n, d) in demos) {
            val a = solve(d.poseAt(0f)).points()
            val b = solve(d.poseAt(0.9999f)).points()
            for (i in a.indices) assertTrue(n, (a[i] - b[i]).len() < 0.01f)
        }
    }

    @Test
    fun malhaCombinaComOEsqueleto() {
        val m = BodyMesh(File("src/main/assets/boneco.bin").inputStream())
        assertEquals(Muscle.entries.size, m.muscles)
        assertTrue(m.vertices < 65536)
        val rest = listOf(Rest.hips) + Rest.spine + listOf(Rest.neck, Rest.head)
        for (i in rest.indices) assertTrue("articulação $i", (rest[i] - m.joints[i]).len() < 0.001f)
        // cada músculo pinta algum pedaço do corpo
        val points = IntArray(256)
        for (i in 0 until m.texWidth * m.texHeight) points[m.paint.get(i * 4).toInt() and 255]++
        for (k in Muscle.entries) {
            assertTrue(k.name, points[k.ordinal + 1] > 1500)
            assertEquals(1f, m.highlight(setOf(k), emptySet())[k.ordinal + 1])
        }
    }

    /** Barra, halter e anilha na mão não podem atravessar coxas, tronco e cabeça. */
    @Test
    fun pesoNaoAtravessaOCorpo() {
        val m = BodyMesh(File("src/main/assets/boneco.bin").inputStream())
        val solid = setOf(0, 1, 2, 3, Bone.HEAD) + listOf(Bone.LEFT, Bone.RIGHT).flatMap { listOf(it + Bone.THIGH_A, it + Bone.THIGH_B, it + Bone.SHIN) }
        val skin = (0 until m.vertices step 3).filter { (m.skin.get(it * 8).toInt() and 255) in solid }
        for ((name, group) in named) {
            val d = DemoLibrary.forExercise(name, group)
            for (t in 0..6) {
                val b = solve(d.poseAt(t / 6f))
                val held = buildScene(d, b).filter { it.hand != 0 }
                if (held.isEmpty()) continue
                for (i in skin) {
                    val p = FloatArray(3) { m.shape.getShort(i * 12 + it * 2) / 15000f }
                    val q = FloatArray(3)
                    for (k in 0..3) {
                        val w = (m.skin.get(i * 8 + 4 + k).toInt() and 255) / 255f
                        val o = (m.skin.get(i * 8 + k).toInt() and 255) * 12
                        if (w > 0f) for (c in 0..2) q[c] += w * (b.bones[o + c * 4] * p[0] + b.bones[o + c * 4 + 1] * p[1] + b.bones[o + c * 4 + 2] * p[2] + b.bones[o + c * 4 + 3])
                    }
                    for (h in held) {
                        val v = V(q[0], q[1], q[2]) - h.center
                        val x = v.dot(h.rot.a); val z = v.dot(h.rot.c)
                        val deep = minOf(h.half.x - kotlin.math.sqrt(x * x + z * z), h.half.y - kotlin.math.abs(v.dot(h.rot.b)))
                        assertTrue("$name: peso ${(deep * 1000).toInt()} mm dentro do corpo", deep < 0.02f)
                    }
                }
            }
        }
    }
}
