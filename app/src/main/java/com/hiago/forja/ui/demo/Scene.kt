package com.hiago.forja.ui.demo

/** Primitiva 3D: segmento grosso (ou bola, se [ball]). Cores em ARGB. */
class Prim(val p: V, val q: V, val width: Float, val color: Long, val ball: Boolean = false)

const val BODY = 0xFFD5D8DFL
const val HIGHLIGHT = 0xFFFF7A1AL
const val METAL = 0xFF9AA0AAL
const val PLATE = 0xFF4A505AL
const val PAD = 0xFF5B4A8AL
const val FRAME = 0xFF6E737CL
const val CABLE = 0xFFBFC3CAL

/** Monta a cena (boneco + equipamento) para uma pose já resolvida. */
fun buildScene(demo: Demo, body: Body, highlight: Set<Part>): List<Prim> {
    val items = mutableListOf<Prim>()
    fun seg(p: V, q: V, w: Float, color: Long) { items += Prim(p, q, w, color) }
    fun ball(p: V, r: Float, color: Long) { items += Prim(p, p, r, color, true) }
    fun c(part: Part) = if (part in highlight) HIGHLIGHT else BODY

    // ---- corpo ----
    seg(body.pelvis, body.neck, 0.2f, c(Part.TORSO))
    seg(body.pelvis + body.up * 0.3f, body.neck - body.up * 0.05f, 0.24f, c(Part.TORSO))
    seg(body.shL, body.shR, 0.11f, c(Part.SHOULDERS).takeIf { Part.SHOULDERS in highlight } ?: c(Part.TORSO))
    seg(body.hipL, body.hipR, 0.14f, c(Part.HIPS))
    seg(body.neck, body.head, 0.07f, BODY)
    ball(body.head, 0.115f, BODY)
    for ((sh, el, hand) in listOf(Triple(body.shL, body.elL, body.handL), Triple(body.shR, body.elR, body.handR))) {
        seg(sh, el, 0.085f, c(Part.UPPER_ARM))
        seg(el, hand, 0.07f, c(Part.FOREARM))
        ball(hand, 0.04f, BODY)
    }
    for ((hip, knee, ankle, toe) in listOf(
        listOf(body.hipL, body.kneeL, body.ankleL, body.toeL),
        listOf(body.hipR, body.kneeR, body.ankleR, body.toeR),
    )) {
        seg(hip, knee, 0.12f, c(Part.THIGH))
        seg(knee, ankle, 0.09f, c(Part.SHIN))
        seg(ankle, toe, 0.06f, BODY)
    }

    // ---- equipamento ----
    val midHands = (body.handL + body.handR) * 0.5f
    val handAxis = (body.handL - body.handR).let { if (it.len() < 0.05f) V(1f, 0f, 0f) else it.norm() }
    fun down(p: V) = V(p.x, 0f, p.z)
    for (prop in demo.props) when (prop) {
        is Prop.Barbell -> {
            val half = prop.length / 2f
            seg(midHands - handAxis * half, midHands + handAxis * half, 0.035f, METAL)
            val ps = (prop.length / 1.5f).coerceIn(0.55f, 1f)
            if (prop.plates) for (s in listOf(-1f, 1f)) {
                val at = midHands + handAxis * (s * (half - 0.14f))
                seg(at - handAxis * 0.03f, at + handAxis * 0.03f, 0.32f * ps, PLATE)
                val at2 = midHands + handAxis * (s * (half - 0.2f))
                seg(at2 - handAxis * 0.02f, at2 + handAxis * 0.02f, 0.22f * ps, PLATE)
            }
        }
        Prop.Dumbbells -> for (h in listOf(body.handL, body.handR)) {
            val ax = V(1f, 0f, 0f)
            seg(h - ax * 0.1f, h + ax * 0.1f, 0.03f, METAL)
            for (s in listOf(-1f, 1f)) {
                val at = h + ax * (s * 0.11f)
                seg(at - ax * 0.03f, at + ax * 0.03f, 0.15f, PLATE)
            }
        }
        Prop.Grips -> for (h in listOf(body.handL, body.handR)) {
            seg(h - V(0f, 0.06f, 0f), h + V(0f, 0.06f, 0f), 0.04f, PLATE)
        }
        is Prop.Bench -> {
            val off = if (prop.prone) body.fwd * 0.15f else body.fwd * -0.15f
            val start = body.pelvis - body.up * 0.25f + off
            val end = body.neck + body.up * 0.05f + off
            seg(start, end, 0.28f, PAD)
            if (prop.legs) {
                val knees = (body.kneeL + body.kneeR) * 0.5f
                seg(start, V(knees.x, start.y, knees.z), 0.28f, PAD)
            }
            if (prop.seat) {
                val s0 = body.pelvis + V(0f, -0.14f, -0.05f)
                seg(s0, s0 + V(0f, 0f, 0.3f), 0.28f, PAD)
                seg(s0 + V(0f, -0.05f, 0.1f), down(s0) + V(0f, 0f, 0.1f), 0.06f, FRAME)
            }
            for (p in listOf(start, end)) if (p.y > 0.08f) seg(p - V(0f, 0.08f, 0f), down(p), 0.05f, FRAME)
        }
        is Prop.Seat -> {
            val knees = (body.kneeL + body.kneeR) * 0.5f
            val s0 = body.pelvis + V(0f, -0.13f, -0.08f)
            val s1 = V(knees.x, s0.y, s0.z + 0.32f)
            seg(s0, s1, 0.32f, PAD)
            val mid = (s0 + s1) * 0.5f
            seg(mid - V(0f, 0.05f, 0f), down(mid), 0.07f, FRAME)
            if (prop.back) {
                val b0 = body.pelvis - body.fwd * 0.16f + body.up * 0.05f
                val b1 = body.neck - body.fwd * 0.16f
                seg(b0, b1, 0.3f, PAD)
                seg(b0, s0, 0.05f, FRAME)
            }
        }
        Prop.BackPad -> {
            seg(body.pelvis - body.fwd * 0.16f, body.neck - body.fwd * 0.16f + body.up * 0.05f, 0.3f, PAD)
            seg(body.shL + V(0f, 0.05f, 0f), body.shR + V(0f, 0.05f, 0f), 0.08f, PAD)
        }
        is Prop.Cable -> {
            val top = prop.anchor
            if (prop.split > 0f) {
                for ((h, s) in listOf(body.handL to 1f, body.handR to -1f)) {
                    val a = top + V(prop.split * s, 0f, 0f)
                    seg(h, a, 0.012f, CABLE)
                    seg(down(a), a + V(0f, 0.15f, 0f), 0.06f, FRAME)
                    ball(a, 0.045f, METAL)
                }
            } else {
                val from = if (prop.center) midHands else body.handL
                seg(from, top, 0.012f, CABLE)
                if (!prop.center) seg(body.handR, top, 0.012f, CABLE)
                seg(down(top) + V(0f, 0f, 0.12f), V(top.x, maxOf(top.y + 0.15f, 2.2f), top.z + 0.12f), 0.045f, FRAME)
                ball(top, 0.045f, METAL)
            }
        }
        Prop.PullBar -> {
            seg(midHands - V(0.75f, 0f, 0f), midHands + V(0.75f, 0f, 0f), 0.04f, METAL)
            for (s in listOf(-0.75f, 0.75f)) seg(midHands + V(s, 0f, 0f), down(midHands) + V(s, 0f, 0f), 0.05f, FRAME)
        }
        Prop.DipBars -> for (h in listOf(body.handL, body.handR)) {
            seg(h - V(0f, 0.03f, 0.35f), h + V(0f, -0.03f, 0.35f), 0.045f, METAL)
            seg(h + V(0f, -0.03f, 0.3f), down(h) + V(0f, 0f, 0.3f), 0.05f, FRAME)
            seg(h + V(0f, -0.03f, -0.3f), down(h) + V(0f, 0f, -0.3f), 0.05f, FRAME)
        }
        Prop.Roller -> {
            val at = (body.ankleL + body.ankleR) * 0.5f + body.fwd * 0.07f
            seg(at - V(0.22f, 0f, 0f), at + V(0.22f, 0f, 0f), 0.11f, PAD)
        }
        Prop.Platform -> {
            // placa plana perpendicular às pernas
            val at = (body.toeL + body.toeR + body.ankleL + body.ankleR) * 0.25f + (body.toeL - body.ankleL).norm() * 0.0f
            val legDir = (at - body.pelvis).norm()
            val x = V(1f, 0f, 0f)
            val v = legDir.cross(x).norm()
            for (k in -3..3) {
                val o = at + legDir * 0.04f + v * (k * 0.06f)
                seg(o - x * 0.3f, o + x * 0.3f, 0.06f, FRAME)
            }
        }
        Prop.HipBar -> {
            val at = body.pelvis + body.fwd * 0.14f
            seg(at - V(0.75f, 0f, 0f), at + V(0.75f, 0f, 0f), 0.035f, METAL)
            for (s in listOf(-0.6f, 0.6f)) seg(at + V(s - 0.03f, 0f, 0f), at + V(s + 0.03f, 0f, 0f), 0.32f, PLATE)
        }
        Prop.PreacherPad -> {
            // apoio inclinado sob os braços
            val e = (body.elL + body.elR) * 0.5f
            val sh = (body.shL + body.shR) * 0.5f
            val d = (e - sh).norm()
            val n = V(0f, -d.z, d.y).let { if (it.y > 0) it * -1f else it }.norm()
            val a = sh + d * 0.06f + n * 0.07f
            val b = e + d * 0.04f + n * 0.07f
            for (x in listOf(-0.16f, 0f, 0.16f)) seg(a + V(x, 0f, 0f), b + V(x, 0f, 0f), 0.12f, PAD)
            seg(b, down(b), 0.06f, FRAME)
        }
        Prop.Pedals -> {
            val saddle = body.pelvis + V(0f, -0.11f, -0.02f)
            seg(saddle + V(0f, 0f, -0.1f), saddle + V(0f, 0f, 0.12f), 0.13f, PAD)
            seg(saddle, V(saddle.x, 0f, saddle.z - 0.1f), 0.05f, FRAME)
            val c = (body.ankleL + body.ankleR) * 0.5f
            seg(body.ankleL, body.ankleR, 0.03f, METAL)
            ball(c, 0.07f, FRAME)
            seg(c, (body.pelvis + c) * 0.5f + V(0f, -0.1f, 0f), 0.05f, FRAME)
            seg(c + V(0f, 0f, 0.15f), V(c.x, 0.9f, c.z + 0.35f), 0.05f, FRAME)
            seg(V(-0.25f, 1.02f, 0.5f), V(0.25f, 1.02f, 0.5f), 0.04f, METAL)
            seg(V(c.x, 0f, c.z - 0.3f), V(c.x, 0f, c.z + 0.4f), 0.08f, FRAME)
        }
        Prop.ShoulderPad -> {
            val at = body.neck - body.fwd * 0.14f
            val p0 = V(0f, at.y, at.z - 0.25f)
            val p1 = V(0f, at.y, at.z + 0.05f)
            seg(p0, p1, 0.3f, PAD)
            seg((p0 + p1) * 0.5f, down((p0 + p1) * 0.5f), 0.08f, FRAME)
        }
    }

    return items
}

/** Partes do corpo que podem ficar destacadas (músculo trabalhado). */
enum class Part { TORSO, SHOULDERS, UPPER_ARM, FOREARM, THIGH, SHIN, HIPS }

fun highlightFor(group: String): Set<Part> = when (group) {
    "Peito", "Costas", "Abdômen" -> setOf(Part.TORSO)
    "Ombros" -> setOf(Part.SHOULDERS, Part.UPPER_ARM)
    "Bíceps", "Tríceps" -> setOf(Part.UPPER_ARM)
    "Pernas" -> setOf(Part.THIGH, Part.SHIN, Part.HIPS)
    "Cardio" -> setOf(Part.THIGH, Part.SHIN)
    else -> emptySet()
}

private fun smooth(u: Float): Float {
    val x = u.coerceIn(0f, 1f)
    return x * x * (3 - 2 * x)
}

/** Pesos de Catmull-Rom: curva suave passando pelos quadros-chave. */
private fun catmull(t: Float): List<Float> {
    val t2 = t * t
    val t3 = t2 * t
    return listOf((-t3 + 2 * t2 - t) / 2f, (3 * t3 - 5 * t2 + 2) / 2f, (-3 * t3 + 4 * t2 + t) / 2f, (t3 - t2) / 2f)
}

private fun Demo.along(s: Float): Rig {
    val n = keys.size
    if (n == 1) return keys[0]
    val x = s.coerceIn(0f, 1f) * (n - 1)
    val i = minOf(x.toInt(), n - 2)
    val f = x - i
    val idx = listOf(i - 1, i, i + 1, i + 2).map { it.coerceIn(0, n - 1) }
    return Rig.mix(idx.map { keys[it] }, catmull(f))
}

/**
 * Pose do momento [t] (0..1). Movimento normal: pausa curta no início, fase de ida,
 * pausa curta no fim e volta um pouco mais lenta (controlando o peso).
 */
fun Demo.poseAt(t: Float): Rig {
    if (loop) {
        val n = keys.size
        val x = (t - kotlin.math.floor(t)) * n
        val i = x.toInt() % n
        val f = x - x.toInt()
        val idx = listOf(i - 1, i, i + 1, i + 2).map { ((it % n) + n) % n }
        return Rig.mix(idx.map { keys[it] }, catmull(f))
    }
    val s = when {
        t < 0.06f -> 0f
        t < 0.46f -> smooth((t - 0.06f) / 0.40f)
        t < 0.54f -> 1f
        else -> 1f - smooth((t - 0.54f) / 0.46f)
    }
    return along(s)
}

/** Centro e raio que enquadram o movimento inteiro. */
class Frame(val center: V, val radius: Float)

fun Demo.frame(): Frame {
    val pts = mutableListOf<V>()
    for (i in 0..8) pts += solve(poseAt(i / 16f)).points()
    if (loop) for (i in 0..8) pts += solve(poseAt(0.5f + i / 16f)).points()
    pts += V(0f, 0f, 0f)
    val c = V(
        (pts.minOf { it.x } + pts.maxOf { it.x }) / 2f,
        (pts.minOf { it.y } + pts.maxOf { it.y }) / 2f,
        (pts.minOf { it.z } + pts.maxOf { it.z }) / 2f,
    )
    return Frame(c, pts.maxOf { (it - c).len() } + 0.15f)
}
