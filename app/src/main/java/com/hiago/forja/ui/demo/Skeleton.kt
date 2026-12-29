package com.hiago.forja.ui.demo

import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Vetor 3D simples. Eixos: x = lado esquerdo do boneco, y = cima, z = frente do boneco. */
data class V(val x: Float, val y: Float, val z: Float) {
    operator fun plus(o: V) = V(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: V) = V(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Float) = V(x * s, y * s, z * s)
    fun dot(o: V) = x * o.x + y * o.y + z * o.z
    fun cross(o: V) = V(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
    fun len() = sqrt(dot(this))
    fun norm(): V { val l = len(); return if (l < 1e-6f) this else this * (1f / l) }
    /** Espelha no lado direito do corpo. */
    fun mirror() = V(-x, y, z)
    /** Parte deste vetor perpendicular a [d] (unitário), já normalizada; [alt] se forem paralelos. */
    fun perp(d: V, alt: V = V(1f, 0f, 0f)): V {
        val p = this - d * dot(d)
        return if (p.len() > 1e-3f) p.norm() else (alt - d * alt.dot(d)).norm()
    }

    companion object {
        val ZERO = V(0f, 0f, 0f)
        val SIDE = V(1f, 0f, 0f)
        val UP = V(0f, 1f, 0f)
        val DOWN = V(0f, -1f, 0f)
        val FWD = V(0f, 0f, 1f)
        val BACK = V(0f, 0f, -1f)
    }
}

fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t
fun lerp(a: V, b: V, t: Float) = V(lerp(a.x, b.x, t), lerp(a.y, b.y, t), lerp(a.z, b.z, t))
fun rad(d: Float) = Math.toRadians(d.toDouble()).toFloat()

/** Rotação 3x3 guardada por colunas. */
class Rot(val a: V, val b: V, val c: V) {
    operator fun times(v: V) = a * v.x + b * v.y + c * v.z
    operator fun times(o: Rot) = Rot(this * o.a, this * o.b, this * o.c)
    fun t() = Rot(V(a.x, b.x, c.x), V(a.y, b.y, c.y), V(a.z, b.z, c.z))

    companion object {
        val ID = Rot(V.SIDE, V.UP, V.FWD)
        /** Gira [ang] radianos em torno de [k] (unitário). */
        fun axis(k: V, ang: Float): Rot {
            val s = sin(ang); val c = cos(ang)
            fun r(v: V) = v * c + k.cross(v) * s + k * (k.dot(v) * (1 - c))
            return Rot(r(V.SIDE), r(V.UP), r(V.FWD))
        }
        /** Inclina para a frente. */
        fun pitch(deg: Float) = axis(V.SIDE, rad(deg))
        /** Menor giro que leva a direção [p] até [q]. */
        fun arc(p: V, q: V): Rot {
            val k = p.cross(q)
            val l = k.len()
            if (l < 1e-5f) return if (p.dot(q) > 0) ID else axis(V.SIDE.perp(p, V.UP), Math.PI.toFloat())
            return axis(k * (1f / l), atan2(l, p.dot(q)))
        }
        /** Base ortonormal com primeira coluna [d] e segunda o mais perto possível de [h]. */
        fun frame(d: V, h: V): Rot { val y = h.perp(d); return Rot(d, y, d.cross(y)) }
    }
}

/**
 * Medidas do corpo em repouso (metros), impressas por tools/boneco/gerar.py junto com a malha.
 * Só o lado esquerdo: o direito é o espelho.
 */
object Rest {
    val hips = V(0f, 0.9304f, -0.0076f)
    /** início de cada vértebra animada e do pescoço e cabeça */
    val spine = listOf(V(0f, 1.0217f, -0.0288f), V(0f, 1.0821f, -0.0199f), V(0f, 1.1412f, -0.0285f))
    val neck = V(0f, 1.484f, 0.0115f)
    val head = V(0f, 1.5807f, 0.0476f)
    val clavicle = V(0.0228f, 1.4096f, 0.0224f)
    val shoulder = V(0.206f, 1.381f, 0.0178f)
    val elbow = V(0.3765f, 1.1916f, 0.0156f)
    val wrist = V(0.5111f, 1.0628f, 0.2076f)
    val hip = V(0.1085f, 0.9304f, -0.0076f)
    val knee = V(0.1461f, 0.5129f, 0.0269f)
    val ankle = V(0.1978f, 0.0715f, 0.0152f)
    val ball = V(0.2018f, 0.0083f, 0.1407f)
    val handDir = V(0.428f, -0.475f, 0.769f)
    val handThumb = V(-0.507f, 0.578f, 0.639f)
}

val UPPER_ARM = (Rest.elbow - Rest.shoulder).len()
val FORE_ARM = (Rest.wrist - Rest.elbow).len()
val THIGH = (Rest.knee - Rest.hip).len()
val SHIN = (Rest.ankle - Rest.knee).len()
/** do quadril até a linha dos ombros */
val TORSO = Rest.shoulder.y - Rest.hips.y
val SHOULDER_X = Rest.shoulder.x
/** distância do punho até o centro da mão fechada (onde passa a barra): ao longo da mão e para o lado da palma */
const val GRIP_FWD = 0.100f
const val GRIP_PALM = 0.030f
/** do ombro até a barra com o braço quase esticado */
val ARM = UPPER_ARM + FORE_ARM + GRIP_FWD - 0.012f
/** altura do tornozelo com o tênis apoiado no chão */
const val ANKLE_Y = 0.0835f
/** altura do quadril em pé */
val STAND_Y = ANKLE_Y + THIGH + SHIN - 0.004f

/**
 * Pose do boneco descrita por ONDE as mãos e os pés estão (cinemática inversa).
 * Assim a barra anda em linha reta, as mãos não soltam do equipamento e os pés ficam plantados.
 *
 * hand = centro da mão fechada (ou da palma, com a mão aberta). thumb = para onde aponta o polegar,
 * ou seja, a direção da barra dentro da mão: para dentro = pronada, para fora = supinada, para a frente = neutra.
 * pitch = inclinação do quadril/tronco (0 = em pé, 90 = deitado de bruços, -90 = deitado de costas).
 * curl = quanto a coluna enrola para a frente (abdominal).
 * Os polos dizem para onde o cotovelo/joelho aponta. Tudo do lado direito é dado já espelhado.
 */
data class Rig(
    val pelvis: V,
    val pitch: Float,
    val handL: V, val handR: V,
    val footL: V, val footR: V,
    val elbowL: V, val elbowR: V,
    val kneeL: V, val kneeR: V,
    val footDirL: V = V.FWD, val footDirR: V = V.FWD,
    val toeL: Float = 0f, val toeR: Float = 0f,
    val curl: Float = 0f,
    val shrug: Float = 0f,
    val nod: Float = 0f,
    val thumbL: V = V(-1f, 0f, 0f), val thumbR: V = V(1f, 0f, 0f),
    val palmL: V = V.ZERO, val palmR: V = V.ZERO,
    /** giro do corpo todo em torno da coluna (deitado de lado), inclinação lateral e rotação do tronco */
    val roll: Float = 0f, val bend: Float = 0f, val twist: Float = 0f,
) {
    /** Soma ponderada de poses (usada na interpolação suave entre quadros-chave). */
    companion object {
        fun mix(rs: List<Rig>, w: List<Float>): Rig {
            fun v(f: (Rig) -> V) = rs.indices.fold(V.ZERO) { acc, i -> acc + f(rs[i]) * w[i] }
            fun s(f: (Rig) -> Float) = rs.indices.fold(0f) { acc, i -> acc + f(rs[i]) * w[i] }
            return Rig(
                v { it.pelvis }, s { it.pitch }, v { it.handL }, v { it.handR }, v { it.footL }, v { it.footR },
                v { it.elbowL }, v { it.elbowR }, v { it.kneeL }, v { it.kneeR }, v { it.footDirL }, v { it.footDirR },
                s { it.toeL }, s { it.toeR }, s { it.curl }, s { it.shrug }, s { it.nod },
                v { it.thumbL }, v { it.thumbR }, v { it.palmL }, v { it.palmR },
                s { it.roll }, s { it.bend }, s { it.twist },
            )
        }
    }
}

/**
 * Monta uma pose simétrica: passe só o lado esquerdo (x positivo); o direito é espelhado.
 * [palm] diferente de zero = mão aberta, com a palma virada para essa direção.
 */
fun sym(
    pelvis: V, pitch: Float, hand: V, foot: V,
    elbow: V = V(0.5f, -0.4f, -0.6f), knee: V = V(0.15f, 0f, 1f),
    footDir: V = V(0.18f, 0f, 1f), toe: Float = 0f, curl: Float = 0f, shrug: Float = 0f,
    nod: Float = if (pitch in 5f..85f) -pitch * 0.45f else 0f,
    thumb: V = V(-1f, 0f, 0f), palm: V = V.ZERO,
) = Rig(
    pelvis, pitch, hand, hand.mirror(), foot, foot.mirror(), elbow, elbow.mirror(), knee, knee.mirror(),
    footDir, footDir.mirror(), toe, toe, curl, shrug, nod, thumb, thumb.mirror(), palm, palm.mirror(),
)

/** Eixos do tronco para um quadril/inclinação: up = para a cabeça, fwd = para onde o peito aponta. */
fun torsoUp(pitch: Float) = V(0f, cos(rad(pitch)), sin(rad(pitch)))
fun torsoFwd(pitch: Float) = V(0f, -sin(rad(pitch)), cos(rad(pitch)))

/** Coluna: posição e giro de cada parte, do quadril à cabeça. */
private class Spine(val pos: List<V>, val rot: List<Rot>)

private val SPINE_REST = listOf(Rest.hips) + Rest.spine + listOf(Rest.neck, Rest.head)

private fun spine(r: Rig): Spine {
    val root = Rot.pitch(r.pitch) * Rot.axis(V.UP, rad(r.roll))
    val rot = listOf(0f, 0.28f, 0.6f, 1f, 1f, 1f).mapIndexed { i, k ->
        val nod = when (i) { 4 -> r.nod * 0.5f; 5 -> r.nod; else -> 0f }
        root * Rot.axis(V.UP, rad(r.twist * k)) * Rot.axis(V.FWD, rad(r.bend * k)) * Rot.pitch(r.curl * k + nod)
    }
    val pos = ArrayList<V>(6)
    pos += r.pelvis
    for (i in 1 until 6) pos += pos[i - 1] + rot[i - 1] * (SPINE_REST[i] - SPINE_REST[i - 1])
    return Spine(pos, rot)
}

/** Ponto entre os ombros (útil para posicionar as mãos nas demonstrações). */
fun shoulderCenter(pelvis: V, pitch: Float, curl: Float = 0f): V {
    val z = V.ZERO
    val s = spine(Rig(pelvis, pitch, z, z, z, z, z, z, z, z, curl = curl))
    return s.pos[3] + s.rot[3] * (V(0f, Rest.shoulder.y, Rest.shoulder.z) - Rest.spine[2])
}

/** Ossos na mesma ordem em que tools/boneco/gerar.py grava os pesos. */
object Bone {
    const val PELVIS = 0
    const val NECK = 4
    const val HEAD = 5
    /** primeiro osso de cada lado; somar os deslocamentos abaixo */
    const val LEFT = 6
    const val RIGHT = 19
    const val CLAV = 0
    const val ARM_A = 1
    const val ARM_M = 2
    const val ARM_B = 3
    const val FORE_A = 4
    const val FORE_M = 5
    const val FORE_B = 6
    const val HAND = 7
    const val THIGH_A = 8
    const val THIGH_B = 9
    const val SHIN = 10
    const val FOOT = 11
    const val BALL = 12
    const val COUNT = 32
}

/** Posições das articulações já calculadas e a matriz 3x4 (por linhas) de cada osso, para deformar a malha. */
class Body(
    val pelvis: V, val neck: V, val head: V,
    val hipL: V, val hipR: V, val kneeL: V, val kneeR: V, val ankleL: V, val ankleR: V, val toeL: V, val toeR: V,
    val shL: V, val shR: V, val elL: V, val elR: V, val wristL: V, val wristR: V, val handL: V, val handR: V,
    val thumbL: V, val thumbR: V,
    /** direção em que os pés pisam (sola), para plataformas */
    val soleL: V,
    val up: V, val fwd: V, val chestUp: V, val chestFwd: V,
    val bones: FloatArray,
    /** maior giro do antebraço, em graus (os testes conferem se a pose é humana) */
    val maxTwist: Float,
) {
    /** Enche o peito: o osso das costelas engorda [k] (0,02 = 2%) para a frente e para os lados. */
    fun breathe(k: Float) {
        val o = 3 * 12
        val c = neck - chestUp * 0.17f
        val side = chestUp.cross(chestFwd)
        for ((d, g) in listOf(chestFwd to k, side to k * 0.5f)) {
            // p' = p + d * g * d.(p - c)
            val a = floatArrayOf(d.x, d.y, d.z)
            val row = FloatArray(4) { j -> (0..2).fold(0f) { s, i -> s + a[i] * bones[o + i * 4 + j] } }
            row[3] -= d.dot(c)
            for (i in 0..2) for (j in 0..3) bones[o + i * 4 + j] += a[i] * g * row[j]
        }
    }

    fun points() = listOf(pelvis, neck, head, hipL, hipR, kneeL, kneeR, ankleL, ankleR, toeL, toeR, shL, shR, elL, elR, handL, handR)
}

private class Joint2(val mid: V, val end: V, val pole: V)

/** Duas juntas (ombro-cotovelo-punho / quadril-joelho-tornozelo) apontando a do meio para [pole]. */
private fun twoBone(root: V, target: V, l1: Float, l2: Float, pole: V): Joint2 {
    val toT = target - root
    val raw = toT.len()
    val dir = if (raw < 1e-5f) V.DOWN else toT * (1f / raw)
    val d = raw.coerceIn(abs(l1 - l2) + 0.09f, l1 + l2 - 0.0012f)
    val a = (l1 * l1 + d * d - l2 * l2) / (2 * d)
    val h = sqrt((l1 * l1 - a * a).coerceAtLeast(0f))
    val p = pole.perp(dir, if (abs(dir.y) < 0.9f) V.UP else V.FWD)
    return Joint2(root + dir * a + p * h, root + dir * d, p)
}

private fun smooth01(x: Float): Float { val t = x.coerceIn(0f, 1f); return t * t * (3 - 2 * t) }

private class ArmResult(val sh: V, val el: V, val wrist: V, val hand: V, val thumb: V, val twist: Float)

fun solve(r: Rig): Body {
    val m = FloatArray(Bone.COUNT * 12)
    /** osso que leva o ponto de repouso [from] para [to] com giro [rot] */
    fun put(i: Int, rot: Rot, from: V, to: V) {
        val t = to - rot * from
        val o = i * 12
        m[o] = rot.a.x; m[o + 1] = rot.b.x; m[o + 2] = rot.c.x; m[o + 3] = t.x
        m[o + 4] = rot.a.y; m[o + 5] = rot.b.y; m[o + 6] = rot.c.y; m[o + 7] = t.y
        m[o + 8] = rot.a.z; m[o + 9] = rot.b.z; m[o + 10] = rot.c.z; m[o + 11] = t.z
    }

    val sp = spine(r)
    for (i in 0..5) put(i, sp.rot[i], SPINE_REST[i], sp.pos[i])
    val rp = sp.rot[0]
    val rc = sp.rot[3]
    val chestUp = rc.b
    val chestFwd = rc.c

    fun arm(s: Float, base: Int, target: V, pole: V, thumbWish: V, palmWish: V): ArmResult {
        fun side(v: V) = if (s > 0) v else v.mirror()
        val clav = sp.pos[3] + rc * (side(Rest.clavicle) - Rest.spine[2])
        val clavRest = rc * (side(Rest.shoulder) - side(Rest.clavicle))
        // a escápula acompanha o braço: sobe quando ele passa do ombro, avança quando empurra e recua quando puxa
        val sh0 = clav + clavRest
        val reach = (target - sh0) * (1f / ARM)
        val upAmount = smooth01((reach.dot(chestUp) + 0.35f) / 1.3f)
        val fwdAmount = reach.dot(chestFwd).coerceIn(-0.6f, 1f)
        val shWish = sh0 + chestUp * (0.062f * upAmount + r.shrug) + chestFwd * (0.028f * fwdAmount) - rc.a * (s * 0.014f * upAmount)
        val sh = clav + (shWish - clav).norm() * clavRest.len()
        val rClav = Rot.arc(clavRest.norm(), (sh - clav).norm()) * rc
        put(base + Bone.CLAV, rClav, side(Rest.clavicle), clav)

        // punho a partir da pega: a mão continua a linha do antebraço, girando em torno da barra
        val thumbW = thumbWish.norm()
        val open = palmWish.len() > 0.3f
        var wrist = target - (target - sh).norm() * GRIP_FWD
        var hd = V.DOWN
        var th = thumbW
        var j = twoBone(sh, wrist, UPPER_ARM, FORE_ARM, pole)
        for (k in 0 until 5) {
            val f = (j.end - j.mid).norm()
            if (open) {
                val palm = palmWish.norm()
                th = thumbW.perp(palm)
                hd = (if (s > 0) th.cross(palm) else palm.cross(th))
                wrist = target - hd * 0.07f - palm * 0.022f
            } else {
                // desvio lateral do punho limitado a uns 25 graus
                val side = f.dot(thumbW).coerceIn(-0.42f, 0.42f)
                th = (thumbW.perp(f, chestFwd) * sqrt(1 - side * side) + f * side).norm()
                hd = f.perp(th)
                val palm = if (s > 0) hd.cross(th) else th.cross(hd)
                wrist = target - hd * GRIP_FWD - palm * GRIP_PALM
            }
            j = twoBone(sh, wrist, UPPER_ARM, FORE_ARM, pole)
        }
        val palm = if (s > 0) hd.cross(th) else th.cross(hd)

        val du = (j.mid - sh).norm()
        val df = (j.end - j.mid).norm()
        // eixo da dobra do cotovelo
        val hinge = (du.cross(j.pole) * -1f).let { if (it.len() < 1e-3f) V.SIDE else it.norm() }
        val du0 = side(Rest.elbow - Rest.shoulder).norm()
        val df0 = side(Rest.wrist - Rest.elbow).norm()
        val hinge0 = du0.cross(df0).norm()
        val swing = Rot.arc(rClav * du0, du) * rClav
        val full = Rot.frame(du, hinge) * Rot.frame(du0, hinge0).t()
        val h1 = swing * hinge0
        val phi = atan2(du.dot(h1.cross(hinge)), h1.dot(hinge))
        val rs = side(Rest.shoulder)
        put(base + Bone.ARM_A, Rot.axis(du, phi * 0.3f) * swing, rs, sh)
        put(base + Bone.ARM_M, Rot.axis(du, phi * 0.7f) * swing, rs, sh)
        put(base + Bone.ARM_B, full, rs, sh)

        val fore = Rot.frame(df, hinge) * Rot.frame(df0, hinge0).t()
        val t0 = side(Rest.handThumb).perp(df0)
        val a0 = fore * t0
        val a1 = th.perp(df, a0)
        val tw = atan2(df.dot(a0.cross(a1)), a0.dot(a1))
        val re = side(Rest.elbow)
        put(base + Bone.FORE_A, Rot.axis(df, tw * 0.08f) * fore, re, j.mid)
        put(base + Bone.FORE_M, Rot.axis(df, tw * 0.5f) * fore, re, j.mid)
        put(base + Bone.FORE_B, Rot.axis(df, tw * 0.92f) * fore, re, j.mid)
        val hand = Rot.frame(hd, th) * Rot.frame(side(Rest.handDir), side(Rest.handThumb)).t()
        put(base + Bone.HAND, hand, side(Rest.wrist), j.end)
        val at = if (open) j.end + hd * 0.07f + palm * 0.022f else j.end + hd * GRIP_FWD + palm * GRIP_PALM
        return ArmResult(sh, j.mid, j.end, at, th, Math.toDegrees(tw.toDouble()).toFloat())
    }

    val aL = arm(1f, Bone.LEFT, r.handL, r.elbowL, r.thumbL, r.palmL)
    val aR = arm(-1f, Bone.RIGHT, r.handR, r.elbowR, r.thumbR, r.palmR)

    class Leg(val hip: V, val knee: V, val ankle: V, val toe: V, val sole: V)
    fun leg(s: Float, base: Int, target: V, pole: V, footDir: V, toeDeg: Float): Leg {
        fun side(v: V) = if (s > 0) v else v.mirror()
        val hip = r.pelvis + rp * (side(Rest.hip) - Rest.hips)
        val j = twoBone(hip, target, THIGH, SHIN, pole)
        val dt = (j.mid - hip).norm()
        val ds = (j.end - j.mid).norm()
        val hinge = (dt.cross(j.pole) * -1f).norm()
        val dt0 = side(Rest.knee - Rest.hip).norm()
        val ds0 = side(Rest.ankle - Rest.knee).norm()
        val swing = Rot.arc(rp * dt0, dt) * rp
        val full = Rot.frame(dt, hinge) * Rot.frame(dt0, V.SIDE).t()
        val h1 = swing * V.SIDE.perp(dt0)
        val phi = atan2(dt.dot(h1.cross(hinge)), h1.dot(hinge))
        put(base + Bone.THIGH_A, Rot.axis(dt, phi * 0.25f) * swing, side(Rest.hip), hip)
        put(base + Bone.THIGH_B, Rot.axis(dt, phi * 0.92f) * swing, side(Rest.hip), hip)
        put(base + Bone.SHIN, Rot.frame(ds, hinge) * Rot.frame(ds0, V.SIDE).t(), side(Rest.knee), j.mid)

        val flat = footDir.norm()
        val planted = abs(flat.y) < 0.3f && j.end.y < 0.3f
        // perna quase reta para a frente: a sola fica chapada na plataforma, sem virar o tornozelo para o lado
        val shin = (ds * -1f).perp(flat, V.UP).let { V(it.x * smooth01((abs(it.x) - 0.28f) / 0.25f), it.y, it.z) }
        val up0 = (if (planted) V.UP else shin).perp(flat, V.UP)
        val x0 = up0.cross(flat)
        val foot0 = Rot(x0, up0, flat)
        // repouso do pé: levemente aberto, calcanhar no chão
        val restFwd = V((Rest.ball - Rest.ankle).x * s, 0f, (Rest.ball - Rest.ankle).z).norm()
        val rest = Rot(V.UP.cross(restFwd), V.UP, restFwd)
        val rf = Rot.axis(x0, rad(toeDeg)) * foot0 * rest.t()
        put(base + Bone.FOOT, rf, side(Rest.ankle), j.end)
        val ball = j.end + rf * (side(Rest.ball) - side(Rest.ankle))
        // com o calcanhar levantado, os dedos continuam no chão
        val bend = if (planted && toeDeg > 0f) toeDeg.coerceAtMost(75f) else 0f
        put(base + Bone.BALL, Rot.axis(x0, rad(toeDeg - bend)) * foot0 * rest.t(), side(Rest.ball), ball)
        return Leg(hip, j.mid, j.end, ball, rf * V.DOWN)
    }
    val lL = leg(1f, Bone.LEFT, r.footL, r.kneeL, r.footDirL, r.toeL)
    val lR = leg(-1f, Bone.RIGHT, r.footR, r.kneeR, r.footDirR, r.toeR)

    return Body(
        sp.pos[0], sp.pos[4], sp.pos[5], lL.hip, lR.hip, lL.knee, lR.knee, lL.ankle, lR.ankle, lL.toe, lR.toe,
        aL.sh, aR.sh, aL.el, aR.el, aL.wrist, aR.wrist, aL.hand, aR.hand, aL.thumb, aR.thumb, lL.sole,
        rp.b, rp.c, chestUp, chestFwd, m, maxOf(abs(aL.twist), abs(aR.twist)),
    )
}

/** Tornozelo de um pé apoiado na ponta, com a bola do pé no chão em ([x], [z]) e o calcanhar levantado [toe] graus. */
fun tiptoe(x: Float, z: Float, toe: Float): V {
    val up = Rest.ankle.y - Rest.ball.y
    val back = Rest.ball.z - Rest.ankle.z
    val a = rad(toe)
    return V(x, ANKLE_Y - up + up * cos(a) + back * sin(a), z - (back * cos(a) - up * sin(a)))
}

/** Ângulo (graus) entre dois vetores. */
fun angle(a: V, b: V) = Math.toDegrees(acos(a.norm().dot(b.norm()).coerceIn(-1f, 1f).toDouble())).toFloat()
