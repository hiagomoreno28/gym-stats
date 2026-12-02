package com.hiago.forja.ui.demo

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
fun rad(d: Float) = Math.toRadians(d.toDouble()).toFloat()

/** Gira [v] em direção a [target] por [deg] graus (fórmula de Rodrigues). */
fun rotateToward(v: V, target: V, deg: Float): V {
    val axis = v.cross(target)
    if (axis.len() < 1e-4f || deg == 0f) return v
    val k = axis.norm()
    val t = rad(deg)
    return v * cos(t) + k.cross(v) * sin(t) + k * (k.dot(v) * (1 - cos(t)))
}

// medidas do boneco (em "metros" aproximados)
const val UPPER_ARM = 0.28f
const val FOREARM = 0.26f
const val THIGH = 0.42f
const val SHIN = 0.42f
const val FOOT = 0.13f
const val SPINE = 0.52f
const val ANKLE_Y = 0.08f

/**
 * Pose do boneco descrita por ONDE as mãos e os pés estão (cinemática inversa).
 * Assim a barra anda em linha reta, as mãos não soltam do equipamento e os pés ficam plantados.
 *
 * pitch = inclinação do quadril/tronco (0 = em pé, 90 = deitado de bruços, -90 = deitado de costas).
 * curl = quanto a parte de cima da coluna enrola para a frente (abdominal).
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
            )
        }
    }
}

/** Monta uma pose simétrica: passe só o lado esquerdo (x positivo); o direito é espelhado. */
fun sym(
    pelvis: V, pitch: Float, hand: V, foot: V,
    elbow: V = V(0.5f, -0.4f, -0.6f), knee: V = V(0.15f, 0f, 1f),
    footDir: V = V.FWD, toe: Float = 0f, curl: Float = 0f, shrug: Float = 0f, nod: Float = 0f,
) = Rig(
    pelvis, pitch, hand, hand.mirror(), foot, foot.mirror(), elbow, elbow.mirror(), knee, knee.mirror(),
    footDir, footDir.mirror(), toe, toe, curl, shrug, nod,
)

/** Eixos do tronco para um quadril/inclinação: up = para a cabeça, fwd = para onde o peito aponta. */
fun torsoUp(pitch: Float) = V(0f, cos(rad(pitch)), sin(rad(pitch)))
fun torsoFwd(pitch: Float) = V(0f, -sin(rad(pitch)), cos(rad(pitch)))

/** Ponto entre os ombros (útil para posicionar as mãos nas demonstrações). */
fun shoulderCenter(pelvis: V, pitch: Float, curl: Float = 0f): V {
    val up = torsoUp(pitch)
    val up2 = rotateToward(up, torsoFwd(pitch), curl)
    return pelvis + up * (SPINE * 0.5f) + up2 * (SPINE * 0.5f - 0.04f)
}

/** Posições das articulações já calculadas. */
class Body(
    val pelvis: V, val neck: V, val head: V,
    val hipL: V, val hipR: V, val kneeL: V, val kneeR: V, val ankleL: V, val ankleR: V, val toeL: V, val toeR: V,
    val shL: V, val shR: V, val elL: V, val elR: V, val handL: V, val handR: V,
    val up: V, val fwd: V, val chest: V,
) {
    fun points() = listOf(pelvis, neck, head, hipL, hipR, kneeL, kneeR, ankleL, ankleR, toeL, toeR, shL, shR, elL, elR, handL, handR)
}

/** Duas juntas (ombro-cotovelo-mão / quadril-joelho-tornozelo) apontando a do meio para [pole]. */
private fun twoBone(root: V, target: V, l1: Float, l2: Float, pole: V): Pair<V, V> {
    val toT = target - root
    val raw = toT.len()
    val dir = if (raw < 1e-5f) V.DOWN else toT * (1f / raw)
    val d = raw.coerceIn(kotlin.math.abs(l1 - l2) + 0.01f, l1 + l2 - 0.0005f)
    val a = (l1 * l1 + d * d - l2 * l2) / (2 * d)
    val h = sqrt((l1 * l1 - a * a).coerceAtLeast(0f))
    var p = pole - dir * pole.dot(dir)
    if (p.len() < 1e-3f) p = (if (kotlin.math.abs(dir.y) < 0.9f) V.UP else V.FWD).let { it - dir * it.dot(dir) }
    val mid = root + dir * a + p.norm() * h
    return mid to (root + dir * d)
}

fun solve(r: Rig): Body {
    val up = torsoUp(r.pitch)
    val fwd = torsoFwd(r.pitch)
    val up2 = rotateToward(up, fwd, r.curl)
    val fwd2 = rotateToward(fwd, up * -1f, r.curl)
    val side = V(1f, 0f, 0f)
    val pelvis = r.pelvis
    val chest = pelvis + up * (SPINE * 0.5f)
    val neck = chest + up2 * (SPINE * 0.5f)
    val head = neck + rotateToward(up2, fwd2, r.nod) * 0.15f

    val shBase = neck - up2 * 0.04f + up2 * r.shrug
    val shL = shBase + side * 0.18f
    val shR = shBase - side * 0.18f
    val (elL, handL) = twoBone(shL, r.handL + up2 * r.shrug, UPPER_ARM, FOREARM, r.elbowL)
    val (elR, handR) = twoBone(shR, r.handR + up2 * r.shrug, UPPER_ARM, FOREARM, r.elbowR)

    val hipL = pelvis + side * 0.1f
    val hipR = pelvis - side * 0.1f
    val (kneeL, ankleL) = twoBone(hipL, r.footL, THIGH, SHIN, r.kneeL)
    val (kneeR, ankleR) = twoBone(hipR, r.footR, THIGH, SHIN, r.kneeR)
    fun toe(ankle: V, dir: V, deg: Float): V {
        val d = dir.norm()
        val down = (V.DOWN - d * V.DOWN.dot(d)).let { if (it.len() < 1e-3f) V.BACK else it.norm() }
        return ankle + (d * cos(rad(deg)) + down * sin(rad(deg))) * FOOT
    }
    return Body(
        pelvis, neck, head, hipL, hipR, kneeL, kneeR, ankleL, ankleR,
        toe(ankleL, r.footDirL, r.toeL), toe(ankleR, r.footDirR, r.toeR),
        shL, shR, elL, elR, handL, handR, up, fwd, chest,
    )
}
