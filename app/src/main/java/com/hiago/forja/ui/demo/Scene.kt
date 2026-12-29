package com.hiago.forja.ui.demo

import kotlin.math.floor

/**
 * Peça de equipamento: caixa ou cilindro de cantos arredondados, com centro, giro e meia-medida em cada eixo.
 * No cilindro o eixo é o y da peça e half.x é o raio. [gloss] 0 = fosco (estofado), 1 = metal polido.
 */
class Piece(val box: Boolean, val center: V, val rot: Rot, val half: V, val round: Float, val color: Int, val gloss: Float) {
    /** está na mão: 1 = esquerda, 2 = direita, 3 = nas duas (barra) */
    var hand = 0
}

const val STEEL = 0xC4C9D2
const val IRON = 0x34373E
const val RUBBER = 0x1D1F24
const val PAD = 0x2A2D35
const val FRAME = 0x6B717C
const val ACCENT = 0xFF6A1A

/**
 * Recebe as peças de um quadro da animação. [moments] = o corpo em alguns momentos do movimento, para saber de quanto
 * a polia já foi puxada.
 */
class Scene(private val moments: List<Body> = emptyList()) {
    /** quanto a medida [f] (comprimento de um cabo) cresceu em relação ao menor valor do movimento */
    fun pulled(b: Body, f: (Body) -> Float): Float = (f(b) - (moments.minOfOrNull(f) ?: f(b))).coerceAtLeast(0f)

    val pieces = ArrayList<Piece>()
    /** quanto de cabo já foi puxado neste quadro */
    var cableTravel = 0f

    /** Marca como "na mão" as peças desenhadas por [draw]. */
    fun inHand(hand: Int, draw: Scene.() -> Unit) {
        val from = pieces.size
        draw()
        for (i in from until pieces.size) pieces[i].hand = hand
    }

    fun rod(p: V, q: V, r: Float, color: Int = STEEL, gloss: Float = 0.9f) {
        val d = q - p
        if (d.len() < 1e-4f) return
        pieces += Piece(false, (p + q) * 0.5f, axisY(d.norm()), V(r, d.len() / 2, r), r * 0.35f, color, gloss)
    }

    /** disco (anilha, polia) com eixo [axis] */
    fun disc(c: V, axis: V, r: Float, halfThick: Float, color: Int = IRON, gloss: Float = 0.45f) {
        pieces += Piece(false, c, axisY(axis.norm()), V(r, halfThick, r), minOf(halfThick, r) * 0.55f, color, gloss)
    }

    fun ball(c: V, r: Float, color: Int = STEEL, gloss: Float = 0.8f) {
        pieces += Piece(false, c, Rot.ID, V(r, r, r), r, color, gloss)
    }

    fun box(c: V, half: V, rot: Rot = Rot.ID, round: Float = 0.02f, color: Int = PAD, gloss: Float = 0.2f) {
        pieces += Piece(true, c, rot, half, minOf(round, half.x, minOf(half.y, half.z)), color, gloss)
    }

    /** viga quadrada de estrutura entre dois pontos */
    fun beam(p: V, q: V, half: Float = 0.025f, color: Int = FRAME) {
        val d = q - p
        if (d.len() < 1e-4f) return
        pieces += Piece(true, (p + q) * 0.5f, axisY(d.norm()), V(half, d.len() / 2 + half, half), 0.006f, color, 0.55f)
    }

    /** estofado comprido de [p] a [q] (linha do centro), com a face virada para [n] */
    fun pad(p: V, q: V, n: V, width: Float = 0.27f, thick: Float = 0.07f, color: Int = PAD) {
        val d = (q - p).norm()
        val up = n.perp(d)
        box((p + q) * 0.5f, V(width / 2, thick / 2, (q - p).len() / 2), Rot(up.cross(d), up, d), 0.022f, color)
    }

    private fun axisY(d: V): Rot {
        val z = V.FWD.perp(d, V.UP)
        return Rot(d.cross(z), d, z)
    }
}

typealias Prop = Scene.(Body) -> Unit

/** Músculos pintados na malha, na ordem gravada por tools/boneco/gerar.py. */
enum class Muscle {
    DELT_FRONT, DELT_SIDE, DELT_REAR, BICEPS, TRICEPS, FOREARM, CHEST, ABS, OBLIQUES, LATS, TRAPS, LOWER_BACK,
    GLUTES, QUADS, HAMSTRINGS, ADDUCTORS, ABDUCTORS, CALVES,
}

/**
 * Demonstração: quadros-chave do movimento (do início até o fim da fase principal).
 * Normal: vai e volta com pausas curtas. [loop]: anda em círculo pelos quadros (caminhada, bicicleta).
 * [main] = músculos que mais trabalham (laranja forte); [help] = os que ajudam (laranja suave).
 * [yaw] = de onde a câmera olha, em graus (0 = de frente, 90 = do lado esquerdo do boneco, 180 = de costas).
 */
class Demo(
    val id: String,
    val keys: List<Rig>,
    val main: Set<Muscle>,
    val help: Set<Muscle> = emptySet(),
    val props: List<Prop> = emptyList(),
    val periodMs: Int = 3000,
    val loop: Boolean = false,
    val yaw: Float = 40f,
) {
    internal val moments: List<Body> by lazy { (0..6).map { solve(if (loop) poseAt(it / 7f) else along(it / 6f)) } }

    /**
     * Quanto afastar cada mão, em 13 momentos do movimento, para a barra e os halteres passarem rente ao corpo em vez
     * de atravessar coxas, tronco e cabeça.
     */
    internal val clearance: List<Pair<V, V>>? by lazy {
        val raw = (0..12).map { clear(if (loop) cycle(it / 12f) else path(it / 12f)) }
        if (raw.all { it.first.len() + it.second.len() < 0.002f }) null
        else raw.indices.map { i ->
            val a = raw[if (i > 0) i - 1 else if (loop) 11 else 0]; val b = raw[i]; val c = raw[if (i < 12) i + 1 else if (loop) 1 else 12]
            fun soft(f: (Pair<V, V>) -> V) = f(a) * 0.25f + f(b) * 0.5f + f(c) * 0.25f
            val l = soft { it.first }; val r = soft { it.second }
            (if (l.len() < b.first.len()) b.first else l) to (if (r.len() < b.second.len()) b.second else r)
        }
    }

    private fun clear(start: Rig): Pair<V, V> {
        var r = start
        for (round in 0 until 8) {
            val b = solve(r)
            var l = V.ZERO; var rt = V.ZERO
            for (p in Scene().apply { for (q in props) q(b) }.pieces) if (p.hand != 0) {
                val v = overlap(p, b)
                if (p.hand and 1 != 0 && v.len() > l.len()) l = v
                if (p.hand and 2 != 0 && v.len() > rt.len()) rt = v
            }
            if (l.len() + rt.len() < 0.001f) break
            r = r.copy(handL = r.handL + l, handR = r.handR + rt)
        }
        return r.handL - start.handL to r.handR - start.handR
    }

    /**
     * O movimento começa descendo o peso (supino, agachamento)? Então a ida é a parte lenta e a volta é a força;
     * nos outros (rosca, remada, puxada) a força vem primeiro.
     */
    val lowersFirst: Boolean by lazy {
        val a = moments.first()
        val b = moments.last()
        val stretch = Scene(moments).run {
            for (p in props) p(b)
            cableTravel
        }
        fun h(x: Body) = (x.shL.y + x.shR.y + x.handL.y + x.handR.y + x.ankleL.y + x.ankleR.y) / 6f
        !loop && stretch < 0.08f && h(b) - h(a) < -0.035f
    }
}

fun buildScene(demo: Demo, body: Body): List<Piece> = Scene(demo.moments).apply { for (p in demo.props) p(body) }.pieces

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

/** Curva entre os dois quadros do meio; perto do chão, mãos e pés não passam para baixo do mais baixo deles. */
private fun curve(k: List<Rig>, f: Float): Rig {
    val r = Rig.mix(k, catmull(f))
    fun keep(p: V, a: V, b: V) = minOf(a.y, b.y).let { low -> if (low < 0.12f && p.y < low) V(p.x, low, p.z) else p }
    return r.copy(
        handL = keep(r.handL, k[1].handL, k[2].handL), handR = keep(r.handR, k[1].handR, k[2].handR),
        footL = keep(r.footL, k[1].footL, k[2].footL), footR = keep(r.footR, k[1].footR, k[2].footR),
    )
}

/** Pose com [s] do movimento feito (0..1), já com o peso desviando do corpo. */
fun Demo.along(s: Float): Rig {
    return dodge(path(s), s)
}

private fun Demo.dodge(r: Rig, s: Float): Rig {
    val c = clearance ?: return r
    val x = s.coerceIn(0f, 1f) * 12
    val i = minOf(x.toInt(), 11)
    return r.copy(handL = r.handL + lerp(c[i].first, c[i + 1].first, x - i), handR = r.handR + lerp(c[i].second, c[i + 1].second, x - i))
}

private class Ball(val at: V, val r: Float, val bone: Int)

/** Volume do corpo em repouso, medido na malha: correntes de bolas de raio variável (coxa e perna, pé, tronco, cabeça). */
private val FLESH: List<List<Ball>> = run {
    fun leg(s: Float): List<List<Ball>> {
        val o = if (s > 0) Bone.LEFT else Bone.RIGHT
        fun p(x: Float, y: Float, z: Float, r: Float, bone: Int) = Ball(V(x * s, y, z), r, o + bone)
        return listOf(
            listOf(
                p(0.106f, 0.82f, 0.030f, 0.093f, Bone.THIGH_A), p(0.108f, 0.74f, 0.040f, 0.091f, Bone.THIGH_B), p(0.115f, 0.66f, 0.036f, 0.081f, Bone.THIGH_B),
                p(0.126f, 0.57f, 0.029f, 0.067f, Bone.THIGH_B), p(0.143f, 0.50f, 0.016f, 0.067f, Bone.THIGH_B), p(0.170f, 0.42f, 0f, 0.066f, Bone.SHIN),
                p(0.180f, 0.32f, -0.002f, 0.061f, Bone.SHIN), p(0.192f, 0.20f, 0.005f, 0.044f, Bone.SHIN), p(0.199f, 0.12f, 0.008f, 0.040f, Bone.SHIN),
            ),
            listOf(p(0.198f, 0.045f, 0.03f, 0.050f, Bone.FOOT), p(0.202f, 0.030f, 0.15f, 0.056f, Bone.BALL)),
        )
    }
    fun trunk(s: Float) = listOf(
        Ball(V(0.060f * s, 0.94f, 0.012f), 0.108f, Bone.PELVIS), Ball(V(0.058f * s, 1.05f, 0.036f), 0.098f, 1), Ball(V(0.045f * s, 1.15f, 0.029f), 0.106f, 2),
        Ball(V(0.075f * s, 1.26f, 0.030f), 0.128f, 3), Ball(V(0.085f * s, 1.36f, 0.020f), 0.115f, 3), Ball(V(0.100f * s, 1.43f, 0.008f), 0.078f, 3),
    )
    leg(1f) + leg(-1f) + listOf(trunk(1f), trunk(-1f), listOf(Ball(V(0f, 1.58f, 0.072f), 0.092f, Bone.HEAD), Ball(V(0f, 1.69f, 0.047f), 0.098f, Bone.HEAD)))
}

private fun volumes(b: Body): List<List<Pair<V, Float>>> = FLESH.map { chain ->
    chain.map { q ->
        val o = q.bone * 12; val m = b.bones; val p = q.at
        V(m[o] * p.x + m[o + 1] * p.y + m[o + 2] * p.z + m[o + 3], m[o + 4] * p.x + m[o + 5] * p.y + m[o + 6] * p.z + m[o + 7], m[o + 8] * p.x + m[o + 9] * p.y + m[o + 10] * p.z + m[o + 11]) to q.r
    }
}

/** Centro [c] de um rolo deitado de lado a lado, afastado do corpo até só encostar nele. */
internal fun resting(b: Body, c: V, r: Float, half: Float): V {
    var at = c
    repeat(8) { at += overlap(Piece(false, at, Rot(V.UP, V.SIDE, V.FWD), V(r, half, r + 1e-4f), r, 0, 0f), b) }
    return at
}

/** Menor empurrão que tira a peça de dentro do corpo. */
private fun overlap(p: Piece, b: Body): V {
    val flat = p.half.x > p.half.y * 2.2f
    val r = if (flat) p.half.y else p.half.x
    val pts = if (flat) listOf(p.center) + (0..11).flatMap { k ->
        val a = (k * Math.PI / 6).toFloat()
        val d = p.rot.a * kotlin.math.cos(a) + p.rot.c * kotlin.math.sin(a)
        listOf(p.center + d * (p.half.x - r), p.center + d * (p.half.x * 0.5f))
    } else if (p.half.x == p.half.y) listOf(p.center) else (0..16).map { p.center + p.rot.b * ((it / 8f - 1f) * p.half.y) }
    var best = V.ZERO
    for (chain in volumes(b)) for ((p0, p1) in chain.zipWithNext()) for (q in pts) {
        val d = p1.first - p0.first
        val t = ((q - p0.first).dot(d) / d.dot(d)).coerceIn(0f, 1f)
        val away = q - (p0.first + d * t)
        val radius = lerp(p0.second, p1.second, t)
        val reach = radius + r + 0.003f
        // barra e halter fogem de lado, nunca ao longo do próprio eixo
        val along = if (flat) 0f else away.dot(p.rot.b)
        if (away.len() >= reach || kotlin.math.abs(along) > reach * 0.93f) continue
        val out = if (flat) away else away - p.rot.b * along
        val deep = kotlin.math.sqrt(reach * reach - along * along) - out.len()
        if (deep > best.len()) best = out.norm() * deep
    }
    return best
}

internal fun Demo.path(s: Float): Rig {
    val n = keys.size
    if (n == 1) return keys[0]
    val x = s.coerceIn(0f, 1f) * (n - 1)
    val i = minOf(x.toInt(), n - 2)
    val f = x - i
    if (n == 2) return Rig.mix(keys, listOf(1 - f, f))
    val idx = listOf(i - 1, i, i + 1, i + 2).map { it.coerceIn(0, n - 1) }
    return curve(idx.map { keys[it] }, f)
}

/**
 * Pose do momento [t] (0..1). Movimento normal: pausa curta no início, fase de ida,
 * pausa curta no fim e volta um pouco mais lenta (controlando o peso).
 */
fun Demo.poseAt(t: Float): Rig {
    if (loop) return dodge(cycle(t), t - floor(t))
    return along(progress(t))
}

internal fun Demo.cycle(t: Float): Rig {
    val n = keys.size
    val x = (t - floor(t)) * n
    val i = x.toInt() % n
    val f = x - x.toInt()
    val idx = listOf(i - 1, i, i + 1, i + 2).map { ((it % n) + n) % n }
    return curve(idx.map { keys[it] }, f)
}

/** Força do músculo no momento [t] (0..1): cresce na fase que levanta o peso e alivia na que devolve. */
fun Demo.effortAt(t: Float): Float {
    if (loop) return 0.7f
    val p = progress(t)
    val lifting = if (lowersFirst) t > 0.50f else t < 0.44f
    return if (lowersFirst) (0.35f + 0.65f * p * (if (lifting) 1f else 0.6f)) else (0.25f + 0.75f * p * (if (lifting) 1f else 0.85f))
}

/** Quanto do movimento já foi feito no momento [t]: 0 = início, 1 = fim da fase principal. */
fun Demo.progress(t: Float): Float = if (lowersFirst) when {
    t < 0.05f -> 0f
    t < 0.52f -> smooth((t - 0.05f) / 0.47f)   // desce controlando
    t < 0.56f -> 1f
    t < 0.92f -> 1f - rise((t - 0.56f) / 0.36f) // sobe com força
    else -> 0f
} else when {
    t < 0.05f -> 0f
    t < 0.42f -> rise((t - 0.05f) / 0.37f)
    t < 0.50f -> 1f                             // segura no ponto alto
    else -> 1f - smooth((t - 0.50f) / 0.50f)   // devolve devagar
}

/** Arranca com força e freia no fim. */
private fun rise(u: Float): Float {
    val x = u.coerceIn(0f, 1f)
    return smooth(x * (1.25f - 0.25f * x))
}

/** Pose que melhor mostra o exercício parado: quase no fim da fase principal. */
fun Demo.thumbPose(): Rig = if (loop) poseAt(0.36f) else along(0.93f)

/** Cilindro em pé que enquadra o movimento inteiro: centro, meia altura e raio horizontal. */
class Frame(val center: V, val halfHeight: Float, val radius: Float)

fun Demo.frame(): Frame = frame((0..8).map { if (loop) poseAt(it / 8f) else along(it / 8f) })

/** Enquadramento só da pose da miniatura, para o corpo aparecer o maior possível. */
fun Demo.thumbFrame(): Frame = frame(listOf(thumbPose()))

private fun Demo.frame(poses: List<Rig>): Frame {
    val pts = mutableListOf<V>()
    for (r in poses) {
        val b = solve(r)
        pts += b.points()
        pts += b.toeL + (b.toeL - b.ankleL) * 0.7f; pts += b.toeR + (b.toeR - b.ankleR) * 0.7f
        pts += b.head + (b.head - b.neck).norm() * 0.17f
        // pesos e barras entram no quadro; torres, cabos e colunas altas podem sair um pouco dele
        for (p in buildScene(this, b)) if (!p.box && p.half.x > 0.05f && p.center.y < 2.2f) {
            pts += p.center + V.UP * minOf(p.half.x, 0.2f) * 0.9f
            pts += V(p.center.x * 0.9f, p.center.y, p.center.z)
        }
    }
    val lo = V(pts.minOf { it.x }, minOf(0f, pts.minOf { it.y }), pts.minOf { it.z })
    val hi = V(pts.maxOf { it.x }, pts.maxOf { it.y }, pts.maxOf { it.z })
    val c = (lo + hi) * 0.5f
    return Frame(c, (hi.y - lo.y) / 2 + 0.05f, pts.maxOf { V(it.x - c.x, 0f, it.z - c.z).len() } + 0.06f)
}
