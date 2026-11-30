package com.hiago.forja.ui.demo

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Vetor 3D simples. Eixos: x = lado, y = cima, z = frente do boneco. */
data class V(val x: Float, val y: Float, val z: Float) {
    operator fun plus(o: V) = V(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: V) = V(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Float) = V(x * s, y * s, z * s)
    fun dot(o: V) = x * o.x + y * o.y + z * o.z
    fun cross(o: V) = V(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
    fun len() = sqrt(dot(this))
    fun norm(): V { val l = len(); return if (l < 1e-6f) this else this * (1f / l) }

    companion object {
        val ZERO = V(0f, 0f, 0f)
        val UP = V(0f, 1f, 0f)
        val DOWN = V(0f, -1f, 0f)
        val FWD = V(0f, 0f, 1f)
        val BACK = V(0f, 0f, -1f)
    }
}

fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t
fun lerp(a: V, b: V, t: Float) = V(lerp(a.x, b.x, t), lerp(a.y, b.y, t), lerp(a.z, b.z, t))
private fun rad(d: Float) = Math.toRadians(d.toDouble()).toFloat()

/** Gira [v] em direção a [target] por [deg] graus (fórmula de Rodrigues). */
fun rotateToward(v: V, target: V, deg: Float): V {
    val axis = v.cross(target)
    if (axis.len() < 1e-4f || deg == 0f) return v
    val k = axis.norm()
    val t = rad(deg)
    return v * cos(t) + k.cross(v) * sin(t) + k * (k.dot(v) * (1 - cos(t)))
}

/**
 * Braço. a = flexão do ombro (0 = para baixo, 90 = para frente do tronco, 180 = acima da cabeça),
 * b = abertura lateral (0 = colado, 90 = para o lado), e = dobra do cotovelo em direção a [t] (vetor do mundo),
 * fw = quanto o antebraço segue a direção fixa [fwDir] (0..1).
 */
data class ArmP(
    val a: Float = 0f, val b: Float = 8f, val e: Float = 0f,
    val t: V = V.FWD, val fw: Float = 0f, val fwDir: V = V.DOWN,
)

/** Perna. h = ângulo da coxa (0 = para baixo, 90 = para frente, -90 = para trás), k = dobra do joelho, spread = abertura, foot = ponta do pé (graus para baixo). */
data class LegP(val h: Float = 0f, val k: Float = 0f, val spread: Float = 4f, val foot: Float = 0f)

enum class Anchor { FEET, LEFT_FOOT, HANDS, NONE }

/**
 * Pose do boneco. pitch = inclinação do tronco (0 = em pé, 90 = deitado de bruços/curvado para frente, -90 = deitado de costas).
 * [pelvis] é a posição do quadril (ANCHOR NONE) ou o ponto onde ficam as mãos (ANCHOR HANDS).
 */
data class Pose(
    val pitch: Float = 0f,
    val pelvis: V = V(0f, 0.95f, 0f),
    val armL: ArmP = ArmP(),
    val armR: ArmP = armL,
    val legL: LegP = LegP(),
    val legR: LegP = legL,
    val shrug: Float = 0f,
    val anchor: Anchor = Anchor.FEET,
)

fun lerp(a: ArmP, b: ArmP, t: Float) = ArmP(lerp(a.a, b.a, t), lerp(a.b, b.b, t), lerp(a.e, b.e, t), lerp(a.t, b.t, t).norm(), lerp(a.fw, b.fw, t), lerp(a.fwDir, b.fwDir, t).norm())
fun lerp(a: LegP, b: LegP, t: Float) = LegP(lerp(a.h, b.h, t), lerp(a.k, b.k, t), lerp(a.spread, b.spread, t), lerp(a.foot, b.foot, t))
fun lerp(a: Pose, b: Pose, t: Float) = Pose(
    lerp(a.pitch, b.pitch, t), lerp(a.pelvis, b.pelvis, t),
    lerp(a.armL, b.armL, t), lerp(a.armR, b.armR, t), lerp(a.legL, b.legL, t), lerp(a.legR, b.legR, t),
    lerp(a.shrug, b.shrug, t), a.anchor,
)

/** Posições das articulações já calculadas. */
class Body(
    val pelvis: V, val neck: V, val head: V,
    val hipL: V, val hipR: V, val kneeL: V, val kneeR: V, val ankleL: V, val ankleR: V, val toeL: V, val toeR: V,
    val shL: V, val shR: V, val elL: V, val elR: V, val handL: V, val handR: V,
    val up: V, val fwd: V,
) {
    fun shift(d: V) = Body(
        pelvis + d, neck + d, head + d, hipL + d, hipR + d, kneeL + d, kneeR + d, ankleL + d, ankleR + d, toeL + d, toeR + d,
        shL + d, shR + d, elL + d, elR + d, handL + d, handR + d, up, fwd,
    )

    fun points() = listOf(pelvis, neck, head, hipL, hipR, kneeL, kneeR, ankleL, ankleR, toeL, toeR, shL, shR, elL, elR, handL, handR)
}

private const val UPPER_ARM = 0.28f
private const val FOREARM = 0.26f
private const val THIGH = 0.42f
private const val SHIN = 0.42f
private const val FOOT = 0.13f

fun solve(p: Pose): Body {
    val pr = rad(p.pitch)
    val up = V(0f, cos(pr), sin(pr))
    val fwd = V(0f, -sin(pr), cos(pr))
    val side = V(1f, 0f, 0f)
    val pelvis = if (p.anchor == Anchor.NONE) p.pelvis else V(0f, 1f, 0f)
    val neck = pelvis + up * 0.52f
    val head = neck + up * 0.15f

    fun arm(ap: ArmP, sign: Float): Triple<V, V, V> {
        val s = side * sign
        val sh = neck - up * 0.04f + up * p.shrug + s * 0.18f
        val a = rad(ap.a)
        val b = rad(ap.b)
        val d = ((up * -cos(a) + fwd * sin(a)) * cos(b) + s * sin(b)).norm()
        val el = sh + d * UPPER_ARM
        val bend = rotateToward(d, ap.t, ap.e)
        val fore = lerp(bend, ap.fwDir, ap.fw).norm()
        return Triple(sh, el, el + fore * FOREARM)
    }

    fun leg(lp: LegP, sign: Float): List<V> {
        val s = side * sign
        val hip = pelvis + s * 0.1f
        val sp = rad(lp.spread)
        val h = rad(lp.h)
        val th = (V(0f, -cos(h), sin(h)) * cos(sp) + s * sin(sp)).norm()
        val knee = hip + th * THIGH
        val sa = h - rad(lp.k)
        val sh = (V(0f, -cos(sa), sin(sa)) * cos(sp) + s * sin(sp)).norm()
        val ankle = knee + sh * SHIN
        val fp = rad(lp.foot)
        val toe = ankle + V(0f, -sin(fp), cos(fp)) * FOOT
        return listOf(hip, knee, ankle, toe)
    }

    val (shL, elL, hL) = arm(p.armL, 1f)
    val (shR, elR, hR) = arm(p.armR, -1f)
    val l = leg(p.legL, 1f)
    val r = leg(p.legR, -1f)
    val body = Body(pelvis, neck, head, l[0], r[0], l[1], r[1], l[2], r[2], l[3], r[3], shL, shR, elL, elR, hL, hR, up, fwd)

    return when (p.anchor) {
        Anchor.NONE -> body
        Anchor.FEET -> {
            val mid = (body.ankleL + body.ankleR) * 0.5f
            val minY = minOf(body.ankleL.y, body.ankleR.y, body.toeL.y, body.toeR.y) - 0.04f
            body.shift(V(-mid.x, -minY, -mid.z))
        }
        Anchor.LEFT_FOOT -> {
            val minY = minOf(body.ankleL.y, body.toeL.y) - 0.04f
            body.shift(V(-body.ankleL.x - 0.1f, -minY, -body.ankleL.z))
        }
        Anchor.HANDS -> {
            val mid = (body.handL + body.handR) * 0.5f
            body.shift(p.pelvis - mid)
        }
    }
}
