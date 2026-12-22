package com.hiago.forja.ui.demo

import kotlin.math.floor

/**
 * Peça de equipamento: caixa ou cilindro de cantos arredondados, com centro, giro e meia-medida em cada eixo.
 * No cilindro o eixo é o y da peça e half.x é o raio. [gloss] 0 = fosco (estofado), 1 = metal polido.
 */
class Piece(val box: Boolean, val center: V, val rot: Rot, val half: V, val round: Float, val color: Int, val gloss: Float)

const val STEEL = 0xC4C9D2
const val IRON = 0x34373E
const val RUBBER = 0x1D1F24
const val PAD = 0x2A2D35
const val FRAME = 0x6B717C
const val ACCENT = 0xFF6A1A

/** Recebe as peças de um quadro da animação. */
class Scene {
    val pieces = ArrayList<Piece>()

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
)

fun buildScene(demo: Demo, body: Body): List<Piece> = Scene().apply { for (p in demo.props) p(body) }.pieces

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

private fun Demo.along(s: Float): Rig {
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
    if (loop) {
        val n = keys.size
        val x = (t - floor(t)) * n
        val i = x.toInt() % n
        val f = x - x.toInt()
        val idx = listOf(i - 1, i, i + 1, i + 2).map { ((it % n) + n) % n }
        return curve(idx.map { keys[it] }, f)
    }
    return along(progress(t))
}

/** Quanto do movimento já foi feito no momento [t]: 0 = início, 1 = fim da fase principal. */
fun progress(t: Float): Float = when {
    t < 0.06f -> 0f
    t < 0.44f -> smooth((t - 0.06f) / 0.38f)
    t < 0.54f -> 1f
    else -> 1f - smooth((t - 0.54f) / 0.46f)
}

/** Quadro que melhor mostra o exercício parado: quase no fim da fase principal. */
const val THUMB_T = 0.36f

/** Cilindro em pé que enquadra o movimento inteiro: centro, meia altura e raio horizontal. */
class Frame(val center: V, val halfHeight: Float, val radius: Float)

fun Demo.frame(): Frame = frame((0..8).map { if (loop) it / 8f else 0.06f + 0.38f * it / 8f })

/** Enquadramento só da pose da miniatura, para o corpo aparecer o maior possível. */
fun Demo.thumbFrame(): Frame = frame(listOf(THUMB_T))

private fun Demo.frame(moments: List<Float>): Frame {
    val pts = mutableListOf<V>()
    for (t in moments) {
        val b = solve(poseAt(t))
        pts += b.points()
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
