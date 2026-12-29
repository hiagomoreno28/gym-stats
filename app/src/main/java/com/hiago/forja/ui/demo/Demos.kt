package com.hiago.forja.ui.demo

import com.hiago.forja.ui.demo.Muscle.*
import kotlin.math.cos
import kotlin.math.sin

internal enum class Eq { BARBELL, DUMBBELL, KETTLEBELL, CABLE, MACHINE, SMITH, BAND, PLATE, STRAPS, NONE }

/** Os movimentos: poses-chave, equipamento e músculos de cada demonstração. */
internal object Demos {
    private fun v(x: Float, y: Float, z: Float) = V(x, y, z)

    // pegas: para onde aponta o polegar da mão esquerda
    private val PRON = V(-1f, 0f, 0f)
    private val SUP = V(1f, 0f, 0f)
    private val NEUTRAL = V.FWD
    private val THUMB_UP = V.UP

    private val STAND = v(0f, STAND_Y, 0f)
    private val FEET = v(0.14f, ANKLE_Y, 0.02f)
    private val SEAT = v(0f, 0.585f, 0f)
    private val SEAT_FEET = v(0.19f, ANKLE_Y, 0.44f)
    private val KNEE_UP = v(0.2f, 1f, 0.6f)

    private fun sh(p: V, pitch: Float, curl: Float = 0f) = shoulderCenter(p, pitch, curl)

    /** Quadril que deixa o meio dos ombros em [s] com o tronco inclinado [pitch]. */
    private fun pelvisFor(s: V, pitch: Float): V = s - (sh(V.ZERO, pitch))

    private val CHEST = setOf(Muscle.CHEST)
    private val PRESS_HELP = setOf(DELT_FRONT, TRICEPS)
    private val PULL_HELP = setOf(BICEPS, DELT_REAR, FOREARM)
    private val SQUAT_HELP = setOf(GLUTES, ADDUCTORS, HAMSTRINGS, LOWER_BACK)

    /** Equipamento que fica nas mãos. */
    private fun held(eq: Eq, half: Float = 0.78f, plate: Float = 0.2f): List<Prop> = when (eq) {
        Eq.BARBELL -> listOf(Gear.barbell(plate, half))
        Eq.SMITH -> listOf(Gear.smith())
        Eq.DUMBBELL -> listOf(Gear.dumbbells())
        Eq.KETTLEBELL -> listOf(Gear.kettlebells())
        Eq.PLATE -> listOf(Gear.plate())
        Eq.CABLE, Eq.MACHINE, Eq.BAND, Eq.STRAPS -> listOf(Gear.grips())
        Eq.NONE -> emptyList()
    }

    private fun Eq.orElse(e: Eq) = if (this == Eq.NONE) e else this
    private fun Eq.oneOf(vararg ok: Eq) = if (this in ok) this else ok[0]
    private val feetAnchors: (Body) -> List<Pair<V, V>> = { b ->
        listOf(b.handL to b.ankleL + V(0.02f, -0.08f, 0.05f), b.handR to b.ankleR + V(-0.02f, -0.08f, 0.05f), b.ankleL + V(0f, -0.08f, 0.05f) to b.ankleR + V(0f, -0.08f, 0.05f))
    }

    /** Equipamento em pé, com o elástico preso sob os pés e o cabo vindo de [anchor]. */
    private fun standing(eq: Eq, anchor: V, half: Float = 0.7f, plate: Float = 0.16f): List<Prop> = when (eq) {
        Eq.BAND -> listOf(Gear.band(feetAnchors), Gear.grips())
        Eq.CABLE -> listOf(Gear.cable(anchor), Gear.shortBar(0.3f))
        else -> held(eq, half, plate)
    }

    // ================= Peito =================
    enum class Grip { NARROW, NORMAL, WIDE }

    fun benchPress(eq0: Eq, incline: Float = 0f, grip: Grip = Grip.NORMAL, floor: Boolean = false, feetUp: Boolean = false, touching: Boolean = false): Demo {
        val eq = eq0.orElse(Eq.BARBELL)
        val pitch = -90f + incline
        val flat = incline <= 1f
        val p = when { floor -> v(0f, 0.125f, 0f); flat -> v(0f, 0.545f, 0f); else -> v(0f, 0.585f, 0f) }
        val s = sh(p, pitch)
        val f = torsoFwd(pitch); val u = torsoUp(pitch)
        val db = eq == Eq.DUMBBELL || eq == Eq.CABLE || eq == Eq.KETTLEBELL || eq == Eq.BAND
        val x = when (grip) { Grip.NARROW -> 0.20f; Grip.WIDE -> 0.46f; else -> 0.36f }
        val low = s + f * (if (floor) 0.24f else 0.165f) - u * (if (grip == Grip.NARROW) 0.15f else if (flat) 0.10f else 0.03f)
        val top = V(x, s.y + ARM - 0.02f, s.z + 0.01f)
        val elbow = if (grip == Grip.NARROW) v(0.45f, -0.6f, 0.75f) else v(1f, -0.5f, 0.45f)
        val foot = when { feetUp -> v(0.1f, p.y + 0.42f, 0.28f); floor -> v(0.2f, ANKLE_Y, 0.52f); flat -> v(0.31f, ANKLE_Y, 0.42f); else -> v(0.28f, ANKLE_Y, 0.5f) }
        val knee = if (feetUp) v(0f, 0.6f, -1f) else KNEE_UP
        val a: Rig; val b: Rig
        if (touching) {
            a = sym(p, pitch, V(0.085f, s.y + ARM - 0.03f, s.z), foot, elbow, knee, thumb = V.BACK)
            b = sym(p, pitch, V(0.085f, low.y + 0.03f, low.z), foot, elbow, knee, thumb = V.BACK)
        } else if (db) {
            a = sym(p, pitch, V(0.17f, top.y - 0.01f, top.z), foot, elbow, knee)
            b = sym(p, pitch, V(0.37f, low.y - 0.02f, low.z), foot, elbow, knee, thumb = v(-1f, 0f, -0.25f))
        } else {
            a = sym(p, pitch, top, foot, elbow, knee)
            b = sym(p, pitch, V(x, low.y, low.z), foot, elbow, knee)
        }
        val mid = Rig.mix(listOf(a, b), listOf(0.48f, 0.52f)).let { m -> val d = v(0f, 0f, 0.015f); m.copy(handL = m.handL + d, handR = m.handR + d) }
        val support = when {
            floor -> listOf(Gear.mat(-0.95f, 0.65f))
            flat -> listOf(Gear.bench(p.y - 0.125f, p.z - 0.88f, p.z + 0.17f))
            else -> listOf(Gear.seat(p, pitch))
        }
        val gear = when (eq) {
            Eq.CABLE -> listOf(Gear.crossover(0.85f, 0.25f, s.z), Gear.grips())
            Eq.BAND -> listOf(Gear.grips(), Gear.band { listOf(it.handL to V(0.16f, p.y - 0.13f, s.z), it.handR to V(-0.16f, p.y - 0.13f, s.z)) })
            else -> held(eq)
        }
        val tri = grip == Grip.NARROW
        return Demo(
            "supino-$eq-$incline-$grip-$floor-$feetUp-$touching", listOf(a, mid, b),
            if (tri) setOf(TRICEPS) else if (incline > 1f) CHEST + DELT_FRONT else CHEST,
            if (tri) CHEST + DELT_FRONT else PRESS_HELP, support + gear, 3200, yaw = 52f,
        )
    }

    fun declinePress(eq0: Eq, fly: Boolean = false): Demo {
        val eq = eq0.orElse(Eq.BARBELL)
        val pitch = -112f
        val p = v(0f, 0.72f, 0f)
        val s = sh(p, pitch); val f = torsoFwd(pitch); val u = torsoUp(pitch)
        val foot = v(0.13f, 0.52f, 0.62f)
        val x = if (eq == Eq.DUMBBELL) 0.2f else 0.36f
        val e = v(1f, -0.5f, 0.4f); val k = v(0.1f, 1f, 0.2f)
        val low = s + f * 0.165f - u * 0.12f
        val a = sym(p, pitch, V(if (fly) 0.1f else x, s.y + ARM - 0.02f, s.z + 0.1f), foot, e, k, thumb = if (fly) V.BACK else PRON)
        val b = if (fly) sym(p, pitch, V(0.70f, s.y + 0.12f, s.z + 0.08f), foot, e, k, thumb = V.BACK)
        else sym(p, pitch, V(if (eq == Eq.DUMBBELL) 0.37f else x, low.y, low.z), foot, e, k)
        val n = f * -0.165f
        return Demo(
            "declinado-$eq-$fly", if (fly) listOf(a, Rig.mix(listOf(a, b), listOf(0.45f, 0.55f)).let { m -> m.copy(handL = m.handL + v(0.07f, 0.1f, 0f), handR = m.handR + v(-0.07f, 0.1f, 0f)) }, b) else listOf(a, b),
            CHEST, PRESS_HELP,
            listOf<Prop>(
                Gear.raw {
                    pad(p + n + u * 0.72f, p + n - u * 0.12f, f, 0.28f)
                    beam(p + n * 1.4f + u * 0.6f, V(0f, 0.03f, (p + u * 0.6f).z))
                    beam(p + n * 1.4f, V(0f, 0.03f, p.z))
                    beam(V(0f, 0.03f, (p + u * 0.75f).z), V(0f, 0.03f, 0.5f))
                    beam(V(0f, 0.03f, 0.5f), V(0f, 0.45f, 0.5f))
                },
                Gear.roller(-1f), Gear.kneePit(0.055f),
            ) + held(eq), 3200, yaw = 55f,
        )
    }

    fun chestPressMachine(incline: Boolean = false): Demo {
        val pitch = if (incline) -28f else -12f
        val s = sh(SEAT, pitch)
        val h = if (incline) 0.06f else -0.09f
        val e = v(1f, -0.45f, -0.4f)
        return Demo(
            "supino-maquina-$incline",
            listOf(
                sym(SEAT, pitch, v(0.33f, s.y + h, s.z + 0.17f), SEAT_FEET, e),
                sym(SEAT, pitch, v(0.24f, s.y + h + (if (incline) 0.16f else 0.02f), s.z + ARM - 0.05f), SEAT_FEET, e),
            ),
            if (incline) CHEST + DELT_FRONT else CHEST, PRESS_HELP,
            listOf(Gear.seat(SEAT, pitch), Gear.lever(v(0.47f, 1.75f, -0.18f), v(0.47f, s.y + h + 0.05f, 0.28f))), 3000, yaw = 48f,
        )
    }

    /** Empurrar em pé, contra elástico ou polia. */
    fun standingPress(eq: Eq): Demo {
        val p = v(0f, STAND_Y - 0.025f, -0.02f); val s = sh(p, 8f)
        val e = v(1f, -0.4f, -0.4f)
        val l = v(0.13f, ANKLE_Y, 0.2f); val r = v(-0.13f, 0.10f, -0.25f)
        fun k(h: V) = sym(p, 8f, h, l, e, thumb = if (eq == Eq.PLATE) THUMB_UP else PRON).copy(footR = r, toeR = 12f)
        if (eq == Eq.PLATE) return Demo(
            "supino-em-pe-$eq", listOf(k(v(0.17f, s.y - 0.12f, s.z + 0.25f)), k(v(0.17f, s.y - 0.06f, s.z + ARM - 0.05f))),
            CHEST, PRESS_HELP, listOf(Gear.plate()), yaw = 45f,
        )
        return Demo(
            "supino-em-pe-$eq", listOf(k(v(0.33f, s.y - 0.08f, s.z + 0.15f)), k(v(0.16f, s.y - 0.05f, s.z + ARM - 0.04f))),
            CHEST, PRESS_HELP, listOf(if (eq == Eq.BAND) Gear.band { b ->
                // elástico passando pelas costas
                val l = b.neck - b.chestUp * 0.17f - b.chestFwd * 0.125f + V.SIDE * 0.15f; val r = l - V.SIDE * 0.30f
                val al = V(0.225f, l.y, l.z + 0.10f); val ar = al.mirror()
                listOf(b.handL to al, al to l, l to r, r to ar, ar to b.handR)
            } else Gear.crossover(0.6f, s.y, -0.7f), Gear.grips()), yaw = 45f,
        )
    }

    fun fly(incline: Float = 0f, eq: Eq = Eq.DUMBBELL): Demo {
        val pitch = -90f + incline
        val p = if (incline > 1f) v(0f, 0.585f, 0f) else v(0f, 0.545f, 0f)
        val s = sh(p, pitch)
        val e = v(1f, -0.7f, 0f)
        val f = v(0.31f, ANKLE_Y, 0.44f)
        fun k(deg: Float, r: Float) = sym(p, pitch, v(SHOULDER_X + r * sin(rad(deg)) - 0.1f * cos(rad(deg)), s.y + r * cos(rad(deg)), s.z), f, e, KNEE_UP, thumb = V.BACK)
        return Demo(
            "crucifixo-$incline-$eq", listOf(k(2f, 0.575f), k(42f, 0.555f), k(84f, 0.54f)),
            CHEST, setOf(DELT_FRONT, BICEPS),
            listOf(if (incline > 1f) Gear.seat(p, pitch) else Gear.bench(p.y - 0.125f, p.z - 0.88f, p.z + 0.17f), if (eq == Eq.BAND) Gear.grips() else Gear.dumbbells()) +
                (if (eq == Eq.BAND) listOf(Gear.band { listOf(it.handL to V(0.16f, p.y - 0.13f, s.z), it.handR to V(-0.16f, p.y - 0.13f, s.z)) }) else emptyList()),
            3400, yaw = 40f,
        )
    }

    fun pecDeck(): Demo {
        val pitch = -8f; val s = sh(SEAT, pitch)
        val e = v(0.5f, -1f, -0.2f)
        fun k(deg: Float) = v(SHOULDER_X + 0.545f * sin(rad(deg)), s.y - 0.05f, s.z + 0.545f * cos(rad(deg)))
        return Demo(
            "voador", listOf(sym(SEAT, pitch, k(78f), SEAT_FEET, e, thumb = THUMB_UP), sym(SEAT, pitch, k(30f), SEAT_FEET, e, thumb = THUMB_UP), sym(SEAT, pitch, k(-16f), SEAT_FEET, e, thumb = THUMB_UP)),
            CHEST, setOf(DELT_FRONT),
            listOf(Gear.seat(SEAT, pitch), Gear.grips(), { b ->
                for ((h, x) in listOf(b.handL to 1f, b.handR to -1f)) {
                    val pivot = V(0.2f * x, 1.72f, s.z - 0.02f)
                    val top = V(h.x + (h.x - pivot.x) * 0.06f, 1.72f, h.z + (h.z - pivot.z) * 0.06f)
                    beam(pivot, top, 0.02f); beam(top, V(top.x, h.y - 0.08f, top.z), 0.016f)
                    disc(pivot, V.UP, 0.05f, 0.04f, STEEL, 0.9f)
                }
                beam(V(0f, 0.03f, -0.36f), V(0f, 1.76f, -0.36f), 0.035f); beam(V(0f, 1.76f, -0.36f), V(0f, 1.76f, s.z), 0.03f)
                beam(V(-0.2f, 1.76f, s.z - 0.02f), V(0.2f, 1.76f, s.z - 0.02f), 0.022f)
            }), 3000, yaw = 30f,
        )
    }

    /** [from] = altura da polia: alta (padrão), média ou baixa. */
    fun crossover(from: Float = 2.0f, single: Boolean = false, seated: Boolean = false): Demo {
        val low = from < 0.6f
        val p = if (seated) SEAT else v(0f, STAND_Y - 0.03f, -0.06f)
        val pitch = if (seated) -6f else if (low) 4f else 14f
        val s = sh(p, pitch)
        val e = v(0.9f, if (low) -0.5f else 0.15f, -0.7f)
        val end = when { low ->
            v(0.07f, s.y - 0.02f, s.z + 0.50f)
            seated || from < 1.6f -> v(0.06f, s.y - 0.06f, s.z + 0.53f)
            else -> v(0.07f, s.y - 0.36f, s.z + 0.42f)
        }
        val start = when { low ->
            v(0.52f, s.y - 0.47f, s.z + 0.02f)
            seated || from < 1.6f -> v(0.74f, s.y - 0.04f, s.z + 0.06f)
            else -> v(0.72f, s.y + 0.12f, s.z + 0.08f)
        }
        val mid = lerp(start, end, 0.5f) + v(0.10f, 0f, 0.12f)
        val l = v(0.12f, ANKLE_Y, 0.2f); val r = v(-0.14f, 0.105f, -0.28f)
        fun k(h: V): Rig {
            val t = if (low) v(0.3f, 0.3f, 1f) else v(-0.2f, 0.7f, 0.7f)
            val b = if (seated) sym(p, pitch, h, SEAT_FEET, e, thumb = t) else sym(p, pitch, h, l, e, thumb = t).copy(footR = r, toeR = 14f)
            return if (single) b.copy(handR = v(-0.17f, p.y + 0.1f, p.z + 0.12f), elbowR = v(-1f, 0f, -0.7f), thumbR = v(0f, 0.6f, 1f)) else b
        }
        return Demo(
            "crossover-$from-$single-$seated", listOf(k(start), k(mid), k(end)), CHEST, setOf(DELT_FRONT),
            (if (seated) listOf(Gear.seat(SEAT, -6f)) else emptyList()) + listOf(Gear.crossover(1.02f, from, -0.12f, right = !single), Gear.grips(right = !single)),
            3200, yaw = 28f,
        )
    }

    /** Corpo reto apoiado nos pés: dado o tornozelo e a altura dos ombros, acha quadril e inclinação. */
    private fun plank(ankle: V, shoulderY: Float, sag: Float = 0f): Pair<V, Float> {
        val leg = THIGH + SHIN - 0.004f
        var lo = 20f; var hi = 100f
        repeat(24) {
            val a = (lo + hi) / 2
            val p = V(0f, ankle.y, ankle.z) + torsoUp(a) * leg
            if (sh(p, a).y > shoulderY) lo = a else hi = a
        }
        return V(0f, ankle.y + sag, ankle.z) + torsoUp(lo) * leg to lo
    }

    enum class PushUp { NORMAL, CLOSE, DIAMOND, KNEES, INCLINE, DECLINE, ONE_ARM, RINGS }

    fun pushUp(kind: PushUp = PushUp.NORMAL): Demo {
        val toe = 62f
        val decline = kind == PushUp.DECLINE; val incline = kind == PushUp.INCLINE; val knees = kind == PushUp.KNEES
        val handY = when { incline -> 0.42f; kind == PushUp.RINGS -> 0.14f; else -> 0.0f }
        val ankle = if (decline) v(0.09f, 0.50f, -0.95f) else tiptoe(0.09f, -0.85f, toe)
        val x = when (kind) { PushUp.DIAMOND -> 0.07f; PushUp.CLOSE -> 0.18f; else -> 0.31f }
        val e = if (kind == PushUp.NORMAL || decline || incline || knees) v(1f, 0.4f, -1f) else v(0.45f, 0.5f, -1f)
        val palm = V.DOWN
        val thumb = if (kind == PushUp.DIAMOND) v(-1f, 0f, 0.7f) else v(-1f, 0f, 0.05f)
        val rings = kind == PushUp.RINGS
        fun key(sy: Float, handZ: Float?): Rig {
            val (p, a) = if (knees) {
                val kn = v(0.1f, 0.075f, -0.42f)
                var lo = 20f; var hi = 100f
                repeat(24) { val m = (lo + hi) / 2; if (sh(V(0f, kn.y, kn.z) + torsoUp(m) * THIGH, m).y > sy) lo = m else hi = m }
                V(0f, kn.y, kn.z) + torsoUp(lo) * THIGH to lo
            } else plank(ankle, sy)
            val s = sh(p, a)
            val hand = v(x, handY, handZ ?: s.z)
            val foot = if (knees) v(0.1f, 0.24f, -0.42f - 0.41f) else ankle
            val k = V.DOWN
            val r = if (rings) sym(p, a, hand, foot, e, k, toe = toe, thumb = V.FWD) else sym(p, a, hand, foot, e, k, footDir = if (knees) v(0f, -0.9f, -0.5f) else V.FWD, toe = if (knees) 0f else toe, thumb = thumb, palm = palm)
            return if (kind == PushUp.ONE_ARM) r.copy(
                handL = v(0.12f, handY, hand.z), handR = p + v(-0.12f, 0.13f, 0.08f), elbowR = v(-1f, 0.5f, 0f), palmR = V.DOWN, thumbR = v(1f, 0f, 0f),
                footL = ankle + v(0.14f, 0f, 0f), footR = (ankle + v(0.14f, 0f, 0f)).mirror(),
            ) else r
        }
        val topY = handY + ARM - (if (kind == PushUp.NORMAL) 0.10f else 0.075f)
        val top = key(topY, null)
        val hz = top.handL.z
        val down = key(handY + (if (rings) 0.13f else 0.185f), hz)
        val tri = kind == PushUp.CLOSE || kind == PushUp.DIAMOND
        return Demo(
            "flexao-$kind", listOf(top, down), if (tri) setOf(TRICEPS, Muscle.CHEST) else CHEST, if (tri) setOf(DELT_FRONT) else PRESS_HELP + ABS,
            when (kind) {
                PushUp.INCLINE -> listOf(Gear.benchAcross(0.42f, hz + 0.10f))
                PushUp.DECLINE -> listOf(Gear.benchAcross(0.42f, -0.93f))
                PushUp.RINGS -> listOf(Gear.straps(v(0f, 1.6f, hz), 0.31f))
                else -> listOf(Gear.mat(-1.0f, 0.75f, 0.42f))
            }, 2600, yaw = 58f,
        )
    }

    fun dips(chest: Boolean, rings: Boolean = false): Demo {
        val y = 1.18f; val x = 0.29f
        fun key(sy: Float, sz: Float, pitch: Float): Rig {
            val p = pelvisFor(v(0f, sy, sz), pitch)
            return sym(p, pitch, v(x, y, 0f), v(0.08f, p.y - 0.60f, p.z - 0.42f), v(0.35f, 0f, -1f), V.FWD, footDir = v(0f, -0.8f, -0.4f), thumb = NEUTRAL)
        }
        return Demo(
            "paralelas-$chest-$rings", listOf(key(y + ARM - 0.05f, 0.0f, if (chest) 14f else 4f), key(y + 0.24f, if (chest) 0.12f else 0.07f, if (chest) 34f else 14f)),
            if (chest) CHEST + TRICEPS else setOf(TRICEPS), if (chest) setOf(DELT_FRONT) else CHEST + DELT_FRONT,
            listOf(if (rings) Gear.straps(v(0f, 2.3f, 0f), x) else Gear.dipBars(y, x)), yaw = 50f,
        )
    }

    fun seatedDip(): Demo {
        val s = sh(SEAT, 4f)
        val e = v(0.4f, 0f, -1f)
        return Demo(
            "paralelas-sentado", listOf(sym(SEAT, 4f, v(0.29f, s.y - 0.16f, s.z + 0.10f), SEAT_FEET, e, thumb = NEUTRAL), sym(SEAT, 4f, v(0.29f, s.y - ARM + 0.06f, s.z + 0.12f), SEAT_FEET, e, thumb = NEUTRAL)),
            setOf(TRICEPS), CHEST + DELT_FRONT, listOf(Gear.seat(SEAT, -4f), Gear.grips(), Gear.lever(v(0.36f, 0.75f, -0.45f))), yaw = 55f,
        )
    }

    fun benchDip(floor: Boolean): Demo {
        val top = if (floor) 0f else 0.42f
        val z = -0.20f
        val f = v(0.12f, ANKLE_Y, if (floor) 0.52f else 0.72f)
        val fd = if (floor) V.FWD else v(0f, 0.75f, 0.65f)
        fun key(sy: Float) = pelvisFor(v(0f, sy, z + (if (floor) 0.07f else 0.15f)), 0f).let { p -> sym(p, 0f, v(0.25f, top, z), f, v(0.25f, 0f, -1f), KNEE_UP, footDir = fd, thumb = v(-1f, 0f, 0.1f), palm = V.DOWN) }
        val hi = key(top + 0.56f); val lo = key(top + (if (floor) 0.46f else 0.30f))
        return Demo("triceps-banco-$floor", listOf(hi, lo), setOf(TRICEPS), CHEST + DELT_FRONT, if (floor) listOf(Gear.mat(-0.6f, 0.8f)) else listOf(Gear.benchAcross(0.42f, z - 0.10f)), 2600, yaw = 60f)
    }

    // ================= Costas =================
    fun pullUp(supinated: Boolean = false, wide: Boolean = false, rings: Boolean = false, hang: Boolean = false, scap: Boolean = false): Demo {
        val y = 2.12f
        val x = when { supinated -> 0.21f; wide -> 0.46f; rings -> 0.25f; else -> 0.35f }
        val e = if (supinated || rings) v(0.35f, -1f, 0.5f) else v(1f, -1f, 0.1f)
        fun key(drop: Float, sz: Float, pitch: Float, shrug: Float = 0f): Rig {
            val p = pelvisFor(v(0f, y - drop, sz), pitch)
            return sym(p, pitch, v(x, y, 0f), v(0.07f, p.y - 0.76f, p.z - 0.22f), e, V.FWD, footDir = v(0f, -0.85f, 0.3f), thumb = if (supinated) SUP else if (rings) V.BACK else PRON, shrug = shrug, nod = if (hang) 0f else -8f)
        }
        val reach = kotlin.math.sqrt((ARM + 0.035f) * (ARM + 0.035f) - (x - SHOULDER_X + 0.02f) * (x - SHOULDER_X + 0.02f)) + 0.03f
        val low = key(reach, -0.01f, 0f)
        val keys = when { hang ->
            listOf(low, low.copy(pelvis = low.pelvis + v(0f, 0.004f, 0f)))
            scap -> listOf(low, key(reach - 0.07f, -0.02f, -6f, shrug = -0.05f))
            else -> listOf(low, key(0.16f, -0.14f, -14f))
        }
        return Demo(
            "barra-fixa-$supinated-$wide-$rings-$hang-$scap", keys, if (hang) setOf(FOREARM) else if (supinated) setOf(LATS, BICEPS) else setOf(LATS), if (hang) setOf(LATS) else PULL_HELP + TRAPS,
            listOf(if (rings) Gear.straps(v(0f, 2.75f, 0f), x) else Gear.pullBar(y)), 3200, yaw = 150f,
        )
    }

    fun pulldown(narrow: Boolean = false, supinated: Boolean = false, single: Boolean = false, machine: Boolean = false, band: Boolean = false): Demo {
        val pitch = -12f; val s = sh(SEAT, pitch)
        val x = when { narrow || single -> 0.09f; supinated -> 0.21f; else -> 0.44f }
        val e = if (narrow || supinated || single) v(0.4f, -1f, 0.35f) else v(1f, -1f, 0.0f)
        val t = when { narrow || single -> v(-0.2f, 0f, -1f); supinated -> SUP; else -> PRON }
        val rise = kotlin.math.sqrt(ARM * ARM - (x - SHOULDER_X) * (x - SHOULDER_X)) + 0.03f
        val f = v(0.17f, ANKLE_Y, 0.42f)
        val end = v(if (x > 0.3f) x - 0.03f else x, s.y + 0.06f, s.z + 0.19f)
        fun k(h: V): Rig {
            val b = sym(SEAT, pitch, h, f, e, thumb = t)
            return if (single) b.copy(handR = v(-0.2f, 0.72f, 0.28f), elbowR = v(-1f, 0f, -1f), thumbR = v(1f, 0f, 0.4f), handL = h + v(0.09f, 0f, 0f)) else b
        }
        val anchor = v(if (single) 0.18f else 0f, 2.25f, s.z + 0.16f)
        val props = when {
            machine -> listOf(Gear.lever(v(0.5f, 1.95f, 0.62f)))
            band -> listOf(Gear.band { b -> listOf(b.handL to anchor, b.handR to anchor) }, Gear.grips())
            single -> listOf(Gear.cable(anchor, away = 4.8f, from = { listOf(it.handL) }), Gear.grips(right = false))
            narrow -> listOf(Gear.cable(anchor, away = 4.8f), Gear.grips(), Gear.shortBar(0.1f))
            else -> listOf(Gear.cable(anchor, away = 4.8f), Gear.shortBar(0.56f))
        }
        return Demo(
            "puxada-$narrow-$supinated-$single-$machine-$band", listOf(k(v(x, s.y + rise, s.z + 0.12f)), k(end)), setOf(LATS), PULL_HELP + TRAPS,
            listOf(Gear.seat(SEAT), Gear.pads(0.055f, 0.25f) { v(0f, 0.585f + 0.13f, 0.30f) }) + props, 3200, yaw = 148f,
        )
    }

    fun straightArmPulldown(rope: Boolean): Demo {
        val p = v(0f, STAND_Y - 0.04f, -0.08f); val pitch = 24f; val s = sh(p, pitch)
        val e = v(0.8f, 0.2f, -0.6f); val anchor = v(0f, 2.05f, 0.95f)
        val x = if (rope) 0.12f else 0.2f
        fun k(deg: Float) = sym(p, pitch, v(x, s.y - ARM * 0.965f * cos(rad(deg)), s.z + ARM * 0.965f * sin(rad(deg))), FEET, e, thumb = if (rope) v(-0.15f, sin(rad(deg)), cos(rad(deg))) else PRON)
        return Demo("pulldown-$rope", listOf(k(118f), k(70f), k(22f)), setOf(LATS), setOf(TRICEPS, DELT_REAR, ABS), if (rope) listOf(Gear.cable(anchor), Gear.rope(anchor)) else listOf(Gear.cable(anchor), Gear.shortBar(0.32f)), yaw = 118f)
    }

    fun pullover(machine: Boolean = false): Demo {
        val p = v(0f, 0.545f, 0f); val s = sh(p, -90f)
        val e = v(0.7f, 0.5f, 0.6f)
        fun k(deg: Float) = sym(p, -90f, v(0.05f, s.y + 0.56f * cos(rad(deg)), s.z - 0.56f * sin(rad(deg))), v(0.31f, ANKLE_Y, 0.42f), e, KNEE_UP, thumb = v(-0.6f, 0.5f * sin(rad(deg)), -0.5f * cos(rad(deg))))
        return Demo("pullover", listOf(k(4f), k(45f), k(88f)), setOf(LATS, Muscle.CHEST), setOf(TRICEPS), listOf(Gear.bench(0.42f, -0.88f, 0.17f), { b ->
            val d = (b.handL - v(SHOULDER_X, s.y, s.z)); val a = V(0f, d.y, d.z).norm()
            Gear.oneDumbbell(a, 0.05f)(this, b)
        }), 3200, yaw = 70f)
    }

    fun row(eq0: Eq, pitch: Float = 52f, supinated: Boolean = false, floorStart: Boolean = false): Demo {
        val eq = eq0.oneOf(Eq.BARBELL, Eq.DUMBBELL, Eq.KETTLEBELL, Eq.BAND, Eq.SMITH, Eq.CABLE)
        val p = v(0f, 0.86f, -0.20f); val s = sh(p, pitch)
        val belly = p + torsoUp(pitch) * 0.20f + torsoFwd(pitch) * 0.155f
        val db = eq == Eq.DUMBBELL || eq == Eq.KETTLEBELL || eq == Eq.BAND
        val x = if (db) 0.25f else 0.29f
        val f = v(0.16f, ANKLE_Y, -0.02f)
        val e = v(0.45f, 0.7f, -1f)
        val t = if (db) v(-0.35f, 0f, 1f) else if (supinated) SUP else PRON
        val low = v(x, if (floorStart) 0.23f else s.y - ARM + 0.015f, s.z + 0.01f)
        return Demo(
            "remada-$eq-$pitch-$supinated", listOf(sym(p, pitch, low, f, e, thumb = t), sym(p, pitch, v(x, belly.y, belly.z), f, e, thumb = t)),
            setOf(LATS, TRAPS), PULL_HELP + LOWER_BACK, standing(eq, v(0f, 0.12f, 0.75f), 0.78f, 0.2f), yaw = 125f,
        )
    }

    fun oneArmRow(eq: Eq): Demo {
        val pitch = 74f; val p = v(0f, 0.86f, -0.30f); val s = sh(p, pitch)
        val x = 0.24f
        val top = p + torsoUp(pitch) * 0.12f + torsoFwd(pitch) * 0.06f
        fun k(h: V) = Rig(
            p, pitch, h, v(-0.2f, 0.42f, s.z + 0.04f), v(0.17f, ANKLE_Y, -0.18f), v(-0.13f, 0.50f, -0.76f),
            v(0.3f, 0.6f, -1f), v(-0.6f, 0f, -0.6f), v(0.2f, 0f, 1f), v(0f, -1f, 0.35f), footDirR = v(0f, -0.35f, -1f), nod = -26f,
            thumbL = v(-0.15f, 0f, 1f), thumbR = v(1f, 0f, 0.2f), palmR = V.DOWN,
        )
        return Demo("serrote-$eq", listOf(k(v(x, s.y - ARM + 0.01f, s.z + 0.02f)), k(v(x, top.y, top.z))), setOf(LATS), PULL_HELP + TRAPS, listOf(Gear.bench(0.42f, -0.85f, 0.42f, -0.17f), if (eq == Eq.KETTLEBELL) Gear.kettlebells() else Gear.dumbbells(1.15f, right = false)), yaw = 70f)
    }

    fun seatedRow(wide: Boolean = false, single: Boolean = false, machine: Boolean = false): Demo {
        val e = if (wide) v(1f, 0.1f, -1f) else v(0.35f, -0.1f, -1f)
        val x = if (wide) 0.38f else if (single) 0.16f else if (machine) 0.22f else 0.07f
        if (machine) {
            val s = sh(SEAT, 0f)
            fun k(h: V) = sym(SEAT, 0f, h, SEAT_FEET, e, thumb = if (wide) PRON else THUMB_UP)
            return Demo(
                "remada-maquina-$wide", listOf(k(v(x + 0.02f, s.y - 0.18f, s.z + ARM - 0.05f)), k(v(x + 0.06f, s.y - 0.24f, s.z + 0.14f))), setOf(LATS, TRAPS), PULL_HELP,
                listOf(Gear.seat(SEAT), Gear.grips(), Gear.lever(v(0.42f, 0.55f, 0.62f), null), { _ ->
                    pad(V(0f, SEAT.y + 0.18f, 0.235f), V(0f, SEAT.y + 0.46f, 0.235f), V.BACK, 0.24f)
                    beam(V(0f, SEAT.y + 0.25f, 0.28f), V(0f, 0.04f, 0.5f))
                }), yaw = 125f,
            )
        }
        val p = v(0f, 0.42f, 0f); val f = v(0.13f, 0.32f, 0.79f); val k = v(0.25f, 1f, 0.2f)
        val s1 = sh(p, 18f); val s2 = sh(p, -8f)
        fun r(pitch: Float, h: V): Rig {
            val b = sym(p, pitch, h, f, e, k, footDir = v(0f, 0.95f, 0.25f), thumb = if (wide) PRON else v(-0.15f, 1f, 0.1f), nod = 0f)
            return if (single) b.copy(handR = v(-0.2f, 0.5f, 0.24f), elbowR = v(-1f, 0f, -0.6f), thumbR = v(1f, 0f, 0.5f)) else b
        }
        val anchor = v(if (single) x else 0f, 0.55f, 1.32f)
        return Demo(
            "remada-baixa-$wide-$single", listOf(r(18f, v(x, s1.y - 0.20f, s1.z + ARM - 0.05f)), r(-8f, v(if (single) x + 0.06f else x, s2.y - 0.30f, s2.z + 0.17f))), setOf(LATS, TRAPS), PULL_HELP + LOWER_BACK,
            listOf(
                Gear.raw {
                    box(V(0f, 0.265f, 0.02f), V(0.17f, 0.035f, 0.24f))
                    beam(V(0f, 0.2f, 0f), V(0f, 0.2f, 1.2f), 0.03f)
                    for (z in listOf(-0.05f, 1.0f)) {
                        beam(V(0f, 0.03f, z), V(0f, 0.2f, z))
                        beam(V(-0.2f, 0.022f, z), V(0.2f, 0.022f, z), 0.022f)
                    }
                },
                Gear.footPlate(v(0.24f, 0.13f, 0f)), Gear.cable(anchor, from = { if (single) listOf(it.handL) else listOf((it.handL + it.handR) * 0.5f) }), Gear.grips(right = !single),
            ) + (if (wide) listOf(Gear.shortBar(0.48f)) else emptyList()), 3200, yaw = 118f,
        )
    }

    fun tBarRow(): Demo {
        val pitch = 50f; val p = v(0f, 0.84f, -0.2f); val s = sh(p, pitch); val pivot = v(0f, 0.05f, -1.15f)
        val low = v(0.09f, s.y - ARM + 0.02f, s.z); val top = p + torsoUp(pitch) * 0.24f + torsoFwd(pitch) * 0.19f
        val f = v(0.24f, ANKLE_Y, -0.06f)
        fun k(h: V) = sym(p, pitch, h, f, v(0.4f, 0.6f, -1f), v(0.35f, 0f, 1f), thumb = NEUTRAL)
        return Demo("cavalinho", listOf(k(low), k(v(0.09f, top.y, top.z))), setOf(LATS, TRAPS), PULL_HELP + LOWER_BACK, listOf(Gear.grips(), { b ->
            val m = (b.handL + b.handR) * 0.5f + V(0f, -0.03f, 0f); val d = (m - pivot).norm(); val end = m + d * 0.38f
            rod(pivot, end, 0.015f); disc(m + d * 0.25f, d, 0.165f, 0.022f); disc(m + d * 0.25f, d, 0.06f, 0.026f, ACCENT, 0.4f); disc(m + d * 0.305f, d, 0.165f, 0.022f)
            box(V(0f, 0.03f, -1.15f), V(0.1f, 0.03f, 0.1f), color = FRAME, gloss = 0.5f)
        }), yaw = 120f)
    }

    fun chestSupportedRow(kind: Int = 0): Demo { // 0 = remada, 1 = crucifixo inverso, 2 = Y
        val pitch = 48f; val p = v(0f, 0.72f, -0.25f); val s = sh(p, pitch)
        val f = tiptoe(0.2f, -0.50f, 32f); val fw = torsoFwd(pitch); val u = torsoUp(pitch)
        val low = v(if (kind == 0) 0.24f else 0.14f, s.y - ARM + 0.02f, s.z + 0.04f)
        val end = when (kind) { 0 -> p + u * 0.24f + fw * 0.08f + v(0.3f, 0f, 0f); 1 -> v(0.76f, s.y + 0.03f, s.z + 0.05f); else -> v(0.42f, s.y + 0.32f, s.z + 0.42f) }
        val mid = lerp(low, end, 0.5f) + if (kind == 0) V.ZERO else v(0.12f, -0.08f, 0.05f)
        val t = if (kind == 0) v(-0.5f, 0f, 1f) else NEUTRAL
        fun k(h: V) = sym(p, pitch, h, f, v(0.7f, 0.6f, -0.8f), v(0.3f, -0.2f, 1f), toe = 32f, thumb = t)
        return Demo("banco-inclinado-$kind", listOf(k(low), k(mid), k(end)), if (kind == 0) setOf(LATS, TRAPS) else setOf(DELT_REAR, if (kind == 1) TRAPS else DELT_SIDE), PULL_HELP + TRAPS, listOf(Gear.dumbbells(0.9f), { _ ->
            val n = fw * 0.155f
            pad(p + n, p + n + u * 0.46f, fw * -1f, 0.24f)
            beam(p + n * 1.3f + u * 0.2f, V(0f, 0.03f, (p + n + u * 0.2f).z + 0.05f))
            beam(V(0f, 0.03f, -0.35f), V(0f, 0.03f, 0.45f))
            beam(V(-0.22f, 0.022f, 0.45f), V(0.22f, 0.022f, 0.45f), 0.022f)
        }), yaw = 130f)
    }

    fun invertedRow(straps: Boolean): Demo {
        val heel = v(0.1f, 0.09f, 0.85f); val y = if (straps) 1.0f else 0.98f
        fun key(sy: Float): Rig {
            val leg = THIGH + SHIN - 0.004f
            var lo = -90f; var hi = -10f
            repeat(24) { val m = (lo + hi) / 2; if (sh(V(0f, heel.y, heel.z) + torsoUp(m) * leg, m).y < sy) lo = m else hi = m }
            val p = V(0f, heel.y, heel.z) + torsoUp(lo) * leg
            return sym(p, lo, v(if (straps) 0.2f else 0.33f, y, -0.42f), heel, v(0.7f, -1f, 0.2f), V.UP, footDir = v(0f, 0.9f, 0.4f), thumb = if (straps) V.BACK else PRON, nod = -22f)
        }
        return Demo("remada-invertida-$straps", listOf(key(y - ARM + 0.03f), key(y - 0.20f)), setOf(LATS, TRAPS), PULL_HELP + ABS, listOf(if (straps) Gear.straps(v(0f, 2.2f, -0.35f), 0.03f) else Gear.pullBar(y, -0.42f)), yaw = 62f)
    }

    private fun hinge(p: V, pitch: Float, hand: V, f: V, knee: V = v(0.2f, 0f, 1f), t: V = PRON) = sym(p, pitch, hand, f, v(0.5f, -0.1f, -1f), knee, thumb = t)

    fun deadlift(eq0: Eq, sumo: Boolean = false, partial: Boolean = false, hex: Boolean = false): Demo {
        val eq = if (hex) Eq.NONE else eq0.oneOf(Eq.BARBELL, Eq.DUMBBELL, Eq.KETTLEBELL, Eq.SMITH, Eq.BAND)
        val f = if (sumo) v(0.42f, ANKLE_Y, -0.02f) else v(0.13f, ANKLE_Y, -0.04f)
        val db = hex || eq == Eq.DUMBBELL || eq == Eq.KETTLEBELL || eq == Eq.BAND
        val x = if (sumo) 0.17f else if (db) 0.29f else 0.26f
        val kn = if (sumo) v(1f, 0f, 0.7f) else v(0.15f, 0f, 1f)
        val t = if (db) NEUTRAL else PRON
        val fd = if (sumo) v(0.8f, 0f, 1f) else v(0.18f, 0f, 1f)
        val bz = if (db) 0.02f else 0.085f
        fun k(p: V, pitch: Float, y: Float) = hinge(p, pitch, v(x, y, bz), f, kn, t).copy(footDirL = fd, footDirR = fd.mirror())
        val sP = if (sumo) 46f else 58f
        val sPel = if (sumo) v(0f, 0.55f, -0.24f) else v(0f, 0.62f, -0.40f)
        val top = k(v(0f, if (sumo) 0.875f else STAND_Y - 0.004f, -0.01f), -2f, (if (sumo) 0.875f else STAND_Y) + 0.45f - ARM + 0.01f)
        val half = k(if (sumo) v(0f, 0.70f, -0.16f) else v(0f, 0.785f, -0.26f), if (sumo) 26f else 38f, 0.50f)
        val keys = if (partial) listOf(half, top) else listOf(k(sPel, sP, if (db) 0.28f else 0.235f), half, top)
        return Demo(
            "terra-$eq-$sumo-$partial-$hex", keys, if (sumo) setOf(GLUTES, ADDUCTORS, QUADS) else setOf(GLUTES, HAMSTRINGS, LOWER_BACK), if (sumo) setOf(HAMSTRINGS, LOWER_BACK) else setOf(QUADS, LATS, TRAPS, FOREARM),
            when { hex -> listOf(hexBar()); eq == Eq.BARBELL -> listOf(Gear.barbell(0.225f)); eq == Eq.BAND -> standing(eq, V.ZERO); else -> held(eq) } +
                (if (partial) listOf(Gear.raw {
                    for (s in listOf(-0.62f, 0.62f)) for (z in listOf(-0.1f, 0.27f)) beam(V(s, 0.03f, z), V(s, 1.3f, z))
                    for (s in listOf(-0.62f, 0.62f)) beam(V(s, 0.46f, -0.1f), V(s, 0.46f, 0.27f), 0.02f)
                }) else emptyList()),
            3400, yaw = if (sumo) 32f else 65f,
        )
    }

    private fun hexBar(): Prop = { b ->
        val y = b.handL.y; val z = b.handL.z
        val q = listOf(V(0.25f, y, z + 0.38f), V(0.52f, y, z), V(0.25f, y, z - 0.38f), V(-0.25f, y, z - 0.38f), V(-0.52f, y, z), V(-0.25f, y, z + 0.38f))
        for (i in q.indices) rod(q[i], q[(i + 1) % q.size], 0.016f)
        for (s in listOf(-1f, 1f)) {
            rod(V(0.29f * s, y, z - 0.32f), V(0.29f * s, y, z + 0.32f), 0.015f)
            rod(V(0.52f * s, y, z), V(0.8f * s, y, z), 0.022f)
            disc(V(0.62f * s, y, z), V.SIDE, 0.22f, 0.022f)
            disc(V(0.62f * s, y, z), V.SIDE, 0.075f, 0.027f, ACCENT, 0.4f)
            disc(V(0.67f * s, y, z), V.SIDE, 0.18f, 0.02f)
        }
    }

    fun romanian(eq0: Eq, single: Boolean = false, onBack: Boolean = false, pull: Boolean = false): Demo {
        val eq = eq0.oneOf(Eq.BARBELL, Eq.DUMBBELL, Eq.KETTLEBELL, Eq.SMITH, Eq.BAND)
        val db = eq == Eq.DUMBBELL || eq == Eq.KETTLEBELL || eq == Eq.BAND
        val f = v(0.13f, ANKLE_Y, -0.03f)
        val x = if (db) 0.24f else 0.27f
        val t = if (db) v(-1f, 0f, 0.4f) else PRON
        fun k(p: V, pitch: Float, y: Float, z: Float, lift: Float): Rig {
            val s = sh(p, pitch)
            if (onBack) {
                val bar = s + torsoUp(pitch) * 0.045f - torsoFwd(pitch) * 0.105f
                return sym(p, pitch, v(0.36f, bar.y, bar.z), f, v(0.3f, -1f, -0.5f).let { torsoUp(pitch) * -1f + torsoFwd(pitch) * -0.4f + V.SIDE * 0.3f })
            }
            if (pull) return sym(p, pitch, v(0.04f, y, z), f + v(0.1f, 0f, 0f), v(0.6f, 0f, -1f), thumb = v(0f, 0.3f, 1f))
            val b = hinge(p, pitch, v(x, y, z), f, t = t)
            if (!single) return b
            val back = torsoUp(pitch) * -1f
            return b.copy(footL = v(0.04f, ANKLE_Y, 0f), footR = V(-0.1f, p.y, p.z) + (if (lift > 0) back else v(0f, -1f, -0.12f).norm()) * 0.84f, kneeR = v(0f, -0.4f, 1f), footDirR = if (lift > 0) v(0f, -1f, 0.1f) else v(0f, -0.6f, 0.6f), pelvis = b.pelvis + v(0.02f, 0f, 0f))
        }
        val hang = STAND_Y + 0.45f - ARM + 0.012f
        val keys = if (pull) listOf(k(v(0f, 0.86f, -0.24f), 66f, 0.62f, -0.30f, 0f), k(v(0f, STAND_Y - 0.004f, -0.01f), -3f, 0.86f, 0.14f, 0f)) else listOf(
            k(v(0f, STAND_Y - 0.006f, -0.01f), -1f, hang, 0.085f, 0f),
            k(v(0f, 0.915f, -0.14f), 38f, 0.70f, 0.095f, 0.5f),
            k(v(0f, 0.885f, -0.25f), if (single) 76f else 72f, 0.48f, 0.085f, 1f),
        )
        val props = when {
            pull -> listOf(Gear.cable(v(0f, 0.3f, -1.1f), away = -1f), Gear.rope(v(0f, 0.3f, -1.1f)))
            onBack -> listOf(Gear.barbell())
            eq == Eq.BAND -> standing(eq, V.ZERO)
            else -> held(eq)
        }
        return Demo("stiff-$eq-$single-$onBack-$pull", if (single) listOf(keys[0], keys[2]) else keys, setOf(HAMSTRINGS, GLUTES), setOf(LOWER_BACK, ADDUCTORS), props, 3400, yaw = 112f)
    }

    fun backExtension(kind: Int): Demo { // 0 = banco 45°, 1 = máquina, 2 = super-homem, 3 = reversa
        val main = setOf(LOWER_BACK); val help = setOf(GLUTES, HAMSTRINGS)
        return when (kind) {
            1 -> {
                fun k(a: Float) = pelvisForSeat(a).let { s -> sym(SEAT, a, s + v(0.11f, -0.10f, 0f) + torsoFwd(a) * 0.17f, SEAT_FEET, v(1f, -0.8f, 0.2f), thumb = v(-0.3f, 1f, 0f), nod = 0f) }
                Demo("lombar-maquina", listOf(k(38f), k(-18f)), main, help, listOf(Gear.seat(SEAT), Gear.pads(0.06f) { b -> b.shL * 0.5f + b.shR * 0.5f - b.chestFwd * 0.165f - b.chestUp * 0.08f }), yaw = 125f)
            }
            2 -> {
                val p = v(0f, 0.115f, 0f)
                fun k(l: Float) = sym(p, 90f, v(0.2f, 0.1f + l * 0.28f, 1.06f - l * 0.05f), v(0.12f, 0.1f + l * 0.24f, -0.85f + l * 0.03f), v(1f, 0.3f, 0f), V.DOWN, footDir = v(0f, -0.2f, -1f), curl = -26f * l, nod = -14f, thumb = v(-1f, 0f, 0f), palm = V.DOWN)
                Demo("super-homem", listOf(k(0f), k(1f)), main + GLUTES, setOf(HAMSTRINGS, DELT_REAR), listOf(Gear.mat(-0.95f, 1.1f)), yaw = 62f)
            }
            3 -> {
                val p = v(0f, 0.93f, 0f)
                fun k(a: Float) = sym(p, 90f, v(0.2f, 0.74f, 0.5f), p + v(0.08f, 0f, 0f) + v(0f, -cos(rad(a)), -sin(rad(a))) * 0.85f, v(1f, -0.5f, 0f), v(0f, -0.3f, 1f), footDir = v(0f, -0.75f, 0.6f), nod = -10f)
                Demo("hiper-reversa", listOf(k(-8f), k(92f)), setOf(GLUTES, LOWER_BACK), setOf(HAMSTRINGS), listOf(Gear.raw {
                    box(V(0f, 0.765f, 0.35f), V(0.16f, 0.035f, 0.37f), round = 0.022f)
                    beam(V(0f, 0.74f, 0.42f), V(0f, 0.03f, 0.42f), 0.035f)
                    beam(V(-0.28f, 0.022f, 0.30f), V(0.28f, 0.022f, 0.30f), 0.022f); beam(V(-0.28f, 0.022f, 0.75f), V(0.28f, 0.022f, 0.75f), 0.022f); beam(V(0f, 0.022f, 0.30f), V(0f, 0.022f, 0.75f), 0.022f)
                }), yaw = 115f)
            }
            else -> {
                val p = v(0f, 0.92f, 0f); val leg = v(0f, -0.72f, -0.69f).norm()
                val ank = p + leg * 0.86f + v(0.1f, 0f, 0f)
                fun k(a: Float): Rig {
                    val s = sh(p, a)
                    return sym(p, a, s + torsoFwd(a) * 0.17f + v(-0.10f, 0f, 0f) - torsoUp(a) * 0.08f, ank, v(1f, -0.3f, 0.2f), v(0f, -0.6f, 1f), footDir = v(0f, -0.65f, 0.75f), thumb = torsoUp(a), nod = -8f)
                }
                Demo("lombar-banco", listOf(k(112f), k(46f)), main + GLUTES, setOf(HAMSTRINGS), listOf(Gear.raw {
                    val n = V(0f, -leg.z, leg.y).let { V(0f, it.y * -1f, it.z * -1f) }
                    val c = p + leg * 0.10f - n * -0.155f
                    pad(c, c + leg * 0.26f, n * -1f, 0.34f)
                    beam(c + leg * 0.15f, V(0f, 0.04f, c.z + leg.z * 0.15f))
                    beam(V(0f, 0.03f, 0.3f), V(0f, 0.03f, -0.85f))
                    beam(V(-0.25f, 0.022f, 0.3f), V(0.25f, 0.022f, 0.3f), 0.022f)
                    beam(V(-0.25f, 0.022f, -0.85f), V(0.25f, 0.022f, -0.85f), 0.022f)
                }, Gear.footPlate(v(0.22f, 0.12f, 0f)), Gear.roller(-1f, along = 0.12f)), yaw = 118f)
            }
        }
    }

    private fun pelvisForSeat(a: Float) = sh(SEAT, a)

    // ================= Ombros =================
    fun overheadPress(eq0: Eq, seated: Boolean, arnold: Boolean = false, push: Boolean = false): Demo {
        val eq = eq0.orElse(Eq.BARBELL)
        val p = if (seated) SEAT else STAND; val f = if (seated) SEAT_FEET else FEET
        val pitch = if (seated) -8f else -4f; val s = sh(p, pitch)
        val db = eq == Eq.DUMBBELL || eq == Eq.KETTLEBELL || eq == Eq.MACHINE || eq == Eq.BAND || eq == Eq.CABLE
        val up = s.y + ARM + 0.035f
        val e = v(1f, -1f, 0.35f)
        val keys = when {
            arnold -> listOf(
                sym(p, pitch, v(0.15f, s.y, s.z + 0.27f), f, v(0.2f, -1f, 0.6f), thumb = SUP),
                sym(p, pitch, v(0.41f, s.y + 0.20f, s.z + 0.10f), f, e, thumb = v(-0.1f, 0f, -1f)),
                sym(p, pitch, v(0.20f, up - 0.01f, s.z + 0.02f), f, e, thumb = PRON),
            )
            db -> listOf(sym(p, pitch, v(0.43f, s.y + 0.10f, s.z + 0.06f), f, e), sym(p, pitch, v(if (eq == Eq.MACHINE) 0.32f else 0.19f, up - 0.015f, s.z + 0.03f), f, e))
            else -> listOf(
                sym(p, pitch, v(0.29f, s.y + 0.02f, s.z + 0.17f), f, v(0.5f, -1f, 0.5f)),
                sym(p, pitch, v(0.29f, s.y + 0.28f, s.z + 0.20f), f, v(0.9f, -1f, 0.4f), nod = -8f),
                sym(p, pitch, v(0.29f, up - 0.03f, s.z + 0.02f), f, e),
            )
        }
        val ks = if (push) listOf(keys[0], keys[0].copy(pelvis = p - v(0f, 0.12f, 0.04f), handL = keys[0].handL - v(0f, 0.12f, 0.04f), handR = keys[0].handR - v(0f, 0.12f, 0.04f)), keys[1], keys[2]) else keys
        val gear = when (eq) {
            Eq.MACHINE -> listOf(Gear.lever(v(0.55f, 1.05f, -0.5f)))
            Eq.BAND -> standing(eq, V.ZERO)
            Eq.CABLE -> listOf(Gear.crossover(0.8f, 0.2f, 0f), Gear.grips())
            else -> held(eq)
        }
        return Demo("desenvolvimento-$eq-$seated-$arnold-$push", ks, setOf(DELT_FRONT, DELT_SIDE), setOf(TRICEPS, TRAPS) + (if (push) setOf(QUADS) else emptySet()), (if (seated) listOf(Gear.seat(p, pitch)) else emptyList()) + gear, yaw = 32f)
    }

    fun lateralRaise(eq0: Eq, single: Boolean = false, seated: Boolean = false): Demo {
        val eq = eq0.orElse(Eq.DUMBBELL)
        val p = if (seated || eq == Eq.MACHINE) SEAT else STAND; val f = if (p == SEAT) SEAT_FEET else FEET
        val s = sh(p, 2f); val r = ARM - 0.035f
        val e = v(0.5f, 0.1f, -1f)
        fun k(deg: Float): Rig {
            val h = v(SHOULDER_X + r * sin(rad(deg)), s.y - r * cos(rad(deg)), s.z + 0.06f)
            val b = sym(p, 2f, h, f, e, thumb = v(0.05f, 0f, 1f), nod = 0f)
            return if (single) b.copy(handR = v(-0.19f, p.y + 0.09f, p.z + 0.10f), elbowR = v(-1f, 0f, -0.7f), thumbR = v(0f, 0.6f, 1f)) else b
        }
        val props = when (eq) {
            Eq.CABLE -> if (single) listOf(Gear.crossover(0.85f, 0.12f, 0.22f, cross = true, right = false), Gear.grips(right = false)) else listOf(Gear.crossover(0.85f, 0.12f, 0.22f, cross = true), Gear.grips())
            Eq.BAND -> standing(eq, V.ZERO)
            Eq.MACHINE -> listOf(Gear.grips(), { b -> for ((a, c, x) in listOf(Triple(b.shL, b.elL, 1f), Triple(b.shR, b.elR, -1f))) {
                val o = (c - a).norm().cross(V.FWD) * (-0.105f * x)
                val pv = V(a.x + 0.02f * x, a.y, a.z - 0.2f)
                rod(c + o - V(0f, 0f, 0.1f), c + o + V(0f, 0f, 0.1f), 0.045f, PAD, 0.1f)
                beam(pv, V(c.x + o.x, c.y + o.y, a.z - 0.2f), 0.018f)
                beam(V(c.x + o.x, c.y + o.y, a.z - 0.2f), c + o, 0.016f)
            } })
            else -> held(eq)
        }
        return Demo("lateral-$eq-$single-$seated", listOf(k(if (single) 0f else 9f), k(48f), k(88f)), setOf(DELT_SIDE), setOf(DELT_FRONT, TRAPS), (if (p == SEAT) listOf(Gear.seat(SEAT, if (eq == Eq.MACHINE) -2f else null)) else emptyList()) + props, yaw = 25f)
    }

    fun frontRaise(eq0: Eq, overhead: Boolean = false): Demo {
        val eq = eq0.orElse(Eq.DUMBBELL); val s = sh(STAND, -2f); val r = ARM - 0.025f
        val plate = eq == Eq.PLATE; val x = if (plate) 0.17f else 0.21f
        val t = if (plate) v(-0.1f, 0f, 1f) else PRON
        fun k(deg: Float) = sym(STAND, -2f, v(x, s.y - r * cos(rad(deg)), s.z + r * sin(rad(deg))), FEET, v(1f, -0.3f, -0.3f), thumb = if (plate) V(-0.05f, sin(rad(deg)), cos(rad(deg))) else t)
        val top = if (overhead) 170f else 92f
        val props = when (eq) {
            Eq.PLATE -> listOf<Prop>({ b -> val d = (b.handL + b.handR) * 0.5f - v(0f, s.y, s.z); Gear.plate(d.cross(V.SIDE))(this, b) })
            Eq.CABLE -> listOf(Gear.cable(v(0f, 0.12f, -0.6f), away = -1f, from = { listOf((it.handL + it.handR) * 0.5f) }), Gear.shortBar(0.3f))
            Eq.STRAPS -> listOf(Gear.straps(v(0f, 2.3f, 0.9f), 0.05f))
            else -> standing(eq, V.ZERO)
        }
        return Demo("frontal-$eq-$overhead", listOf(k(12f), k(top * 0.55f), k(top)), setOf(DELT_FRONT), setOf(DELT_SIDE, Muscle.CHEST), props, yaw = 48f)
    }

    fun reverseFly(eq0: Eq, single: Boolean = false): Demo {
        val eq = eq0.oneOf(Eq.DUMBBELL, Eq.CABLE, Eq.MACHINE, Eq.BAND); val help = setOf(TRAPS, DELT_SIDE)
        if (eq == Eq.MACHINE) {
            val s = sh(SEAT, 3f)
            fun k(deg: Float) = sym(SEAT, 3f, v(SHOULDER_X + 0.56f * sin(rad(deg)), s.y - 0.05f, s.z + 0.56f * cos(rad(deg))), SEAT_FEET, v(1f, 0.1f, -0.8f), thumb = THUMB_UP, nod = 0f)
            return Demo("voador-invertido", listOf(k(-8f), k(45f), k(92f)), setOf(DELT_REAR), help, listOf(Gear.seat(SEAT), Gear.grips(), { b ->
                pad(V(0f, 0.78f, 0.225f), V(0f, 1.12f, 0.225f), V.BACK, 0.24f)
                beam(V(0f, 0.95f, 0.28f), V(0f, 0.04f, 0.5f))
                beam(V(0f, 0.04f, 0.5f), V(0f, 1.72f, 0.5f), 0.03f)
                beam(V(0f, 1.72f, 0.5f), V(0f, 1.72f, 0.05f), 0.03f)
                for ((h, x) in listOf(b.handL to 1f, b.handR to -1f)) {
                    val pv = V(0.17f * x, 1.72f, 0.05f)
                    val d = (V(h.x, 1.72f, h.z) - pv).norm()
                    val o = V(h.x, 1.72f, h.z) + d * 0.04f
                    beam(pv, o, 0.02f)
                    beam(o, V(o.x, h.y - 0.08f, o.z), 0.016f)
                }
                beam(V(-0.17f, 1.72f, 0.05f), V(0.17f, 1.72f, 0.05f), 0.022f)
            }), yaw = 150f)
        }
        if (eq == Eq.CABLE || eq == Eq.BAND) {
            val s = sh(STAND, 0f)
            fun k(deg: Float) = sym(STAND, 0f, v(SHOULDER_X + 0.56f * sin(rad(deg)), s.y - 0.02f, s.z + 0.56f * cos(rad(deg))), FEET, v(1f, 0f, -0.8f), thumb = THUMB_UP).let { if (single) it.copy(handR = v(-0.19f, STAND_Y + 0.09f, 0.1f), elbowR = v(-1f, 0f, -0.7f), thumbR = v(0f, 0.6f, 1f)) else it }
            return Demo("inverso-$eq-$single", listOf(k(if (eq == Eq.BAND) 4f else -14f), k(45f), k(88f)), setOf(DELT_REAR), help, if (eq == Eq.BAND) listOf(Gear.grips(), Gear.band { listOf(it.handL to it.handR) }) else listOf(Gear.crossover(0.9f, s.y + 0.08f, 0.72f, cross = true, right = !single), Gear.grips(right = !single)), yaw = if (eq == Eq.BAND) 128f else 152f)
        }
        val p = v(0f, 0.86f, -0.24f); val pitch = 70f; val s = sh(p, pitch)
        fun k(deg: Float) = sym(p, pitch, v(SHOULDER_X - 0.03f + 0.57f * sin(rad(deg)), s.y - 0.57f * cos(rad(deg)), s.z + 0.03f), v(0.15f, ANKLE_Y, -0.02f), v(0.6f, 0.8f, -0.3f), thumb = NEUTRAL)
        return Demo("inverso-halteres", listOf(k(-6f), k(42f), k(88f)), setOf(DELT_REAR), help, listOf(Gear.dumbbells(0.85f)), yaw = 32f)
    }

    fun facePull(): Demo {
        val s = sh(STAND, -5f); val a = v(0f, 1.62f, 1.25f); val e = v(1f, 0.25f, -0.4f)
        return Demo("face-pull", listOf(sym(STAND, -5f, v(0.05f, s.y + 0.06f, s.z + ARM - 0.03f), FEET, e, thumb = v(-0.1f, 0f, -1f)), sym(STAND, -5f, v(0.24f, s.y + 0.21f, s.z + 0.20f), FEET, e, thumb = v(0.5f, 0.2f, -1f))), setOf(DELT_REAR, TRAPS), setOf(DELT_SIDE, BICEPS), listOf(Gear.cable(a), Gear.rope(a)), yaw = 135f)
    }

    fun uprightRow(eq0: Eq): Demo {
        val eq = eq0.oneOf(Eq.BARBELL, Eq.DUMBBELL, Eq.CABLE, Eq.KETTLEBELL, Eq.BAND, Eq.SMITH); val s = sh(STAND, 0f); val e = v(1f, 0.55f, 0.1f)
        val x = if (eq == Eq.KETTLEBELL) 0.06f else 0.16f
        val g = when (eq) {
            Eq.CABLE -> listOf(Gear.cable(v(0f, 0.12f, 0.55f)), Gear.shortBar(0.3f))
            Eq.KETTLEBELL -> listOf(Gear.kettlebell())
            else -> standing(eq, V.ZERO, 0.62f)
        }
        return Demo("remada-alta-$eq", listOf(sym(STAND, 0f, v(x, s.y - ARM + 0.03f, 0.11f), FEET, e), sym(STAND, 0f, v(x + 0.02f, s.y - 0.06f, s.z + 0.20f), FEET, e)), setOf(DELT_SIDE, TRAPS), setOf(BICEPS, DELT_FRONT), g, yaw = 32f)
    }

    fun shrug(eq0: Eq): Demo {
        val eq = eq0.orElse(Eq.DUMBBELL); val s = sh(STAND, 0f); val bar = eq == Eq.BARBELL || eq == Eq.SMITH || eq == Eq.CABLE
        fun k(u: Float) = sym(STAND, 0f, v(if (bar) 0.27f else 0.29f, s.y - ARM + 0.012f + u * 0.075f, if (bar) 0.12f else 0.04f), FEET, v(0.6f, 0f, -1f), shrug = u * 0.085f - 0.012f, thumb = if (bar) PRON else NEUTRAL)
        val g = if (eq == Eq.MACHINE) listOf(Gear.lever(v(0.42f, 0.7f, 0.7f))) else standing(eq, v(0f, 0.12f, 0.5f), 0.78f, 0.2f)
        return Demo("encolhimento-$eq", listOf(k(0f), k(1f)), setOf(TRAPS), setOf(FOREARM), g, 2300, yaw = 145f)
    }

    fun halo(): Demo {
        val s = sh(STAND, 0f)
        val keys = (0 until 8).map { i ->
            val a = i * Math.PI.toFloat() / 4
            val c = v(0.19f * sin(a), s.y + 0.27f, s.z + 0.03f + 0.23f * cos(a))
            sym(STAND, 0f, v(0.05f, 0f, 0f), FEET, v(1f, -0.6f, 0.3f)).copy(handL = c + v(0.05f, 0f, 0f), handR = c - v(0.05f, 0f, 0f), thumbL = v(0f, -0.6f, -cos(a)), thumbR = v(0f, -0.6f, -cos(a)))
        }
        return Demo("halo", keys, setOf(DELT_FRONT, DELT_SIDE), setOf(TRAPS, ABS), listOf(Gear.kettlebell { V.UP }), 3600, loop = true, yaw = 25f)
    }

    /** Deitado no banco, os halteres fazem um arco do quadril até atrás da cabeça. */
    fun aroundTheWorld(): Demo {
        val p = v(0f, 0.545f, 0f); val s = sh(p, -90f)
        fun k(deg: Float) = sym(
            p, -90f, v(SHOULDER_X + 0.04f + 0.54f * sin(rad(deg)), s.y + 0.05f, s.z + 0.54f * cos(rad(deg))), v(0.31f, ANKLE_Y, 0.44f), v(0.3f, -1f, 0f), KNEE_UP,
            thumb = v(cos(rad(deg)), 0f, -sin(rad(deg))),
        )
        return Demo("volta-ao-mundo", listOf(k(12f), k(60f), k(110f), k(158f)), CHEST, setOf(DELT_FRONT, LATS), listOf(Gear.bench(p.y - 0.125f, p.z - 0.88f, p.z + 0.17f), Gear.dumbbells()), 3800, yaw = 40f)
    }

    fun pikePushUp(): Demo {
        fun k(p: V, a: Float, hz: Float) = sym(p, a, v(0.27f, 0f, hz), tiptoe(0.13f, -0.55f, 48f), v(0.8f, 0.3f, -0.8f), v(0f, 0f, 1f), footDir = V.FWD, toe = 48f, thumb = v(-1f, 0f, 0f), palm = V.DOWN, nod = 0f)
        return Demo("pike", listOf(k(v(0f, 0.93f, -0.24f), 136f, 0.50f), k(v(0f, 0.86f, -0.14f), 152f, 0.50f)), setOf(DELT_FRONT, DELT_SIDE), setOf(TRICEPS), listOf(Gear.mat(-0.8f, 0.9f)), 2600, yaw = 60f)
    }

    fun handstand(push: Boolean): Demo {
        fun k(sy: Float): Rig {
            val a = 184f
            val p = pelvisFor(v(0f, sy, 0f), a)
            return sym(p, a, v(0.27f, 0f, 0.06f), p + v(0.06f, 0.855f, -0.05f), v(0.7f, 0f, -1f), V.FWD, footDir = v(0f, 0.85f, 0.4f), thumb = v(-1f, 0f, 0f), palm = V.DOWN, nod = if (push) -12f else -20f)
        }
        return Demo("parada-$push", if (push) listOf(k(0.58f), k(0.36f)) else listOf(k(0.58f), k(0.575f)), setOf(DELT_FRONT, DELT_SIDE), setOf(TRICEPS, TRAPS, ABS), listOf(Gear.raw { box(V(0f, 0.8f, -0.24f), V(0.5f, 0.8f, 0.02f), color = 0x30343D, gloss = 0.05f) }), yaw = 40f)
    }

    // ================= Bíceps e antebraço =================
    /** Antebraço girando em torno do cotovelo parado. */
    private fun curlKeys(p: V, pitch: Float, f: V, x: Float, upper: V, degs: List<Float>, thumb: (Float) -> V, out: Float = 0f, knee: V = v(0.15f, 0f, 1f), elbowX: Float = SHOULDER_X + 0.02f): List<Rig> {
        val s = sh(p, pitch); val u = upper.norm()
        val el = V(elbowX, s.y, s.z) + u * UPPER_ARM
        val fwd = u.cross(V.SIDE).norm()
        return degs.map { d ->
            val fore = (u * cos(rad(d)) + fwd * sin(rad(d))).norm()
            val h = el + fore * (FORE_ARM + GRIP_FWD)
            sym(p, pitch, V(x + out * sin(rad(d)), h.y, h.z), f, u - fore * u.dot(fore) + V(0.05f, 0f, 0f), knee, thumb = thumb(d), nod = 0f)
        }
    }

    enum class Curl { SUPINE, HAMMER, REVERSE, ZOTTMAN }

    /** Rosca na fita: corpo reto inclinado para trás, só o cotovelo dobra. */
    fun strapsCurl(): Demo {
        val anchor = v(0f, 2.2f, 1.15f); val heel = v(0.1f, ANKLE_Y, 0.42f)
        fun k(a: Float, bent: Boolean): Rig {
            val p = V(0f, heel.y, heel.z) + torsoUp(a) * (THIGH + SHIN - 0.004f); val s = sh(p, a)
            val h = if (bent) s + torsoUp(a) * 0.10f + torsoFwd(a) * 0.27f else s + (anchor - s).norm() * (ARM - 0.02f)
            return sym(p, a, V(0.2f, h.y, h.z), heel, v(0.25f, -0.7f, 0.5f), V.FWD, footDir = v(0.1f, 0.25f, 1f), thumb = SUP, nod = 6f)
        }
        return Demo("rosca-fita", listOf(k(-40f, false), k(-24f, true)), setOf(BICEPS), setOf(FOREARM, LATS), listOf(Gear.straps(anchor, 0.04f)), 2900, yaw = 62f)
    }

    fun curl(eq0: Eq, grip: Curl = Curl.SUPINE, single: Boolean = false, alternate: Boolean = false, cross: Boolean = false, behind: Boolean = false, drag: Boolean = false): Demo {
        val eq = eq0.orElse(Eq.DUMBBELL)
        if (eq == Eq.STRAPS) return strapsCurl()
        if (eq == Eq.MACHINE) return preacherCurl(eq)
        val bar = eq == Eq.BARBELL || eq == Eq.SMITH || (eq == Eq.CABLE && grip != Curl.HAMMER && !single && !behind)
        val th: (Float) -> V = { d ->
            when (if (eq == Eq.PLATE) Curl.HAMMER else grip) {
                Curl.HAMMER -> V(-0.05f, sin(rad(d)), cos(rad(d)))
                Curl.REVERSE -> PRON
                Curl.ZOTTMAN -> SUP
                Curl.SUPINE -> if (bar || eq == Eq.CABLE) SUP else lerp(v(0f, 0.1f, 1f), SUP, ((d - 8f) / 60f).coerceIn(0f, 1f)).norm()
            }
        }
        val up = when { behind -> v(0f, -1f, -0.45f); else -> v(0.03f, -1f, 0.04f) }
        val degs = listOf(8f, 62f, 112f, 138f)
        var keys = curlKeys(STAND, -1f, FEET, if (bar) 0.23f else if (eq == Eq.PLATE) 0.17f else 0.27f, up, degs, th)
        if (drag) {
            val s = sh(STAND, -1f)
            keys = listOf(0f, 0.5f, 1f).map { u -> sym(STAND, -1f, v(0.25f, lerp(s.y - ARM + 0.03f, s.y - 0.20f, u), s.z + 0.15f), FEET, v(0.2f, 0f, -1f), thumb = SUP) }
        }
        if (grip == Curl.ZOTTMAN) keys = keys + keys.reversed().map { it.copy(thumbL = PRON, thumbR = PRON.mirror()) }
        if (cross) keys = keys.mapIndexed { i, k -> k.copy(handL = k.handL + v(-0.20f * i / 3f, 0f, 0f)) }
        val rest = keys[0]
        if (single || cross) keys = keys.map { it.copy(handR = if (eq == Eq.DUMBBELL) rest.handR else v(-0.19f, STAND_Y + 0.09f, 0.1f), elbowR = if (eq == Eq.DUMBBELL) rest.elbowR else v(-1f, 0f, -0.7f), thumbR = if (eq == Eq.DUMBBELL) rest.thumbR else v(0f, 0.6f, 1f)) }
        if (alternate) {
            val l = keys.map { it.copy(handR = rest.handR, thumbR = rest.thumbR, elbowR = rest.elbowR) }
            val r = keys.map { it.copy(handL = rest.handL, thumbL = rest.thumbL, elbowL = rest.elbowL) }
            keys = l + l.reversed().drop(1) + r.drop(1) + r.reversed().drop(1).dropLast(1)
        }
        val anchor = if (behind) v(0.27f, 0.12f, -0.75f) else v(if (single) 0.27f else 0f, 0.12f, 0.62f)
        val g = when (eq) {
            Eq.CABLE -> when {
                grip == Curl.HAMMER -> listOf(Gear.cable(anchor), Gear.rope(anchor))
                single || behind -> listOf(Gear.cable(anchor, away = if (behind) -1f else 1f, from = { listOf(it.handL) }), Gear.grips(right = false))
                else -> listOf(Gear.cable(anchor), Gear.shortBar(0.3f))
            }
            Eq.PLATE -> listOf<Prop>({ b -> Gear.plate(b.thumbL.cross(V.SIDE))(this, b) })
            else -> standing(eq, anchor, 0.62f, 0.16f)
        }
        return Demo(
            "rosca-$eq-$grip-$single-$alternate-$cross-$behind-$drag", keys, if (grip == Curl.REVERSE) setOf(FOREARM) else if (grip == Curl.SUPINE) setOf(BICEPS) else setOf(BICEPS, FOREARM), if (grip == Curl.REVERSE) setOf(BICEPS) else setOf(FOREARM), g,
            if (alternate) 4600 else 2900, loop = alternate || grip == Curl.ZOTTMAN, yaw = 38f,
        )
    }

    fun preacherCurl(eq0: Eq, spider: Boolean = false): Demo {
        val eq = eq0.orElse(Eq.BARBELL)
        if (spider) {
            val pitch = 48f; val p = v(0f, 0.72f, -0.25f); val f = tiptoe(0.2f, -0.50f, 32f); val fw = torsoFwd(pitch); val u = torsoUp(pitch)
            val keys = curlKeys(p, pitch, f, 0.21f, V.DOWN, listOf(8f, 65f, 125f), { SUP }).map { it.copy(toeL = 32f, toeR = 32f, nod = -14f) }
            return Demo("spider-$eq", keys, setOf(BICEPS), setOf(FOREARM), listOf<Prop>({ _ ->
                val n = fw * 0.155f
                pad(p + n, p + n + u * 0.42f, fw * -1f, 0.24f)
                beam(p + n * 1.3f + u * 0.2f, V(0f, 0.03f, 0.2f))
                beam(V(0f, 0.03f, -0.35f), V(0f, 0.03f, 0.45f))
            }) + held(eq, 0.62f, 0.15f), yaw = 55f)
        }
        val p = v(0f, 0.60f, -0.04f); val pitch = 12f; val upper = v(0f, -0.74f, 0.67f); val s = sh(p, pitch)
        val x = 0.20f
        val keys = curlKeys(p, pitch, SEAT_FEET, x, upper, listOf(8f, 60f, 112f), { SUP }, elbowX = 0.19f)
        val u = upper.norm(); val n = v(0f, -u.z, u.y).let { if (it.y > 0) it * -1f else it }.norm()
        val g = when (eq) {
            Eq.CABLE -> listOf(Gear.cable(v(0f, 0.12f, 1.1f)), Gear.shortBar(0.3f))
            Eq.MACHINE -> listOf(Gear.shortBar(0.26f), Gear.lever((V(0.32f, s.y, s.z) + u * UPPER_ARM)))
            else -> held(eq, 0.62f, 0.15f)
        }
        return Demo("scott-$eq", keys, setOf(BICEPS), setOf(FOREARM), listOf<Prop>(Gear.seat(p), { _ ->
            val c = V(0f, s.y, s.z) + n * 0.10f
            pad(c + u * 0.10f, c + u * 0.40f, n * -1f, 0.52f, 0.06f)
            beam(c + u * 0.36f + n * 0.05f, V(0f, 0.04f, 0.46f))
            beam(V(0f, 0.03f, -0.1f), V(0f, 0.03f, 0.55f))
        }) + g, yaw = 48f)
    }

    fun concentrationCurl(): Demo {
        val p = v(0f, 0.545f, 0f); val pitch = 44f; val s = sh(p, pitch)
        val f = v(0.34f, ANKLE_Y, 0.36f); val el = v(0.20f, 0.52f, 0.30f)
        fun k(deg: Float): Rig {
            val h = v(el.x - 0.36f * sin(rad(deg)) * 0.55f, el.y - 0.36f * cos(rad(deg)), el.z + 0.36f * sin(rad(deg)) * 0.75f)
            return sym(p, pitch, h, f, el - v(0.1f, 0.6f, 0f), v(0.8f, 0.4f, 1f), footDir = v(0.45f, 0f, 1f)).copy(elbowL = v(0.4f, -1f, -0.5f), handR = v(-0.27f, 0.60f, 0.33f), elbowR = v(-1f, 0.4f, -0.5f), palmR = V.DOWN, thumbR = v(1f, 0f, 0f), thumbL = v(0.6f, 0f, 0.8f))
        }
        return Demo("concentrada", listOf(k(6f), k(65f), k(120f)), setOf(BICEPS), setOf(FOREARM), listOf(Gear.bench(0.42f, -0.55f, 0.18f), Gear.dumbbells(right = false)), yaw = 20f)
    }

    fun inclineCurl(): Demo {
        val pitch = -38f; val p = SEAT
        val keys = curlKeys(p, pitch, SEAT_FEET, 0.29f, V.DOWN, listOf(6f, 62f, 125f), { d -> lerp(v(0.4f, 0f, 1f), SUP, (d / 60f).coerceIn(0f, 1f)).norm() })
        return Demo("rosca-inclinado", keys, setOf(BICEPS), setOf(FOREARM), listOf(Gear.seat(p, pitch), Gear.dumbbells()), yaw = 48f)
    }

    fun highCableCurl(): Demo {
        val s = sh(STAND, 0f)
        fun k(deg: Float) = v(SHOULDER_X + UPPER_ARM + 0.36f * cos(rad(deg)), s.y + 0.05f + 0.36f * sin(rad(deg)), s.z + 0.05f).let { sym(STAND, 0f, it, FEET, v(0.3f, -1f, 0f), thumb = V.BACK) }
        return Demo("rosca-polia-alta", listOf(k(8f), k(65f), k(125f)), setOf(BICEPS), setOf(FOREARM, DELT_SIDE), listOf(Gear.crossover(1.1f, 1.55f, 0.05f), Gear.grips()), yaw = 15f)
    }

    fun wristCurl(reverse: Boolean, behind: Boolean = false): Demo {
        if (behind) {
            val s = sh(STAND, 0f)
            fun k(u: Float) = sym(STAND, 0f, v(0.24f, s.y - ARM + 0.015f + 0.03f * u, -0.15f - 0.03f * u), FEET, v(0.6f, 0f, -1f), thumb = SUP)
            return Demo("punho-atras", listOf(k(0f), k(1f)), setOf(FOREARM), emptySet(), listOf(Gear.barbell(0.13f, 0.6f)), 2200, yaw = 150f)
        }
        val p = v(0f, 0.545f, 0f); val pitch = 40f; val f = v(0.17f, ANKLE_Y, 0.42f)
        fun k(u: Float) = sym(p, pitch, v(0.16f, 0.56f + 0.05f * u, 0.60f - 0.03f * u), f, v(0.4f, -0.6f, -0.5f), KNEE_UP, thumb = if (reverse) PRON else SUP)
        return Demo("punho-$reverse", listOf(k(-1f), k(1f)), setOf(FOREARM), emptySet(), listOf(Gear.bench(0.42f, -0.55f, 0.18f), Gear.barbell(0.12f, 0.5f)), 2200, yaw = 50f)
    }

    // ================= Tríceps =================
    fun pushdown(rope: Boolean, single: Boolean = false, band: Boolean = false): Demo {
        val pitch = 9f; val anchor = v(if (single) 0.2f else 0f, 2.05f, 0.46f)
        val degs = listOf(112f, 60f, 6f)
        var keys = curlKeys(STAND, pitch, FEET, if (rope) 0.07f else 0.17f, v(0f, -1f, 0.10f), degs, { d -> if (rope) V(0f, sin(rad(d)), cos(rad(d))) else PRON }, elbowX = 0.22f)
        if (rope) keys = keys.mapIndexed { i, k -> val o = v(0.10f * i / 2f, 0f, 0f); k.copy(handL = k.handL + o, handR = k.handR - o) }
        if (single) keys = keys.map { it.copy(handL = it.handL + v(0.03f, 0f, 0f), handR = v(-0.19f, STAND_Y + 0.09f, 0.1f), elbowR = v(-1f, 0f, -0.7f), thumbR = v(0f, 0.6f, 1f)) }
        val g = when { band ->
            listOf(Gear.band { listOf(it.handL to anchor, it.handR to anchor) }, Gear.grips())
            rope -> listOf(Gear.cable(anchor), Gear.rope(anchor))
            single -> listOf(Gear.cable(anchor, away = 4.8f, from = { listOf(it.handL) }), Gear.grips(right = false))
            else -> listOf(Gear.cable(anchor), Gear.shortBar(0.26f))
        }
        return Demo("pulley-$rope-$single-$band", keys, setOf(TRICEPS), setOf(FOREARM), g, 2700, yaw = 78f)
    }

    fun skullCrusher(eq0: Eq): Demo {
        val eq = eq0.oneOf(Eq.BARBELL, Eq.DUMBBELL, Eq.CABLE, Eq.KETTLEBELL); val p = v(0f, 0.545f, 0f); val s = sh(p, -90f); val u = v(0f, 0.96f, -0.28f).norm()
        val db = eq != Eq.BARBELL; val x = if (db) 0.18f else 0.16f; val el = V(0.2f, s.y, s.z) + u * (UPPER_ARM + 0.03f)
        val b = v(0f, -0.28f, -0.96f).norm()
        val keys = listOf(6f, 62f, 112f).map { d ->
            val h = el + (u * cos(rad(d)) + b * sin(rad(d))) * (FORE_ARM + GRIP_FWD)
            sym(p, -90f, V(x, h.y, h.z), v(0.31f, ANKLE_Y, 0.42f), v(0.25f, 1f, 0.6f), KNEE_UP, thumb = if (db) v(0f, -sin(rad(d)), -cos(rad(d))) else PRON)
        }
        return Demo("testa-$eq", keys, setOf(TRICEPS), setOf(FOREARM), listOf(Gear.bench(0.42f, -0.88f, 0.17f)) + held(if (eq == Eq.CABLE) Eq.BARBELL else eq, 0.62f, 0.15f), yaw = 62f)
    }

    fun overheadExtension(eq0: Eq, single: Boolean = false): Demo {
        val eq = eq0.orElse(Eq.DUMBBELL); val s = sh(STAND, 0f); val u = v(0f, 1f, 0.18f).norm(); val b = v(0f, 0.18f, -1f).norm()
        val x = if (eq == Eq.BARBELL) 0.13f else 0.05f; val el = V(0.17f, s.y + 0.05f, s.z) + u * UPPER_ARM
        val anchor = v(0f, 0.6f, -0.75f)
        val keys = listOf(8f, 70f, 128f).map { d ->
            val f = u * cos(rad(d)) + b * sin(rad(d)); val h = el + f * (FORE_ARM + GRIP_FWD)
            val k = sym(STAND, -2f, V(if (single) 0.17f else x, h.y, h.z), FEET, v(0.35f, 0.4f, 1f), thumb = if (eq == Eq.BARBELL) PRON else if (single) v(-1f, 0f, 0f) else V(-0.7f, f.y * -0.6f, f.z * -0.6f))
            if (single) k.copy(handR = v(-0.19f, STAND_Y + 0.09f, 0.1f), elbowR = v(-1f, 0f, -0.7f), thumbR = v(0f, 0.6f, 1f)) else k
        }.reversed()
        val g = when { single ->
            listOf(Gear.dumbbells(right = false))
            eq == Eq.CABLE -> listOf(Gear.cable(anchor, away = -1f), Gear.rope(anchor))
            eq == Eq.BARBELL -> listOf(Gear.barbell(0.15f, 0.62f))
            else -> listOf<Prop>({ b2 ->
                val d = (b2.handL - b2.elL)
                Gear.oneDumbbell(V(0f, d.y, d.z), 0.03f)(this, b2)
            })
        }
        return Demo("frances-$eq-$single", keys, setOf(TRICEPS), setOf(DELT_FRONT), g, yaw = 118f)
    }

    fun kickback(cable: Boolean): Demo {
        val p = v(0f, 0.86f, -0.22f); val pitch = 62f; val s = sh(p, pitch); val back = torsoUp(pitch) * -1f; val down = V.DOWN.perp(back)
        val el = V(0.23f, s.y, s.z) + (back * 0.98f - torsoFwd(pitch) * 0.12f).norm() * UPPER_ARM
        val keys = listOf(100f, 50f, 4f).map { d ->
            val f = back * cos(rad(d)) + down * sin(rad(d))
            sym(p, pitch, el + f * (FORE_ARM + GRIP_FWD), v(0.15f, ANKLE_Y, -0.02f), v(0.1f, 1f, 0.2f), thumb = (down * -cos(rad(d)) + back * sin(rad(d)))* -1f)
        }
        val a = v(0f, 0.5f, 0.95f)
        return Demo("coice-$cable", keys, setOf(TRICEPS), setOf(DELT_REAR), if (cable) listOf(Gear.cable(a, both = true), Gear.grips()) else listOf(Gear.dumbbells(0.85f)), yaw = 80f)
    }

    fun strapsTriceps(): Demo {
        val heel = tiptoe(0.1f, -0.75f, 35f)
        val (p1, a1) = plank(heel, 1.12f)
        val (p2, a2) = plank(heel, 0.88f)
        val h = v(0.17f, 1.02f, sh(p1, a1).z + 0.55f)
        fun k(p: V, a: Float) = sym(p, a, h, heel, v(0.2f, -1f, 0.4f), v(0f, -1f, 0.4f), footDir = V.FWD, toe = 35f, thumb = PRON, nod = -8f)
        return Demo("triceps-fita", listOf(k(p1, a1), k(p2, a2)), setOf(TRICEPS), setOf(ABS), listOf(Gear.straps(v(0f, 2.3f, h.z + 0.1f), 0.05f)), yaw = 60f)
    }

    // ================= Pernas =================
    enum class Load { BACK, FRONT, GOBLET, SIDES, OVERHEAD, NONE, ZERCHER, BELT, CROSSED }

    fun squat(eq: Eq, load: Load = Load.BACK, sumo: Boolean = false, depth: Float = 0.43f, box: Boolean = false, jump: Boolean = false, press: Boolean = false, landmine: Boolean = false): Demo {
        val f = if (sumo) v(0.42f, ANKLE_Y, 0.02f) else v(0.20f, ANKLE_Y, 0.02f)
        val fd = if (sumo) v(0.8f, 0f, 1f) else v(0.35f, 0f, 1f); val kn = if (sumo) v(1f, 0f, 0.75f) else v(0.45f, 0f, 1f)
        val upright = load != Load.BACK && load != Load.NONE && load != Load.CROSSED
        fun key(u: Float): Rig {
            val yTop = if (sumo) 0.872f else STAND_Y - 0.012f
            val p = v(0f, lerp(yTop, depth + (if (sumo) 0.07f else 0f), u), lerp(-0.005f, if (sumo) -0.17f else if (upright) -0.22f else -0.27f, kotlin.math.sqrt(u)))
            val pitch = lerp(3f, if (sumo) 22f else if (upright) 25f else 40f, kotlin.math.sqrt(u))
            val s = sh(p, pitch); val up = torsoUp(pitch); val fw = torsoFwd(pitch)
            var elbow = v(0.4f, -1f, -0.5f); var thumb = PRON; var palm = V.ZERO
            val h = when (load) {
                Load.BACK -> (s + up * 0.045f - fw * 0.105f).let { v(0.36f, it.y, it.z) }
                Load.FRONT -> { elbow = v(0.25f, -0.35f, 1f); (s + up * 0.03f + fw * 0.135f).let { v(0.25f, it.y, it.z) } }
                Load.CROSSED -> { elbow = v(0.4f, -1f, 0.5f); (s + up * -0.02f + fw * 0.30f).let { v(0.05f, it.y, it.z) } }
                Load.GOBLET -> { elbow = v(0.4f, -1f, 0.25f); thumb = v(-0.6f, 0.2f, -0.6f); (s - up * 0.10f + fw * 0.21f).let { v(0.05f, it.y, it.z) } }
                Load.ZERCHER -> { elbow = v(0.3f, -1f, 0.2f); thumb = v(-0.4f, 0.6f, -0.3f); (s - up * 0.07f + fw * 0.27f).let { v(0.10f, it.y, it.z) } }
                Load.OVERHEAD -> { elbow = v(1f, 0f, -0.3f); v(0.44f, s.y + 0.61f, lerp(0.03f, 0.0f, u)) }
                Load.SIDES -> { elbow = v(0.6f, 0f, -1f); thumb = NEUTRAL; v(if (sumo) 0.09f else 0.29f, s.y - ARM + 0.012f, s.z + 0.03f) }
                Load.BELT -> { elbow = v(1f, -0.4f, 0f); v(0.3f, 1.0f, 0.42f) }
                Load.NONE -> {
                    elbow = v(1f, -0.4f, 0f)
                    thumb = V.UP
                    lerp(v(0.24f, s.y - ARM + 0.03f, s.z + 0.05f), v(0.12f, s.y - 0.04f, s.z + 0.52f), kotlin.math.sqrt(u))
                }
            }
            return sym(p, pitch, h, f, elbow, kn, footDir = fd, thumb = thumb, palm = palm)
        }
        var keys = listOf(key(0f), key(0.45f), key(1f))
        if (landmine) {
            val s = sh(v(0f, STAND_Y - 0.012f, 0f), 0f); val h = v(0.05f, s.y + 0.36f, s.z + 0.42f)
            keys = keys.reversed() + keys[0].copy(handL = h, handR = h.mirror())
        } else if (press) {
            val s = sh(v(0f, STAND_Y - 0.012f, 0f), 0f)
            keys = keys.reversed() + keys[0].copy(handL = v(0.25f, s.y + ARM, s.z), handR = v(-0.25f, s.y + ARM, s.z), elbowL = v(1f, -0.6f, 0.3f), elbowR = v(-1f, -0.6f, 0.3f))
        }
        if (jump) {
            val j = v(0f, 0.22f, 0f)
            keys = keys.reversed() + keys[0].let { it.copy(pelvis = it.pelvis + j, handL = it.handL + j, handR = it.handR + j, footL = it.footL + j + v(-0.05f, -0.02f, -0.02f), footR = it.footR + j + v(0.05f, -0.02f, -0.02f), footDirL = v(0.1f, -0.4f, 0.9f), footDirR = v(-0.1f, -0.4f, 0.9f)) }
        }
        val g = when (load) {
            Load.BACK, Load.FRONT, Load.OVERHEAD -> when (eq) {
                Eq.SMITH -> listOf(Gear.smith())
                Eq.BAND -> listOf(Gear.grips(), Gear.band(feetAnchors))
                Eq.KETTLEBELL -> listOf(Gear.kettlebells())
                Eq.DUMBBELL -> listOf(Gear.dumbbells())
                else -> listOf(Gear.barbell())
            }
            Load.GOBLET -> if (landmine) listOf<Prop>({ b ->
                val h = (b.handL + b.handR) * 0.5f; val foot = V(0f, 0.05f, 1.75f); val d = (h - foot).norm()
                inHand(3) { rod(foot, h + d * 0.05f, 0.016f) }
                for (i in 0..1) disc(h - d * (0.16f + i * 0.05f), d, 0.17f, 0.022f)
                box(V(0f, 0.03f, 1.78f), V(0.14f, 0.03f, 0.14f), color = FRAME, gloss = 0.5f)
            }) else if (eq == Eq.KETTLEBELL) listOf(Gear.kettlebell { it.chestUp * -1f }) else listOf<Prop>({ b -> Gear.oneDumbbell(b.chestUp * -1f, 0.09f)(this, b) })
            Load.SIDES -> if (sumo) listOf(if (eq == Eq.KETTLEBELL) Gear.kettlebell() else Gear.oneDumbbell()) else held(eq.oneOf(Eq.DUMBBELL, Eq.KETTLEBELL))
            Load.ZERCHER -> listOf(Gear.barAt { b -> val c = (b.elL + b.elR) * 0.5f; c + (b.chestUp * 0.055f) + b.chestFwd * 0.02f })
            Load.BELT -> listOf(Gear.raw {
                beam(V(-0.4f, 1f, 0.42f), V(0.4f, 1f, 0.42f), 0.02f)
                for (s in listOf(-0.4f, 0.4f)) beam(V(s, 0.03f, 0.42f), V(s, 1f, 0.42f))
            }, { b ->
                rod(b.pelvis + V(0f, -0.02f, 0.13f), V(0f, 0.05f, 0.05f), 0.012f)
                for (i in 0..2) disc(V(0f, 0.10f + i * 0.045f, 0.05f), V.UP, 0.15f, 0.02f)
            })
            else -> if (eq == Eq.STRAPS) listOf(Gear.straps(v(0f, 2.1f, 1.3f), 0.05f)) else emptyList()
        }
        return Demo("agachamento-$eq-$load-$sumo-$depth-$box-$jump-$press-$landmine", keys, if (sumo) setOf(QUADS, GLUTES, ADDUCTORS) else setOf(QUADS, GLUTES), if (press || landmine) SQUAT_HELP + DELT_FRONT + TRICEPS else SQUAT_HELP, g + (if (box) listOf(Gear.step(depth - 0.125f, -0.36f, 0.17f, 0.24f)) else emptyList()), 3300, loop = false, yaw = 48f)
    }

    fun hackSquat(pendulum: Boolean = false): Demo {
        val pitch = -28f; val u = torsoUp(pitch); val f = v(0.19f, 0.26f, 0.46f); val dir = v(0f, 0.42f, 0.9f)
        fun k(d: Float): Rig {
            val p = v(0f, 1.075f, 0.145f) - u * d
            val s = sh(p, pitch)
            return sym(p, pitch, s + v(0.27f, 0.02f, 0.13f), f, v(0.5f, -1f, 0.4f), v(0.35f, 0.5f, 1f), footDir = dir, thumb = v(-0.1f, 0.3f, -1f))
        }
        return Demo("hack-$pendulum", listOf(k(0f), k(0.44f)), setOf(QUADS), setOf(GLUTES, ADDUCTORS), listOf({ b ->
            val n = b.fwd * -0.165f; pad(b.pelvis + n - b.up * 0.05f, b.pelvis + n + b.up * 0.72f, b.fwd, 0.32f)
            for (s in listOf(-1f, 1f)) {
                rod(V(b.shL.x * 0.75f * s, b.shL.y + 0.10f, b.shL.z - 0.10f), V(b.shL.x * 0.75f * s, b.shL.y + 0.07f, b.shL.z + 0.12f), 0.045f, PAD, 0.12f)
                disc(b.pelvis + n * 1.7f + b.up * 0.4f + V(0.40f * s, 0f, 0f), V.SIDE, 0.19f, 0.022f)
                disc(b.pelvis + n * 1.7f + b.up * 0.4f + V(0.45f * s, 0f, 0f), V.SIDE, 0.19f, 0.022f)
            }
            rod(b.pelvis + n * 1.7f + b.up * 0.4f - V.SIDE * 0.5f, b.pelvis + n * 1.7f + b.up * 0.4f + V.SIDE * 0.5f, 0.02f)
            val o = v(0f, 1.075f, 0.145f) + n * 1.7f
            for (s in listOf(-0.22f, 0.22f)) {
                val a = o - u * 0.62f
                val c = o + u * 0.75f
                beam(V(s, maxOf(a.y, 0.04f), a.z), V(s, c.y, c.z), 0.022f)
                beam(V(s, c.y, c.z), V(s, 0.04f, c.z), 0.022f)
                beam(V(s, 0.03f, c.z), V(s, 0.03f, 0.6f), 0.022f)
            }
        }, Gear.footPlate(v(0.32f, 0.2f, 0f))), 3200, yaw = 52f)
    }

    fun legPress(single: Boolean = false, horizontal: Boolean = false, calf: Boolean = false): Demo {
        val pitch = if (horizontal) -28f else -52f; val p = v(0f, if (horizontal) 0.50f else 0.36f, 0f)
        val dir = if (horizontal) v(0f, 0.06f, 1f).norm() else v(0f, 0.72f, 0.69f); val fdir = V(0f, dir.z, -dir.y)
        val knee = v(0.35f, 1f, -0.3f)
        fun k(reach: Float, tilt: Float = 0f): Rig {
            val fd = (fdir * cos(rad(tilt)) + dir * sin(rad(tilt))).norm()
            val b = sym(p, pitch, p + v(0.27f, -0.02f, 0.13f), p + v(0.16f, 0f, 0f) + dir * reach + fdir * (if (horizontal) 0.06f else 0.05f), v(0.7f, -0.5f, -0.6f), knee, footDir = fd, thumb = v(0f, 0.3f, 1f))
            return if (single) b.copy(footR = v(-0.2f, ANKLE_Y, 0.62f), kneeR = v(-0.3f, 1f, 0.4f), footDirR = V.FWD) else b
        }
        val keys = if (calf) listOf(k(0.80f, -18f), k(0.80f, 32f)) else listOf(k(0.835f), k(0.62f), k(0.40f))
        return Demo("leg-press-$single-$horizontal-$calf", keys, if (calf) setOf(CALVES) else setOf(QUADS, GLUTES), if (calf) emptySet() else setOf(HAMSTRINGS, ADDUCTORS), listOf({ b ->
            val u = b.up; val f = b.fwd; val n = f * -0.165f
            pad(p + n, p + n + u * 0.74f, f, 0.34f); pad(p + V(0f, -0.15f, -0.10f), p + V(0f, -0.13f, 0.17f), V.UP, 0.34f)
            beam(p + n * 1.35f + u * 0.5f, V(0f, 0.03f, (p + n + u * 0.5f).z), 0.03f); beam(p + V(0f, -0.2f, 0.05f), V(0f, 0.03f, 0.05f), 0.03f)
            for (s in listOf(-0.2f, 0.2f)) rod(p + V(s * 1.35f, -0.12f, 0.13f), p + V(s * 1.35f, 0.02f, 0.13f), 0.015f, RUBBER, 0.2f)
            // plataforma e carrinho com anilhas
            val at = p + dir * ((b.ankleL - p).dot(dir) + 0.095f); val c = at + fdir * 0.11f
            val pushed = if (calf) p + dir * (0.80f + 0.10f + ((b.toeL - p).dot(dir) - (0.80f + 0.05f)).coerceIn(-0.05f, 0.12f)) + fdir * 0.11f else c
            box(pushed, V(0.32f, 0.26f, 0.014f), Rot(fdir.cross(dir), fdir, dir), 0.008f, FRAME, 0.55f)
            for (s in listOf(-1f, 1f)) { rod(pushed + dir * 0.09f + V.SIDE * (0.2f * s), pushed + dir * 0.09f + V.SIDE * (0.56f * s), 0.02f); disc(pushed + dir * 0.09f + V.SIDE * (0.41f * s), V.SIDE, 0.19f, 0.022f); disc(pushed + dir * 0.09f + V.SIDE * (0.46f * s), V.SIDE, 0.19f, 0.022f)
                val r0 = p + dir * 0.50f - fdir * 0.22f + V.SIDE * (0.27f * s); val r1 = p + dir * 1.18f - fdir * 0.22f + V.SIDE * (0.27f * s)
                beam(r0, r1, 0.022f); beam(r1, V(r1.x, 0.03f, r1.z), 0.022f); beam(V(r1.x, 0.03f, r1.z), V(r1.x, 0.03f, -0.35f), 0.022f) }
        }), 3200, yaw = 58f)
    }

    enum class Lunge { FORWARD, REVERSE, SPLIT, BULGARIAN, LATERAL, CURTSY, STEP_UP, JUMP, PISTOL }

    fun lunge(eq: Eq, kind: Lunge, overhead: Boolean = false): Demo {
        fun arms(p: V, pitch: Float): Triple<V, V, V> {
            val s = sh(p, pitch)
            return when { overhead ->
                Triple(v(0.26f, s.y + ARM + 0.02f, s.z), v(1f, 0f, 0.3f), PRON)
                eq == Eq.BARBELL || eq == Eq.SMITH -> (s + torsoUp(pitch) * 0.045f - torsoFwd(pitch) * 0.105f).let { Triple(v(0.36f, it.y, it.z), v(0.4f, -1f, -0.5f), PRON) }
                eq == Eq.NONE -> Triple(v(0.22f, p.y + 0.09f, p.z + 0.10f), v(1f, 0f, -0.7f), v(0f, 0.6f, 1f))
                else -> Triple(v(0.29f, s.y - ARM + 0.012f, s.z + 0.03f), v(0.6f, 0f, -1f), NEUTRAL)
            }
        }
        fun rig(p: V, pitch: Float, fl: V, fr: V, kl: V, kr: V, toeR: Float, dl: V = V.FWD, dr: V = V.FWD): Rig {
            val (h, e, t) = arms(p, pitch)
            return Rig(p, pitch, h, h.mirror(), fl, fr, e, e.mirror(), kl, kr, dl, dr, toeR = toeR, thumbL = t, thumbR = t.mirror(), nod = 0f)
        }
        val fw = v(0.12f, 0f, 1f); val bw = v(-0.05f, -0.6f, 0.8f)
        val up = STAND_Y - 0.006f
        val stand = rig(v(0f, up, 0f), 1f, v(0.11f, ANKLE_Y, 0f), v(-0.11f, ANKLE_Y, 0f), fw, fw.mirror(), 0f)
        val props = when { overhead ->
            listOf(Gear.dumbbells())
            eq == Eq.NONE -> emptyList()
            eq == Eq.BARBELL -> listOf(Gear.barbell())
            eq == Eq.SMITH -> listOf(Gear.smith())
            else -> held(eq.oneOf(Eq.DUMBBELL, Eq.KETTLEBELL))
        }
        var extra = emptyList<Prop>(); var yaw = 62f; var help = setOf(HAMSTRINGS, ADDUCTORS)
        val keys = when (kind) {
            Lunge.FORWARD -> {
                val f = v(0.11f, ANKLE_Y, 0.66f)
                val b = tiptoe(-0.11f, 0.125f, 58f)
                listOf(stand, rig(v(0f, 0.80f, 0.22f), 6f, v(0.11f, 0.17f, 0.42f), tiptoe(-0.11f, 0.125f, 28f), fw, bw, 28f), rig(v(0f, 0.52f, 0.30f), 4f, f, b, fw, bw, 58f))
            }
            Lunge.REVERSE -> {
                val f = v(0.11f, ANKLE_Y, 0f)
                listOf(stand, rig(v(0f, 0.80f, -0.12f), 8f, f, v(-0.11f, 0.17f, -0.42f), fw, bw, 25f), rig(v(0f, 0.52f, -0.33f), 10f, f, tiptoe(-0.11f, -0.52f, 58f), fw, bw, 58f))
            }
            Lunge.CURTSY -> {
                yaw = 25f
                val f = v(0.11f, ANKLE_Y, 0f)
                listOf(stand, rig(v(0.03f, 0.56f, -0.24f), 14f, f, tiptoe(0.34f, -0.46f, 55f), fw, v(-0.6f, -0.5f, 0.6f), 55f, dr = v(-0.1f, 0f, 1f)))
            }
            Lunge.SPLIT -> {
                val f = v(0.11f, ANKLE_Y, 0.34f)
                listOf(rig(v(0f, 0.85f, 0.02f), 3f, f, tiptoe(-0.11f, -0.26f, 34f), fw, bw, 34f), rig(v(0f, 0.52f, -0.02f), 5f, f, tiptoe(-0.11f, -0.26f, 60f), fw, bw, 60f))
            }
            Lunge.BULGARIAN -> {
                val f = v(0.11f, ANKLE_Y, 0.36f)
                val b = v(-0.11f, 0.535f, -0.52f)
                extra = listOf(Gear.benchAcross(0.42f, -0.60f, 0.42f))
                val d = v(0f, -0.35f, -1f)
                help = setOf(HAMSTRINGS, ADDUCTORS)
                listOf(rig(v(0f, 0.875f, 0.13f), 8f, f, b, fw, bw, 0f, dr = d), rig(v(0f, 0.56f, 0.03f), 18f, f, b, fw, bw, 0f, dr = d))
            }
            Lunge.LATERAL -> {
                yaw = 15f
                listOf(stand, rig(v(0.30f, 0.54f, -0.24f), 34f, v(0.46f, ANKLE_Y, 0f), v(-0.42f, ANKLE_Y, 0f), v(0.3f, 0f, 1f), v(-0.2f, 0f, 1f), 0f))
            }
            Lunge.STEP_UP -> {
                extra = listOf(Gear.step(0.42f, 0.42f, 0.18f, 0.32f))
                val f = v(0.11f, 0.42f + ANKLE_Y - 0.012f, 0.40f)
                listOf(rig(v(0f, 0.93f, 0.02f), 14f, f, v(-0.11f, ANKLE_Y, -0.02f), fw, fw.mirror(), 0f), rig(v(0f, 1.13f, 0.24f), 18f, f, v(-0.11f, 0.57f, 0.02f), fw, fw.mirror(), 18f), rig(v(0f, up + 0.408f, 0.39f), 1f, f, v(-0.11f, 0.42f + ANKLE_Y - 0.012f, 0.40f), fw, fw.mirror(), 0f))
            }
            Lunge.JUMP -> {
                val f = v(0.11f, ANKLE_Y, 0.34f)
                listOf(rig(v(0f, 0.55f, -0.02f), 6f, f, tiptoe(-0.11f, -0.26f, 60f), fw, bw, 60f), rig(v(0f, 1.05f, 0f), 2f, v(0.11f, 0.26f, 0.16f), v(-0.11f, 0.28f, -0.18f), fw, bw, 35f))
            }
            Lunge.PISTOL -> {
                val f = v(0.07f, ANKLE_Y, 0.02f)
                fun a(r: Rig, z: Float) = r.copy(handL = sh(r.pelvis, r.pitch) + v(0.1f, z, 0.52f), handR = sh(r.pelvis, r.pitch) + v(-0.1f, z, 0.52f), thumbL = V.UP, thumbR = V.UP, elbowL = v(1f, -0.4f, 0f), elbowR = v(-1f, -0.4f, 0f))
                help = setOf(ADDUCTORS, ABS)
                listOf(a(rig(v(0f, up - 0.01f, 0f), 6f, f, v(-0.12f, 0.24f, 0.30f), fw, v(0f, 0.4f, 1f), 0f, dr = v(0f, 0.3f, 1f)), -0.1f), a(rig(v(0f, 0.40f, -0.20f), 36f, f, v(-0.12f, 0.40f, 0.64f), v(0.2f, 0f, 1f), v(0f, 1f, 0.3f), 0f, dr = v(0f, 0.9f, 0.4f)), -0.02f))
            }
        }
        return Demo("afundo-$eq-$kind-$overhead", keys, setOf(QUADS, GLUTES), help, extra + props, 3200, yaw = yaw)
    }

    private val MSEAT = v(0f, 0.68f, 0f)
    private val MHANDS = v(0.27f, 0.60f, 0.10f)
    private val MTHUMB = v(0f, 0.2f, 1f)
    private fun sideHandles(): Prop = { for (s in listOf(-0.27f, 0.27f)) {
        rod(V(s, 0.59f, 0.03f), V(s, 0.60f, 0.18f), 0.016f, RUBBER, 0.2f)
        beam(V(s, 0.58f, 0.05f), V(0f, 0.48f, 0.05f), 0.014f)
    } }

    fun legExtension(single: Boolean): Demo {
        val e = v(0.5f, -0.1f, -1f); val k = v(0.1f, 1f, 0.2f); val K = v(0.12f, 0.70f, 0.42f)
        fun f(d: Float) = K + v(0f, -cos(rad(d)), sin(rad(d))) * SHIN
        fun r(d: Float): Rig {
            val b = sym(MSEAT, -14f, MHANDS, f(d), e, k, footDir = v(0f, sin(rad(d)) * 0.98f, cos(rad(d))), thumb = MTHUMB)
            return if (single) b.copy(footR = f(-12f).mirror(), footDirR = v(0f, -0.2f, 1f)) else b
        }
        val pv = v(0f, 0.70f, 0.42f)
        return Demo("extensora-$single", listOf(r(-12f), r(40f), r(84f)), setOf(QUADS), emptySet(), listOf(Gear.seat(MSEAT, -14f, 0.42f), sideHandles(), if (single) ({ b ->
            val d = (b.ankleL - b.kneeL).norm()
            val n = d.cross(V.SIDE).norm()
            val c = b.ankleL - d * 0.06f - n * 0.098f
            rod(c - V.SIDE * 0.1f, c + V.SIDE * 0.1f, 0.048f, PAD, 0.12f)
            beam(c + V.SIDE * 0.13f, V(0.29f, pv.y, pv.z), 0.016f)
        }) else Gear.roller(-1f, pv)), yaw = 60f)
    }

    fun seatedLegCurl(): Demo {
        val e = v(0.5f, -0.1f, -1f); val k = v(0.1f, 1f, 0.2f); val K = v(0.12f, 0.70f, 0.42f)
        fun r(d: Float) = sym(MSEAT, -14f, MHANDS, K + v(0f, -cos(rad(d)), sin(rad(d))) * SHIN, e, k, footDir = v(0f, sin(rad(d + 8f)), cos(rad(d + 8f))), thumb = MTHUMB)
        return Demo("flexora-sentado", listOf(r(80f), r(28f), r(-24f)), setOf(HAMSTRINGS), setOf(CALVES), listOf(Gear.seat(MSEAT, -14f, 0.42f), sideHandles(), Gear.roller(1f, v(0f, 0.70f, 0.42f)), Gear.pads(0.055f) { v(0f, 0.875f, 0.32f) }), yaw = 62f)
    }

    fun lyingLegCurl(): Demo {
        val p = v(0f, 0.66f, 0f); val K = v(0.11f, 0.645f, -0.42f)
        fun r(d: Float) = sym(p, 86f, v(0.22f, 0.46f, 0.62f), K + v(0f, sin(rad(d)), -cos(rad(d))) * SHIN, v(0.7f, -0.6f, -0.3f), V.DOWN, footDir = v(0f, -cos(rad(d)) * 0.9f - 0.0f, -sin(rad(d)) - 0.35f), nod = -8f, thumb = v(-0.3f, 0f, 1f))
        return Demo("mesa-flexora", listOf(r(0f), r(55f), r(108f)), setOf(HAMSTRINGS), setOf(CALVES), listOf(Gear.bench(0.525f, -0.40f, 0.82f), Gear.grips(), Gear.roller(1f, v(0f, 0.645f, -0.42f))), yaw = 118f)
    }

    fun standingLegCurl(): Demo {
        val p = v(0f, STAND_Y - 0.004f, 0f); val K = v(-0.11f, STAND_Y - THIGH, 0.03f)
        fun r(d: Float) = sym(p, 14f, v(0.2f, 1.12f, 0.45f), v(0.11f, ANKLE_Y, 0f), v(0.6f, -0.8f, -0.3f), nod = 0f).copy(footR = K + v(0f, -cos(rad(d)), -sin(rad(d))) * SHIN, kneeR = v(0f, 0f, 1f), footDirR = v(0f, -sin(rad(d)), cos(rad(d))))
        return Demo("flexora-em-pe", listOf(r(8f), r(55f), r(105f)), setOf(HAMSTRINGS), setOf(CALVES), listOf(Gear.grips(), Gear.raw { beam(V(0f, 0.03f, 0.5f), V(0f, 1.15f, 0.5f), 0.03f); beam(V(-0.25f, 1.12f, 0.46f), V(0.25f, 1.12f, 0.46f), 0.016f); pad(V(0f, 0.60f, 0.16f), V(0f, 0.95f, 0.14f), V.BACK, 0.34f); beam(V(0f, 0.75f, 0.2f), V(0f, 0.75f, 0.5f)); box(V(0f, 0.02f, 0.47f), V(0.25f, 0.02f, 0.18f), color = FRAME, gloss = 0.5f) }, { b ->
            val d = (b.ankleR - b.kneeR).norm(); val n = d.cross(V.SIDE).norm(); val c = b.ankleR - d * 0.07f + n * 0.098f; rod(c - V.SIDE * 0.1f, c + V.SIDE * 0.1f, 0.048f, PAD, 0.12f); beam(c - V.SIDE * 0.13f, V(-0.24f, b.kneeR.y, b.kneeR.z), 0.016f) }), yaw = 235f)
    }

    fun nordic(): Demo {
        fun r(a: Float): Rig {
            val p = v(0f, 0.09f, 0f) + torsoUp(a) * THIGH
            val s = sh(p, a)
            return sym(p, a, s + torsoFwd(a) * 0.26f + v(0.16f, 0f, 0f) - torsoUp(a) * 0.12f, v(0.1f, 0.12f, -0.44f), v(1f, -0.8f, 0f), V.FWD, footDir = v(0f, -0.9f, -0.4f), thumb = v(-1f, 0.3f, 0f), palm = torsoFwd(a), nod = 0f)
        }
        return Demo("nordica", listOf(r(2f), r(62f)), setOf(HAMSTRINGS), setOf(GLUTES, LOWER_BACK), listOf(Gear.mat(-0.6f, 1.2f), Gear.roller(1f, along = 0.03f)), 3600, yaw = 70f)
    }

    fun calfRaise(eq: Eq, seated: Boolean, single: Boolean = false): Demo {
        val top = 0.11f
        fun heel(toe: Float) = tiptoe(if (single) 0.04f else 0.11f, 0.125f, toe)
        if (seated) {
            fun r(t: Float): Rig {
                val a = tiptoe(0.13f, 0.52f, t) + v(0f, top, 0f)
                return sym(v(0f, 0.585f, 0f), 2f, v(0.16f, 0.80f, 0.36f), a, v(0.7f, -0.5f, -0.6f), KNEE_UP, footDir = V.FWD, toe = t, nod = 0f)
            }
            return Demo("panturrilha-sentado", listOf(r(-16f), r(32f)), setOf(CALVES), emptySet(), listOf(Gear.seat(v(0f, 0.585f, 0f)), Gear.step(top, 0.58f, 0.09f, 0.26f), { b ->
                val k = (b.kneeL + b.kneeR) * 0.5f
                val c = V(0f, k.y + 0.12f, k.z - 0.08f)
                rod(c - V.SIDE * 0.25f, c + V.SIDE * 0.25f, 0.05f, PAD, 0.12f)
                rod(c + V(-0.2f, 0.06f, 0f), c + V(0.2f, 0.06f, 0f), 0.015f)
                val e = c + V(0f, 0.02f, 0.45f)
                beam(c, e, 0.02f)
                disc(e, V.SIDE, 0.15f, 0.03f)
                disc(e, V.SIDE, 0.05f, 0.035f, ACCENT, 0.4f)
            }), 2300, yaw = 65f)
        }
        val bar = eq == Eq.BARBELL || eq == Eq.SMITH; val mach = eq == Eq.MACHINE
        fun r(t: Float): Rig {
            val a = heel(t) + v(0f, top, 0f); val p = v(0f, a.y + THIGH + SHIN - 0.004f, 0.02f + (a.z * 0.4f)); val s = sh(p, 0f)
            val h = when { bar ->
                v(0.36f, s.y + 0.045f, s.z - 0.105f)
                mach -> s + v(0.27f, 0.02f, 0.14f)
                eq == Eq.NONE -> v(0.22f, p.y + 0.09f, p.z + 0.10f)
                else -> v(0.29f, s.y - ARM + 0.012f, s.z + 0.03f)
            }
            val b = sym(p, 0f, h, a, if (bar || mach) v(0.4f, -1f, if (mach) 0.4f else -0.4f) else if (eq == Eq.NONE) v(1f, 0f, -0.7f) else v(0.6f, 0f, -1f), footDir = V.FWD, toe = t, thumb = if (bar) PRON else if (eq == Eq.NONE) v(0f, 0.6f, 1f) else if (mach) v(-0.1f, 0.3f, -1f) else NEUTRAL)
            return if (single) b.copy(footR = a + v(-0.18f, 0.18f, -0.28f), kneeR = v(0f, 0f, 1f), footDirR = v(0f, -0.7f, 0.5f), toeR = 0f) else b
        }
        val g = when { mach ->
            listOf<Prop>({ b ->
                for (s in listOf(-1f, 1f)) rod(V(0.17f * s, b.shL.y + 0.10f, b.shL.z - 0.10f), V(0.17f * s, b.shL.y + 0.08f, b.shL.z + 0.12f), 0.045f, PAD, 0.12f)
                beam(V(-0.2f, b.shL.y + 0.14f, b.shL.z - 0.12f), V(0.2f, b.shL.y + 0.14f, b.shL.z - 0.12f))
                beam(V(0f, b.shL.y + 0.14f, b.shL.z - 0.12f), V(0f, 1.5f, -0.75f))
                beam(V(0f, 0.03f, -0.75f), V(0f, 1.6f, -0.75f), 0.035f)
                beam(V(0f, 0.03f, -0.75f), V(0f, 0.03f, 0.1f), 0.03f)
            })
            eq == Eq.NONE -> emptyList()
            else -> held(eq)
        }
        return Demo("panturrilha-$eq-$single", listOf(r(-18f), r(36f)), setOf(CALVES), emptySet(), listOf(Gear.step(top, 0.18f, 0.10f, 0.3f)) + g, 2300, yaw = 125f)
    }

    fun hipThrust(eq: Eq, floor: Boolean, single: Boolean = false): Demo {
        val s0 = if (floor) v(0f, 0.115f, -0.42f) else v(0f, 0.545f, -0.45f)
        val off = when (eq) { Eq.DUMBBELL -> 0.205f; Eq.MACHINE -> 0.19f; Eq.SMITH -> 0.158f; else -> 0.178f }
        val at: (Body) -> V = { b -> resting(b, b.pelvis + b.fwd * (off - 0.03f), when (eq) { Eq.DUMBBELL -> 0.075f; Eq.MACHINE -> 0.055f; Eq.SMITH -> 0.013f; else -> 0.04f }, if (eq == Eq.DUMBBELL) 0.24f else 0.2f) }
        fun r(a: Float): Rig {
            val p = pelvisFor(s0, a); val bar = p + torsoFwd(a) * off
            val free = eq == Eq.NONE
            val h = if (free) (if (floor) v(0.33f, 0f, -0.02f) else v(0.47f, 0.42f, -0.42f)) else V(0.30f, bar.y, bar.z)
            val b = sym(p, a, h, v(0.17f, ANKLE_Y, if (floor) 0.38f else 0.46f), v(1f, -0.3f, -0.4f), v(0.2f, 1f, 0.35f), thumb = if (!free) PRON else if (floor) v(-0.2f, 0f, -1f) else V.FWD, palm = if (free) V.DOWN else V.ZERO, nod = if (floor) 0f else 14f)
            val q = (if (single) b.copy(footR = (p + v(-0.1f, 0f, 0f) + (torsoUp(a) * -1f + v(0f, 0.12f, 0f)).norm() * 0.84f).let { V(it.x, maxOf(it.y, 0.13f), it.z) }, kneeR = v(0f, 1f, 0f), footDirR = v(0f, 1f, 0.1f)) else b)
            return if (free) q else at(solve(q)).let { c -> q.copy(handL = V(0.30f, c.y, c.z), handR = V(-0.30f, c.y, c.z)) }
        }
        val keys = if (floor) listOf(r(-90f), r(-122f)) else listOf(r(-58f), r(-94f))
        val g = when (eq) {
            Eq.NONE -> emptyList()
            Eq.DUMBBELL -> listOf<Prop>({ b ->
                val c = at(b)
                rod(c - V.SIDE * 0.16f, c + V.SIDE * 0.16f, 0.015f)
                for (x in listOf(-0.2f, 0.2f)) disc(c + V.SIDE * x, V.SIDE, 0.075f, 0.04f)
            })
            Eq.SMITH -> listOf(Gear.smith(at))
            Eq.MACHINE -> listOf(Gear.pads(0.055f, 0.26f, at), { b -> for (x in listOf(-0.42f, 0.42f)) {
                val c = at(b) + V.SIDE * x
                rod(at(b), c, 0.014f)
                beam(c, V(x, 0.62f, -0.75f), 0.018f)
            } })
            else -> listOf(Gear.barAt(0.2f, padded = true, at = at))
        }
        return Demo("pelvica-$eq-$floor-$single", keys, setOf(GLUTES), setOf(HAMSTRINGS, QUADS), listOf(if (floor) Gear.mat(-0.85f, 0.65f) else Gear.benchAcross(0.42f, -0.52f, 0.5f)) + g, 2800, yaw = 68f)
    }

    fun abductor(open: Boolean): Demo {
        fun r(x: Float, k: Float) = sym(SEAT, -10f, v(0.27f, 0.52f, 0.10f), v(x, 0.17f, 0.42f - x * 0.15f), v(0.5f, -0.1f, -1f), v(k, 0.6f, 0.6f), footDir = v(x * 0.8f, 0f, 1f), thumb = MTHUMB)
        val c = r(0.12f, 0.05f); val w = r(0.50f, 1.4f); val s = if (open) 1f else -1f
        return Demo("abdutora-$open", if (open) listOf(c, w) else listOf(w, c), setOf(if (open) ABDUCTORS else ADDUCTORS), if (open) setOf(GLUTES) else emptySet(), listOf(Gear.seat(SEAT, -10f), Gear.raw { for (x in listOf(-0.27f, 0.27f)) rod(V(x, 0.5f, 0.02f), V(x, 0.52f, 0.18f), 0.016f, RUBBER, 0.2f) }, { b ->
            for ((k, a) in listOf(b.kneeL to b.ankleL, b.kneeR to b.ankleR)) {
                val sx = if (k.x > 0) 1f else -1f
                val o = V(sx * s * 0.105f, 0f, 0f)
                val c0 = lerp(k, b.pelvis, 0.16f) + o + V(0f, 0.01f, 0f)
                box(c0, V(0.03f, 0.075f, 0.10f), Rot.axis(V.UP, k.x * 0.9f), 0.02f)
                beam(c0 + V(sx * s * 0.03f, -0.05f, 0f), V(a.x + sx * s * 0.115f, 0.075f, a.z), 0.016f); beam(V(a.x + sx * s * 0.115f, 0.075f, a.z), V(a.x, 0.06f, a.z), 0.014f)
                box(V(a.x, 0.075f, a.z + 0.05f), V(0.07f, 0.01f, 0.14f), Rot.axis(V.UP, a.x * 0.8f), 0.006f, FRAME, 0.5f)
            }
        }), 2800, yaw = if (open) 104f else 18f)
    }

    /** Pé preso no cabo ou solto: abdução, adução e coice em pé. */
    fun standingHip(kind: Int, cable: Boolean): Demo { // 0 = abdução, 1 = adução, 2 = coice
        val p = v(0f, STAND_Y - 0.004f, 0f)
        fun r(f: V, bend: Float, pitch: Float) = sym(p, pitch, v(0.2f, 1.08f, if (kind == 2) 0.48f else 0.45f), v(0.09f, ANKLE_Y, 0f), v(0.6f, -0.8f, -0.4f), nod = 0f).copy(footL = f, footR = v(-0.09f, ANKLE_Y, 0f), footDirL = V(0f, if (kind == 2) -0.35f else 0f, 1f), bend = bend, kneeL = v(0.05f, 0f, 1f))
        val keys = when (kind) { 0 ->
            listOf(r(v(0.03f, 0.13f, 0.05f), 0f, 4f), r(v(0.60f, 0.27f, 0.03f), 4f, 4f))
            1 -> listOf(r(v(0.50f, 0.22f, 0.04f), 0f, 4f), r(v(-0.06f, 0.12f, 0.12f), 0f, 4f))
            else -> listOf(r(v(0.10f, 0.13f, 0.02f), 0f, 14f), r(v(0.10f, 0.34f, -0.62f), 0f, 22f))
        }
        val anchor = when (kind) { 0 -> v(-0.85f, 0.12f, 0.06f); 1 -> v(0.95f, 0.12f, 0.06f); else -> v(0.1f, 0.12f, 0.85f) }
        val rail = Gear.raw {
            beam(V(-0.3f, 1.08f, 0.47f), V(0.3f, 1.08f, 0.47f), 0.014f)
            for (x in listOf(-0.3f, 0.3f)) beam(V(x, 0.03f, 0.47f), V(x, 1.08f, 0.47f), 0.02f)
        }
        val cuff: Prop = { b -> disc(b.ankleL + V(0f, 0.05f, 0f), b.kneeL - b.ankleL, 0.062f, 0.025f, RUBBER, 0.1f) }
        return Demo("quadril-em-pe-$kind-$cable", keys, setOf(when (kind) { 0 ->
            ABDUCTORS
            1 -> ADDUCTORS
            else -> GLUTES
        }), if (kind == 0) setOf(GLUTES) else if (kind == 2) setOf(HAMSTRINGS) else emptySet(), listOf(Gear.grips(), rail) + (if (cable) listOf(cuff, Gear.cable(anchor, from = { listOf(it.ankleL + V(0f, 0.05f, 0f)) })) else emptyList()), 2800, yaw = when (kind) { 0 -> 158f; 1 -> 20f; else -> 100f })
    }

    /** Quatro apoios: coice, abdução ou perdigueiro. */
    fun allFours(kind: Int): Demo { // 0 = coice, 1 = abdução, 2 = perdigueiro
        val p = v(0f, 0.50f, -0.05f); val a = 84f; val s = sh(p, a); val k0 = v(0.11f, 0.12f, -0.52f)
        fun r(l: Float): Rig {
            val b = sym(p, a, v(0.2f, 0f, s.z + 0.02f), k0, v(0.4f, 0f, -1f), v(0f, -1f, 0.25f), footDir = v(0f, -0.35f, -1f), thumb = v(-1f, 0f, 0.05f), palm = V.DOWN, nod = -10f)
            return when (kind) {
                0 -> b.copy(footL = lerp(k0, v(0.11f, 0.98f, -0.42f), l), kneeL = lerp(v(0f, -1f, 0.25f), v(0f, -1f, -0.9f), l), footDirL = lerp(v(0f, -0.35f, -1f), v(0f, 0.2f, 1f), l).let { if (it.len() < 0.4f) v(0f, 1f, 0f) else it })
                1 -> b.copy(footL = lerp(k0, v(0.52f, 0.45f, -0.48f), l), kneeL = lerp(v(0f, -1f, 0.25f), v(1f, -0.1f, 0.3f), l))
                else -> b.copy(footL = lerp(k0, v(0.1f, 0.52f, -0.89f), l), footDirL = lerp(v(0f, -0.35f, -1f), v(0f, -1f, -0.2f), l), kneeL = v(0f, -1f, 0.2f), handR = lerp(v(-0.2f, 0f, s.z + 0.02f), v(-0.2f, s.y + 0.05f, s.z + 0.56f), l), palmR = lerp(V.DOWN, v(0.2f, -1f, 0f), l), thumbR = lerp(v(1f, 0f, 0f), v(0.9f, 0.3f, 0f), l))
            }
        }
        val main = when (kind) { 0 -> setOf(GLUTES); 1 -> setOf(ABDUCTORS); else -> setOf(LOWER_BACK, GLUTES) }
        return Demo("quatro-apoios-$kind", listOf(r(0f), r(1f)), main, if (kind == 2) setOf(ABS, DELT_REAR) else setOf(HAMSTRINGS), listOf(Gear.mat(-0.75f, 0.8f)), 2800, yaw = if (kind == 1) 125f else 70f)
    }

    /** Deitado de lado: abdução com perna esticada ou concha. */
    fun sideLying(clam: Boolean): Demo {
        // deitado sobre o lado direito: x é para onde o corpo está virado, o lado esquerdo aponta para cima
        val p = v(0f, 0.18f, 0f); val out = v(1f, 0f, -0.2f)
        fun r(l: Float) = Rig(
            p, 90f, v(0.30f, 0.0f, 0.30f), v(0.10f, 0.06f, 0.98f),
            if (clam) v(0.02f, 0.20f, -0.50f) else v(0f, 0.27f + 0.44f * l, -0.84f + 0.14f * l), if (clam) v(0.02f, 0.10f, -0.50f) else v(0f, 0.09f, -0.85f),
            v(0.5f, 1f, 0f), v(1f, 0f, 0f), if (clam) lerp(v(1f, 0.05f, 0f), v(0.55f, 1f, 0f), l) else v(1f, 0f, 0f), v(1f, 0f, 0f), out, out,
            roll = 90f, bend = -9f, palmL = V.DOWN, thumbL = V.FWD, palmR = V.UP, thumbR = v(-1f, 0f, 0f),
        )
        return Demo("deitado-lado-$clam", listOf(r(0f), r(1f)), setOf(ABDUCTORS), setOf(GLUTES), listOf(Gear.mat(-0.95f, 1.1f)), 2800, yaw = 238f)
    }

    fun lateralWalk(): Demo {
        val p = v(0f, 0.80f, -0.10f)
        fun r(l: Float, rr: Float, x: Float) = sym(p + v(x, 0f, 0f), 22f, v(0.20f, p.y + 0.1f, p.z + 0.14f), FEET, v(1f, 0f, -0.7f), v(0.2f, 0f, 1f), thumb = v(0f, 0.6f, 1f)).copy(footL = v(l, ANKLE_Y, 0f), footR = v(-rr, ANKLE_Y, 0f), footDirL = V.FWD, footDirR = V.FWD)
        return Demo("passo-lateral", listOf(r(0.16f, 0.16f, 0f), r(0.40f, 0.16f, 0.10f)), setOf(ABDUCTORS), setOf(GLUTES, QUADS), listOf({ b ->
            val o = V(0f, 0.17f, 0.045f)
            rod(b.ankleL + o, b.ankleR + o, 0.012f, ACCENT, 0.1f)
            rod(b.ankleL + o + V(0f, 0f, -0.1f), b.ankleR + o + V(0f, 0f, -0.1f), 0.012f, ACCENT, 0.1f)
        }), 2400, yaw = 15f)
    }

    fun wallSit(): Demo {
        val p = v(0f, 0.51f, -0.13f)
        fun r(d: Float) = sym(p + v(0f, d, 0f), -2f, v(0.21f, 0.66f, 0.18f), v(0.17f, ANKLE_Y, 0.30f), v(0.8f, 0f, -0.6f), v(0.1f, 0.4f, 1f), thumb = v(-1f, 0f, 0f), palm = V.DOWN)
        return Demo("parede", listOf(r(0f), r(-0.008f)), setOf(QUADS), setOf(GLUTES), listOf(Gear.raw { box(V(0f, 0.8f, -0.30f), V(0.6f, 0.8f, 0.02f), color = 0x30343D, gloss = 0.05f) }), 3600, yaw = 60f)
    }

    fun sissy(): Demo {
        fun r(l: Float): Rig {
            val a = tiptoe(0.12f, 0.10f, lerp(8f, 52f, l))
            val p = lerp(v(0f, STAND_Y, 0f), v(0f, 0.60f, 0.13f), l)
            return sym(p, lerp(0f, -34f, l), v(0.2f, p.y + 0.12f, p.z + 0.10f), a, v(1f, 0f, -0.7f), V.FWD, footDir = V.FWD, toe = lerp(8f, 52f, l), thumb = v(0f, 0.6f, 1f))
        }
        return Demo("sissy", listOf(r(0f), r(1f)), setOf(QUADS), setOf(ABS), emptyList(), yaw = 65f)
    }

    // ================= Abdômen =================
    private val LIE = v(0f, 0.115f, 0f)

    /** Mãos ao lado da cabeça, para um tronco com inclinação [a] e coluna enrolada [curl]. */
    private fun headHands(p: V, a: Float, curl: Float): Pair<V, V> {
        val s = sh(p, a, curl)
        val u = torsoUp(a + curl)
        val f = torsoFwd(a + curl)
        return s + u * 0.25f + f * 0.02f + v(0.13f, 0f, 0f) to u * 0.3f + v(1f, 0f, 0f)
    }

    fun crunch(full: Boolean = false, oblique: Boolean = false, weighted: Boolean = false, touch: Int = 0): Demo { // touch: 1 = pés, 2 = calcanhares
        val f = if (touch == 1) v(0.08f, 0.95f, 0.10f) else v(0.16f, ANKLE_Y, 0.42f)
        fun r(l: Float): Rig {
            val a = -90f + (if (full) 62f * l else 0f); val c = (if (full) 26f else 44f) * l
            val (h0, e0) = headHands(LIE, a, c)
            val s = sh(LIE, a, c)
            val u = torsoUp(a + c)
            val fw = torsoFwd(a + c)
            val h = when {
                touch == 1 -> s + (v(0.08f, 0.93f, 0.1f) - s).norm() * 0.56f + v(0.05f, 0f, 0f)
                touch == 2 -> v(0.27f, 0.10f, s.z + 0.52f)
                weighted -> s - u * 0.02f + fw * 0.225f + v(0.10f, 0f, 0f)
                else -> h0
            }
            val e = when { touch != 0 -> v(1f, 0f, 0f); weighted -> v(1f, -0.3f, 0.6f); else -> e0 }
            return sym(LIE, a, h, f, e, KNEE_UP, footDir = if (touch == 1) V.BACK else V.FWD, curl = c, nod = 12f * l, thumb = if (touch != 0) V.UP else if (weighted) u else (u * -0.4f + fw * 1f)).copy(twist = if (oblique) 34f * l else 0f, bend = if (touch == 2) -18f * l else 0f)
        }
        val g = if (weighted) listOf<Prop>({ b ->
            val c = (b.handL + b.handR) * 0.5f
            disc(c, b.chestFwd, 0.15f, 0.018f)
            disc(c, b.chestFwd, 0.05f, 0.022f, ACCENT, 0.4f)
        }) else emptyList()
        return Demo("abdominal-$full-$oblique-$weighted-$touch", listOf(r(0f), r(1f)), if (oblique || touch == 2) setOf(OBLIQUES, ABS) else setOf(ABS), if (oblique) emptySet() else setOf(OBLIQUES), listOf(Gear.mat(-0.95f, 0.65f)) + g, 2600, yaw = 80f)
    }

    fun declineCrunch(weighted: Boolean): Demo {
        val p = v(0f, 0.66f, 0f); val f = v(0.12f, 0.42f, 0.62f)
        fun r(l: Float): Rig {
            val a = -110f + 40f * l
            val c = 34f * l
            val (h, e) = headHands(p, a, c)
            return sym(p, a, h, f, e, v(0.1f, 1f, 0.2f), curl = c, nod = 10f * l, footDir = v(0f, -0.2f, 1f), thumb = torsoUp(a + c) * -0.4f + torsoFwd(a + c))
        }
        val u = torsoUp(-110f); val n = torsoFwd(-110f) * -0.155f
        return Demo("abdominal-declinado", listOf(r(0f), r(1f)), setOf(ABS), setOf(OBLIQUES), listOf(Gear.raw {
            pad(p + n + u * 0.75f, p + n - u * 0.14f, torsoFwd(-110f), 0.30f)
            beam(p + n * 1.4f + u * 0.62f, V(0f, 0.03f, (p + u * 0.62f).z))
            beam(p + n * 1.4f, V(0f, 0.03f, 0f))
            beam(V(0f, 0.03f, -0.8f), V(0f, 0.03f, 0.45f))
        }, Gear.roller(-1f), Gear.kneePit(0.055f)), 2800, yaw = 60f)
    }

    fun machineCrunch(rotation: Boolean = false): Demo {
        if (rotation) {
            fun r(t: Float): Rig {
                val s = sh(SEAT, 0f)
                val q = Rot.axis(V.UP, rad(t))
                fun w(o: V) = V(0f, s.y, s.z) + q * o
                return sym(SEAT, 0f, V.ZERO, SEAT_FEET).copy(twist = t, handL = w(v(0.22f, -0.16f, 0.30f)), handR = w(v(-0.22f, -0.16f, 0.30f)), elbowL = q * v(1f, -0.6f, 0f), elbowR = q * v(-1f, -0.6f, 0f), thumbL = V.UP, thumbR = V.UP)
            }
            return Demo("rotacao-maquina", listOf(r(-38f), r(38f)), setOf(OBLIQUES), setOf(ABS), listOf(Gear.seat(SEAT), Gear.grips(), { b ->
                val c = (b.handL + b.handR) * 0.5f
                beam(b.handL - V(0f, 0.08f, 0f), b.handR - V(0f, 0.08f, 0f), 0.016f)
                beam(c - V(0f, 0.08f, 0f), V(c.x, 0.05f, c.z + 0.02f).let { V(0f, c.y - 0.08f, 0.52f) }, 0.018f)
                beam(V(0f, c.y - 0.08f, 0.52f), V(0f, 0.04f, 0.62f), 0.028f)
            }), 3200, yaw = 25f)
        }
        fun r(l: Float): Rig {
            val a = -4f + 8f * l
            val c = 46f * l
            val s = sh(SEAT, a, c)
            val u = torsoUp(a + c)
            val f = torsoFwd(a + c)
            return sym(SEAT, a, s + u * 0.10f + f * 0.17f + v(0.2f, 0f, 0f), SEAT_FEET, v(0.6f, -1f, 0.4f), curl = c, nod = 8f * l, thumb = PRON)
        }
        return Demo("abdominal-maquina", listOf(r(0f), r(1f)), setOf(ABS), setOf(OBLIQUES), listOf(Gear.seat(SEAT, -6f, backLen = 0.45f), Gear.lever(v(0.50f, 1.0f, -0.12f), mid = v(0.50f, 1.38f, 0.12f))), 2800, yaw = 52f)
    }

    fun cableCrunch(): Demo {
        val a = v(0f, 2.05f, 0.62f); val f = v(0.11f, 0.11f, -0.40f)
        fun r(l: Float): Rig {
            val p = v(0f, 0.50f, lerp(-0.02f, -0.14f, l))
            val pit = lerp(8f, 32f, l)
            val c = 48f * l
            val s = sh(p, pit, c)
            val u = torsoUp(pit + c)
            val fw = torsoFwd(pit + c)
            return sym(p, pit, s + u * 0.21f + fw * 0.19f + v(0.09f, 0f, 0f), f, v(0.6f, -1f, 0.5f), v(0f, -0.4f, 1f), footDir = v(0f, -0.35f, -1f), curl = c, nod = 14f * l, thumb = u * -1f)
        }
        return Demo("abdominal-polia", listOf(r(0f), r(1f)), setOf(ABS), setOf(OBLIQUES), listOf(Gear.cable(a), Gear.rope(a), Gear.mat(-0.6f, 0.4f)), 2800, yaw = 60f)
    }

    fun legRaise(bent: Boolean, reverse: Boolean = false): Demo {
        fun r(l: Float): Rig { val lift = if (reverse) l else 0f; val a = -90f; val p = LIE + v(0f, 0.09f * lift, 0f); val d = lerp(4f, if (bent) 96f else 86f, l); val f = if (bent) p + v(0.08f, 0f, 0f) + v(0f, sin(rad(d)), cos(rad(d))) * THIGH + (if (reverse) v(0f, 0.10f * l, lerp(0.40f, 0.16f, l)) else v(0f, -0.02f, lerp(0.42f, 0.36f, l))) else p + v(0.07f, 0f, 0f) + v(0f, sin(rad(d)), cos(rad(d))) * 0.855f
            return sym(p, a - 14f * lift, v(0.27f, 0f, 0.02f), f, v(1f, 0.1f, -0.2f), v(0f, 1f, -0.3f), footDir = if (bent) v(0f, 0.5f, 1f) else v(0f, cos(rad(d)) * 0.7f + 0.1f, lerp(0.7f, -0.3f, l)), palm = V.DOWN) }
        return Demo("pernas-$bent-$reverse", listOf(r(0f), r(0.5f), r(1f)), setOf(ABS), setOf(OBLIQUES, QUADS), listOf(Gear.mat(-0.95f, 0.95f)), 3200, yaw = 62f)
    }

    fun hangingLegRaise(bent: Boolean, support: Boolean, toBar: Boolean = false): Demo {
        val y = 2.12f
        fun r(l: Float): Rig {
            val a = -12f * l - (if (toBar) 28f * l else 0f)
            val p = if (support) v(0f, 1.02f, 0f) else pelvisFor(v(0f, y - 0.655f, -0.02f - 0.05f * l), a)
            val d = lerp(-3f, if (toBar) 140f else 92f, l)
            val f = if (bent) p + v(0.08f, 0f, 0f) + v(0f, -cos(rad(d)), sin(rad(d))) * THIGH + v(0f, -0.42f, lerp(-0.02f, 0.0f, l)) else p + v(0.07f, 0f, 0f) + v(0f, -cos(rad(d)), sin(rad(d))) * 0.855f
            val s = sh(p, a)
            return if (support) sym(p, a * 0.4f, v(0.29f, s.y - 0.18f, s.z + 0.32f), f, v(0.25f, -1f, -0.5f), v(0f, 0.2f, 1f), footDir = v(0f, lerp(-0.6f, 0.3f, l), 0.8f), thumb = V.UP) else sym(p, a, v(0.28f, y, 0f), f, v(1f, -0.6f, 0.1f), v(0f, 0.2f, 1f), footDir = v(0f, lerp(-0.6f, 0.3f, l), 0.8f), curl = 16f * l)
        }
        return Demo("pernas-barra-$bent-$support-$toBar", listOf(r(0f), r(0.5f), r(1f)), setOf(ABS), setOf(OBLIQUES, QUADS, FOREARM), if (support) listOf(Gear.grips(), { b ->
            for (x in listOf(-1f, 1f)) {
                val e = b.elL.let { V(abs(it.x) * x, it.y, it.z) }
                val h = V(b.handL.x * x, b.handL.y, b.handL.z)
                box(V(e.x, e.y - 0.075f, (e.z + h.z) / 2 - 0.06f), V(0.055f, 0.025f, 0.17f))
                beam(V(e.x, e.y - 0.12f, e.z), V(e.x, e.y - 0.12f, -0.35f))
                beam(V(e.x, 0.03f, -0.35f), V(e.x, 1.75f, -0.35f))
                beam(V(e.x, 0.03f, -0.35f), V(e.x, 0.03f, 0.35f))
            }
            pad(V(0f, 1.0f, -0.18f), V(0f, 1.6f, -0.18f), V.FWD, 0.30f)
            beam(V(-0.27f, 1.3f, -0.35f), V(0.27f, 1.3f, -0.35f))
            beam(V(0f, 1.3f, -0.35f), V(0f, 1.3f, -0.2f))
        }) else listOf(Gear.pullBar(y)), 3200, yaw = 55f)
    }

    private fun abs(x: Float) = kotlin.math.abs(x)

    fun plankHold(kind: Int = 0): Demo { // 0 = antebraços, 1 = escalador, 2 = toque nos ombros, 3 = invertida, 4 = remada renegada, 5 = sobe e desce
        val toe = 62f; val ankle = tiptoe(0.09f, -0.85f, toe)
        val (p, a) = plank(ankle, if (kind == 0) 0.335f else 0.565f)
        val s = sh(p, a)
        val main = setOf(ABS); val help = setOf(OBLIQUES, DELT_FRONT, QUADS)
        when (kind) {
            0 -> {
                fun r(d: Float) = sym(p + v(0f, d, 0f), a, v(0.17f, 0.045f, s.z + 0.335f), ankle, v(0.2f, -1f, -0.35f), V.DOWN, footDir = V.FWD, toe = toe, thumb = v(-0.15f, 1f, 0f), nod = -10f)
                return Demo("prancha", listOf(r(0.002f), r(0.012f)), main, help, listOf(Gear.mat(-1f, 0.9f)), 4000, yaw = 60f)
            }
            1 -> {
                fun r(l: Boolean): Rig {
                    val b = sym(p, a, v(0.22f, 0f, s.z + 0.01f), ankle, v(0.4f, 0f, -1f), V.DOWN, footDir = V.FWD, toe = toe, palm = V.DOWN, thumb = v(-1f, 0f, 0.05f))
                    val k = v(0.10f, 0.24f, -0.10f)
                    return if (l) b.copy(footL = k, kneeL = v(0.1f, -0.3f, 1f), footDirL = v(0f, -0.9f, 0.3f), toeL = 0f) else b.copy(footR = k.mirror(), kneeR = v(-0.1f, -0.3f, 1f), footDirR = v(0f, -0.9f, 0.3f), toeR = 0f)
                }
                return Demo("escalador", listOf(r(true), r(false)), main, help, listOf(Gear.mat(-1f, 0.8f)), 1300, loop = false, yaw = 60f)
            }
            2 -> {
                val b = sym(p, a, v(0.2f, 0f, s.z + 0.01f), ankle + v(0.08f, 0f, 0f), v(0.4f, 0f, -1f), V.DOWN, footDir = V.FWD, toe = toe, palm = V.DOWN, thumb = v(-1f, 0f, 0.05f))
                val t = b.copy(handL = s + v(-0.17f, -0.115f, 0.02f), palmL = v(-0.2f, 1f, 0f), thumbL = v(0f, 0f, 1f), elbowL = v(0.6f, -1f, 0f))
                return Demo("toque-ombros", listOf(b, t), main, help, listOf(Gear.mat(-1f, 0.8f)), 2200, yaw = 35f)
            }
            3 -> {
                val h = v(0.1f, 0.09f, 0.85f)
                val leg = THIGH + SHIN - 0.004f
                var lo = -90f
                var hi = -20f
                repeat(24) {
                    val m = (lo + hi) / 2
                    if (sh(v(0f, h.y, h.z) + torsoUp(m) * leg, m).y < 0.56f) lo = m else hi = m
                }
                val q = v(0f, h.y, h.z) + torsoUp(lo) * leg
                fun r(d: Float) = sym(q + v(0f, d, 0f), lo, v(0.24f, 0f, sh(q, lo).z), h, v(0.3f, 0f, -1f), V.UP, footDir = v(0f, 0.9f, 0.4f), palm = V.DOWN, thumb = v(-1f, 0f, 0.05f))
                return Demo("prancha-invertida", listOf(r(0f), r(-0.012f)), setOf(GLUTES, HAMSTRINGS), setOf(LOWER_BACK, TRICEPS), listOf(Gear.mat(-0.8f, 1f)), 4000, yaw = 60f)
            }
            4 -> {
                val q = plank(ankle, 0.68f)
                val s2 = sh(q.first, q.second)
                val b = sym(q.first, q.second, v(0.2f, 0.09f, s2.z + 0.01f), ankle + v(0.1f, 0f, 0f), v(0.3f, 0.6f, -1f), V.DOWN, footDir = V.FWD, toe = toe, thumb = V.FWD)
                val t = b.copy(handL = q.first + torsoUp(q.second) * 0.16f + v(0.24f, 0.0f, 0f))
                return Demo("renegada", listOf(b, t), setOf(LATS, ABS), PULL_HELP, listOf(Gear.dumbbells(1.35f)), 2800, yaw = 60f)
            }
            else -> {
                val lowP = plank(ankle, 0.335f)
                val lo = sym(lowP.first, lowP.second, v(0.2f, 0.045f, sh(lowP.first, lowP.second).z + 0.30f), ankle, v(0.3f, -1f, -0.35f), V.DOWN, footDir = V.FWD, toe = toe, thumb = v(-0.15f, 1f, 0f))
                val hi = sym(p, a, v(0.22f, 0.045f, s.z + 0.06f), ankle, v(0.4f, 0f, -1f), V.DOWN, footDir = V.FWD, toe = toe, thumb = v(-0.6f, 0.3f, 0.6f))
                return Demo("prancha-flexao", listOf(lo, hi), setOf(ABS, TRICEPS), help, listOf(Gear.mat(-1f, 0.9f)), 2800, yaw = 60f)
            }
        }
    }

    fun sidePlank(): Demo {
        // apoiado no antebraço direito, corpo de lado
        val sy = 0.50f; val f = v(0f, 0.075f, -0.92f)
        val len = 0.855f + 0.45f; val a = Math.toDegrees(kotlin.math.asin(((sy - f.y) / len).toDouble())).toFloat()
        fun r(d: Float): Rig {
            val p = f + v(0f, sin(rad(a)), cos(rad(a))) * 0.855f + v(0f, d, 0f)
            val c = p + torsoUp(90f - a) * 0.45f
            return Rig(p, 90f - a, p + v(0.12f, 0.17f, 0.02f), v(0.36f, 0.055f, c.z + 0.02f), f + v(0f, 0.10f, 0.0f), f, v(0.1f, 1f, 0.3f), v(-0.3f, -1f, 0f), v(1f, 0f, 0f), v(1f, 0f, 0f), v(1f, 0f, -0.15f), v(1f, 0f, -0.15f), roll = 90f, thumbL = v(1f, 0.2f, 0.2f), thumbR = v(0f, 1f, 0f), nod = 0f)
        }
        return Demo("prancha-lateral", listOf(r(0f), r(-0.02f)), setOf(OBLIQUES), setOf(ABS, ABDUCTORS), listOf(Gear.mat(-1.05f, 0.8f)), 4000, yaw = 62f)
    }

    fun russianTwist(weighted: Boolean): Demo {
        val p = v(0f, 0.13f, 0f)
        fun r(t: Float): Rig {
            val a = -36f
            val s = sh(p, a, 12f)
            val x = t / 45f
            val h = s + v(0.30f * x, -0.18f, 0.36f - 0.08f * abs(x))
            return sym(p, a, V.ZERO, v(0.1f, 0.26f, 0.60f), curl = 12f, knee = v(0f, 1f, 0.3f), footDir = v(0f, 0.3f, 1f)).copy(twist = t, handL = h + v(0.05f, 0f, 0f), handR = h - v(0.05f, 0f, 0f), thumbL = v(-0.5f, 0.8f, 0f), thumbR = v(0.5f, 0.8f, 0f), elbowL = v(1f, -0.6f, 0f), elbowR = v(-1f, -0.6f, 0f))
        }
        return Demo("giro-russo-$weighted", listOf(r(-45f), r(45f)), setOf(OBLIQUES), setOf(ABS), listOf<Prop>(Gear.mat(-0.6f, 0.8f)) + (if (weighted) listOf(Gear.plate(V.FWD)) else emptyList()), 2600, yaw = 25f)
    }

    fun bicycleCrunch(): Demo {
        fun r(s: Float): Rig {
            val c = 38f
            val (h, e) = headHands(LIE, -90f, c)
            val near = LIE + v(0.09f, 0.40f, -0.02f) + v(0f, 0.02f, 0.40f)
            val far = LIE + v(-0.09f, 0.22f, 0.82f)
            val b = sym(LIE, -90f, h, near, e, v(0f, 1f, -0.2f), curl = c, nod = 8f, footDir = v(0f, 0.3f, 1f), thumb = torsoUp(-90f + c) * -0.4f + torsoFwd(-90f + c))
            return b.copy(footL = if (s > 0) near else far.mirror(), footR = if (s > 0) far else near.mirror(), twist = 30f * s, kneeL = v(0f, 1f, -0.2f), kneeR = v(0f, 1f, -0.2f))
        }
        return Demo("abdominal-bicicleta", listOf(r(1f), r(-1f)), setOf(ABS, OBLIQUES), setOf(QUADS), listOf(Gear.mat(-0.95f, 0.95f)), 2400, yaw = 55f)
    }

    fun vUp(): Demo {
        fun r(l: Float): Rig {
            val a = -90f + 44f * l
            val c = 14f * l
            val s = sh(LIE, a, c)
            val f = LIE + v(0.07f, 0f, 0f) + v(0f, sin(rad(6f + 52f * l)), cos(rad(6f + 52f * l))) * 0.855f
            val up = v(0.12f, s.y + 0.03f, s.z - 0.58f)
            return sym(LIE, a, lerp(up, s + (f - s).norm() * 0.58f + v(0.08f, 0f, 0f), l) + v(0f, 0.18f * l * (1 - l) * 4f, 0f), f, v(1f, 0.2f, 0f), v(0f, 1f, -0.3f), footDir = v(0f, 0.7f, 0.4f), curl = c, nod = 6f * l, thumb = PRON)
        }
        return Demo("abdominal-v", listOf(r(0f), r(0.5f), r(1f)), setOf(ABS), setOf(QUADS, OBLIQUES), listOf(Gear.mat(-1.2f, 0.95f)), 2800, yaw = 62f)
    }

    fun deadBug(): Demo {
        fun r(s: Float): Rig {
            val c = sh(LIE, -90f)
            val up = v(0.2f, c.y + 0.58f, c.z)
            val down = v(0.2f, c.y + 0.1f, c.z - 0.57f)
            val kn = LIE + v(0.1f, 0.42f, 0.42f)
            val ex = LIE + v(0.1f, 0.10f, 0.85f)
            return sym(LIE, -90f, up, kn, v(1f, 0f, 0.2f), v(0f, 1f, -0.1f), footDir = v(0f, 0.6f, 0.8f), thumb = v(-0.4f, 0f, -1f)).copy(handL = if (s > 0) down else up, handR = (if (s > 0) up else down).mirror(), footR = (if (s > 0) ex else kn).mirror(), footL = if (s > 0) kn else ex)
        }
        return Demo("inseto-morto", listOf(r(1f), r(-1f)), setOf(ABS), setOf(OBLIQUES), listOf(Gear.mat(-1.15f, 0.95f)), 3400, yaw = 58f)
    }

    fun abWheel(): Demo {
        fun r(l: Float): Rig {
            val a = lerp(50f, 86f, l)
            val p = v(0f, 0.09f, -0.1f) + v(0f, cos(rad(lerp(-12f, 58f, l))), sin(rad(lerp(-12f, 58f, l)))) * THIGH
            val s = sh(p, a, 16f * (1 - l))
            val y = 0.085f
            val dz = kotlin.math.sqrt((0.58f * 0.58f - (s.y - y) * (s.y - y)).coerceAtLeast(0.01f))
            return sym(p, a, v(0.12f, y, s.z + dz), v(0.1f, 0.12f, -0.54f), v(0.8f, 0.3f, -0.6f), V.DOWN + V.FWD * 0.3f, footDir = v(0f, -0.35f, -1f), curl = 16f * (1 - l), nod = -8f)
        }
        return Demo("roda", listOf(r(0f), r(1f)), setOf(ABS), setOf(LATS, OBLIQUES, DELT_FRONT), listOf(Gear.mat(-0.75f, 0.1f), { b ->
            val c = (b.handL + b.handR) * 0.5f
            rod(c - V.SIDE * 0.19f, c + V.SIDE * 0.19f, 0.016f, RUBBER, 0.2f)
            disc(c, V.SIDE, 0.095f, 0.03f)
            disc(c, V.SIDE, 0.06f, 0.034f, ACCENT, 0.4f)
        }), 3200, yaw = 65f)
    }

    fun sideBend(): Demo {
        val s = sh(STAND, 0f)
        fun r(b: Float): Rig {
            val d = b / 25f
            return sym(STAND, 0f, v(0.29f, s.y - ARM + 0.012f, 0.04f), FEET, v(0.6f, 0f, -1f), thumb = NEUTRAL).copy(bend = -b, handL = v(0.29f + 0.10f * maxOf(d, 0f), s.y - ARM + 0.02f - 0.09f * d, 0.04f), handR = v(-0.12f + 0.12f * d, s.y + 0.27f - 0.02f * d, s.z - 0.02f), elbowR = v(-1f, 0.3f, 0f), thumbR = v(0f, -1f, 0.3f))
        }
        return Demo("inclinacao-lateral", listOf(r(-12f), r(25f)), setOf(OBLIQUES), setOf(ABS), listOf(Gear.dumbbells(right = false)), 2900, yaw = 12f)
    }

    fun cableTwist(kind: Int): Demo { // 0 = Pallof, 1 = de baixo para cima, 2 = de cima para baixo
        val s = sh(STAND, 0f)
        fun r(t: Float, h: V) = sym(STAND, 0f, V.ZERO, v(0.2f, ANKLE_Y, 0.02f), v(1f, -0.8f, 0f)).copy(handL = h + v(0.03f, 0f, 0f), handR = h - v(0.03f, 0.03f, 0f), twist = t, thumbL = V.UP, thumbR = V.UP, elbowL = v(1f, -0.8f, 0f), elbowR = v(-1f, -0.8f, 0f))
        val y = when (kind) { 0 -> s.y - 0.12f; 1 -> 0.15f; else -> 1.95f }
        val keys = when (kind) { 0 ->
            listOf(r(0f, v(0f, y, s.z + 0.19f)), r(0f, v(0f, y, s.z + 0.55f)))
            1 -> listOf(r(38f, v(0.36f, s.y - 0.46f, s.z + 0.30f)), r(0f, v(0f, s.y - 0.10f, s.z + 0.54f)), r(-38f, v(-0.36f, s.y + 0.20f, s.z + 0.38f)))
            else -> listOf(r(38f, v(0.36f, s.y + 0.22f, s.z + 0.38f)), r(0f, v(0f, s.y - 0.08f, s.z + 0.54f)), r(-38f, v(-0.36f, s.y - 0.46f, s.z + 0.28f)))
        }
        val a = v(1.05f, y, 0.15f)
        return Demo("polia-giro-$kind", keys, setOf(OBLIQUES), setOf(ABS, DELT_FRONT), listOf(Gear.cable(a), Gear.grips()), 3000, yaw = -15f)
    }

    // ================= Cardio e corpo todo =================
    fun walk(run: Boolean = false, treadmill: Boolean = false, high: Boolean = false, stairs: Boolean = false, elliptical: Boolean = false, load: Boolean = false): Demo {
        val base = if (treadmill) 0.16f else 0f; val pitch = if (run) 9f else 3f
        fun key(i: Int): Rig {
            val ph = i / 8f * 2 * Math.PI.toFloat()
            fun foot(p: Float, s: Float): Triple<V, Float, Boolean> {
                if (elliptical) return Triple(v(0.11f * s, 0.27f + 0.09f * sin(p), 0.24f * cos(p)), 0f, true)
                val st = if (run) 0.36f else 0.30f; val z = st * cos(p); val lift = maxOf(0f, -sin(p))
                if (stairs) return Triple(v(0.11f * s, 0.16f + 0.17f * (1f + cos(p)), 0.08f + 0.20f * sin(p) * 0.5f + 0.06f * cos(p)), 0f, true)
                val h = when { high -> 0.52f; run -> 0.30f; else -> 0.10f }
                val toe = if (sin(p) >= 0f) (if (cos(p) < -0.4f) 34f * (-cos(p) - 0.4f) / 0.6f else 0f) else 30f * lift
                val planted = if (sin(p) >= 0f) tiptoe(0.10f * s, z + 0.12f, toe) else v(0.10f * s, ANKLE_Y + 0.04f + h * lift * lift, z * (if (run) 0.9f else 1f) + (if (high) 0.18f * lift else 0f))
                return Triple(planted + v(0f, base, 0f), toe, false)
            }
            val (fl, tl, _) = foot(ph, 1f)
            val (fr, tr, _) = foot(ph + Math.PI.toFloat(), -1f)
            val p = v(0f, (if (elliptical) 1.10f else if (stairs) 1.06f else STAND_Y - (if (run) 0.035f else 0.03f)) + base + 0.014f * cos(2 * ph + 0.6f) * (if (run) -1.6f else -1f), 0f)
            val s = sh(p, pitch)
            val sw = 0.30f * cos(ph) * (if (run) 1f else 0.7f)
            val e = v(0.35f, -0.3f, -1f)
            val hl: V; val hr: V
            when { load ->
                {
                    hl = v(0.30f, s.y - ARM + 0.012f, s.z + 0.03f)
                    hr = hl.mirror()
                }
                elliptical -> {
                    hl = v(0.25f, 1.36f, 0.42f - 0.18f * cos(ph))
                    hr = v(-0.25f, 1.36f, 0.42f + 0.18f * cos(ph))
                }
                stairs -> {
                    hl = v(0.27f, 1.18f, 0.34f)
                    hr = hl.mirror()
                }
                run -> {
                    hl = v(0.21f, s.y - 0.20f - 0.10f * cos(ph) * 1f, s.z + 0.12f - sw * 0.9f)
                    hr = v(-0.21f, s.y - 0.20f + 0.10f * cos(ph), s.z + 0.12f + sw * 0.9f)
                }
                else -> {
                    hl = v(0.25f, s.y - 0.52f, s.z + 0.07f - sw)
                    hr = v(-0.25f, s.y - 0.52f, s.z + 0.07f + sw)
                }
            }
            return Rig(p, pitch, hl, hr, fl, fr, e, e.mirror(), v(0.05f, 0.1f, 1f), v(-0.05f, 0.1f, 1f), toeL = tl, toeR = tr, thumbL = if (elliptical || run) V.UP else v(-0.1f, 0.2f, 1f), thumbR = if (elliptical || run) V.UP else v(0.1f, 0.2f, 1f), nod = -pitch * 0.5f)
        }
        val g = ArrayList<Prop>()
        if (treadmill) g += Gear.raw {
            box(V(0f, 0.105f, 0f), V(0.30f, 0.045f, 0.75f), color = 0x24262C, gloss = 0.15f)
            for (x in listOf(-0.35f, 0.35f)) {
                box(V(x, 0.11f, 0f), V(0.05f, 0.055f, 0.78f), color = FRAME, gloss = 0.5f)
                beam(V(x, 0.1f, 0.66f), V(x, 1.22f, 0.78f), 0.028f)
                beam(V(x, 1.05f, 0.76f), V(x, 1.02f, 0.40f), 0.018f)
            }
            box(V(0f, 1.25f, 0.78f), V(0.36f, 0.11f, 0.03f), Rot.pitch(-25f), 0.02f, IRON, 0.5f)
            box(V(0f, 1.265f, 0.747f), V(0.17f, 0.06f, 0.006f), Rot.pitch(-25f), 0.004f, ACCENT, 0.3f)
        }
        if (stairs) g += { b ->
            for (a in listOf(b.ankleL, b.ankleR)) box(V(a.x, a.y - 0.115f, a.z + 0.06f), V(0.085f, 0.02f, 0.17f), color = FRAME, gloss = 0.5f)
            for (x in listOf(-0.27f, 0.27f)) {
                beam(V(x, 0.03f, 0.5f), V(x, 1.18f, 0.5f))
                beam(V(x, 1.18f, 0.5f), V(x, 1.16f, 0.1f), 0.018f)
            }
            box(V(0f, 0.018f, 0.3f), V(0.33f, 0.018f, 0.45f), color = FRAME, gloss = 0.5f)
            box(V(0f, 1.35f, 0.55f), V(0.2f, 0.13f, 0.03f), Rot.pitch(-20f), 0.02f, IRON, 0.5f)
        }
        if (elliptical) g += { b ->
            for ((a, h, x) in listOf(Triple(b.ankleL, b.handL, 1f), Triple(b.ankleR, b.handR, -1f))) {
                box(V(a.x, a.y - 0.11f, a.z + 0.06f), V(0.08f, 0.018f, 0.18f), color = FRAME, gloss = 0.5f)
                beam(V(a.x, a.y - 0.14f, a.z + 0.05f), V(a.x, 0.20f, 0.62f), 0.018f)
                rod(V(0.25f * x, 0.20f, 0.62f), h + V(0f, 0.10f, 0f), 0.018f, RUBBER, 0.2f)
            }
            disc(V(0f, 0.30f, -0.45f), V.SIDE, 0.25f, 0.05f)
            disc(V(0f, 0.30f, -0.45f), V.SIDE, 0.10f, 0.055f, ACCENT, 0.4f)
            box(V(0f, 0.03f, 0.05f), V(0.06f, 0.03f, 0.75f), color = FRAME, gloss = 0.5f)
            beam(V(0f, 0.05f, 0.62f), V(0f, 1.3f, 0.72f), 0.03f)
            box(V(0f, 1.36f, 0.72f), V(0.16f, 0.10f, 0.03f), Rot.pitch(-20f), 0.02f, IRON, 0.5f)
        }
        if (load) g += Gear.dumbbells(1.2f)
        return Demo("andar-$run-$treadmill-$high-$stairs-$elliptical-$load", (0 until 8).map { key(it) }, if (load) setOf(FOREARM, TRAPS) else setOf(QUADS, CALVES), if (load) setOf(QUADS, GLUTES, ABS) else setOf(GLUTES, HAMSTRINGS), g, if (run) 760 else if (elliptical || stairs) 1700 else 1250, loop = true, yaw = 58f)
    }

    fun bike(air: Boolean = false): Demo {
        val p = v(0f, 1.02f, -0.12f); val pitch = if (air) 14f else 34f; val c = v(0f, 0.36f, 0.12f); val r0 = 0.165f
        val keys = (0 until 8).map { i -> val a = i * Math.PI.toFloat() / 4; val l = c + v(0.12f, r0 * cos(a) + 0.09f, r0 * sin(a) - 0.09f); val r = c + v(-0.12f, -r0 * cos(a) + 0.09f, -r0 * sin(a) - 0.09f); val h = if (air) v(0.25f, 1.32f, 0.36f + 0.12f * sin(a)) else v(0.2f, 1.14f, 0.60f)
            sym(p, pitch, h, l, v(0.5f, -1f, -0.4f), v(0.12f, 0.4f, 1f), footDir = v(0f, -0.12f - 0.12f * sin(a), 1f), nod = -pitch * 0.5f, thumb = if (air) V.UP else v(-0.6f, 0.6f, 0.3f)).copy(footR = r, footDirR = v(0f, -0.12f + 0.12f * sin(a), 1f), handR = if (air) v(-0.25f, 1.32f, 0.36f - 0.12f * sin(a)) else h.mirror()) }
        return Demo("bicicleta-$air", keys, setOf(QUADS), setOf(GLUTES, HAMSTRINGS, CALVES), listOf({ b ->
            val sd = p + V(0f, -0.13f, -0.02f)
            box(sd, V(0.085f, 0.03f, 0.13f))
            beam(sd, V(0f, 0.42f, -0.22f), 0.022f)
            beam(V(0f, 0.42f, -0.22f), c, 0.03f)
            beam(c, V(0f, 0.34f, 0.62f), 0.03f)
            beam(V(0f, 0.42f, -0.22f), V(0f, 0.05f, -0.42f), 0.025f)
            beam(V(0f, 0.34f, 0.62f), V(0f, 0.05f, 0.80f), 0.025f)
            for (z in listOf(-0.42f, 0.80f)) box(V(0f, 0.025f, z), V(0.26f, 0.025f, 0.035f), color = FRAME, gloss = 0.5f)
            disc(V(0f, 0.36f, 0.62f), V.SIDE, 0.25f, 0.022f, IRON, 0.7f)
            disc(V(0f, 0.36f, 0.62f), V.SIDE, 0.19f, 0.025f, 0x24262C)
            disc(V(0f, 0.36f, 0.62f), V.SIDE, 0.05f, 0.04f, ACCENT, 0.4f)
            disc(c, V.SIDE, 0.10f, 0.02f, STEEL, 0.9f)
            for ((a, x) in listOf(b.toeL to 0.12f, b.toeR to -0.12f)) {
                val pd = V(x, a.y - 0.045f, a.z - 0.02f)
                beam(V(x * 0.45f, c.y, c.z), V(x * 0.45f, pd.y, pd.z), 0.014f)
                box(pd, V(0.05f, 0.012f, 0.045f), color = IRON, gloss = 0.4f)
            }
            beam(V(0f, 0.36f, 0.56f), V(0f, 1.10f, 0.52f), 0.025f)
            if (air) for ((h, x) in listOf(b.handL to 1f, b.handR to -1f)) beam(h, V(0.17f * x, 0.36f, 0.62f), 0.015f) else {
                rod(V(-0.24f, 1.12f, 0.53f), V(0.24f, 1.12f, 0.53f), 0.016f, RUBBER, 0.2f)
                for (x in listOf(-0.2f, 0.2f)) rod(V(x, 1.12f, 0.53f), V(x, 1.15f, 0.68f), 0.016f, RUBBER, 0.2f)
            }
            box(V(0f, 1.24f, 0.60f), V(0.10f, 0.065f, 0.015f), Rot.pitch(-25f), 0.01f, IRON, 0.5f)
        }), 1150, loop = true, yaw = 62f)
    }

    fun rower(): Demo {
        val f = v(0.10f, 0.24f, 0.62f); val fd = v(0f, 0.75f, 0.65f)
        fun r(z: Float, pitch: Float, h: V) = sym(v(0f, 0.44f, z), pitch, h, f, v(0.35f, -0.1f, -1f), v(0.15f, 1f, 0.2f), footDir = fd, nod = 0f)
        val a = r(0.22f, 24f, V.ZERO).let {
            val s = sh(it.pelvis, 24f)
            r(0.22f, 24f, v(0.18f, 0.72f, s.z + 0.56f))
        }
        val b = sh(v(0f, 0.44f, -0.16f), 4f).let { r(-0.16f, 4f, v(0.18f, 0.72f, it.z + 0.50f)) }
        val c = sh(v(0f, 0.44f, -0.20f), -22f).let { r(-0.20f, -22f, v(0.2f, it.y - 0.24f, it.z + 0.18f)) }
        return Demo("remo", listOf(a, b, c), setOf(LATS, QUADS), setOf(TRAPS, BICEPS, GLUTES, HAMSTRINGS), listOf(Gear.shortBar(0.26f), { q ->
            box(V(0f, 0.285f, q.pelvis.z), V(0.15f, 0.03f, 0.13f))
            beam(V(0f, 0.21f, -0.55f), V(0f, 0.21f, 1.0f), 0.03f)
            for (z in listOf(-0.5f, 0.95f)) {
                beam(V(0f, 0.03f, z), V(0f, 0.21f, z))
                box(V(0f, 0.02f, z), V(0.22f, 0.02f, 0.03f), color = FRAME, gloss = 0.5f)
            }
            disc(V(0f, 0.42f, 1.08f), V.SIDE, 0.27f, 0.07f)
            disc(V(0f, 0.42f, 1.08f), V.SIDE, 0.09f, 0.075f, ACCENT, 0.4f)
            rod((q.handL + q.handR) * 0.5f, V(0f, 0.60f, 0.92f), 0.005f, 0xAEB4BE)
        }, Gear.footPlate(v(0.2f, 0.13f, 0f))), 2600, yaw = 66f)
    }

    fun jumpRope(): Demo {
        fun r(u: Float): Rig {
            val p = v(0f, STAND_Y + 0.02f + u, 0f)
            val s = sh(p, 2f)
            return sym(p, 2f, v(0.40f, s.y - 0.40f, s.z + 0.10f), tiptoe(0.09f, 0.12f, 24f) + v(0f, u, 0f), v(0.3f, -0.5f, -1f), toe = 24f, thumb = v(1f, -0.1f, 0.3f), nod = 0f, footDir = V.FWD)
        }
        val rope: Prop = { b ->
            val phase = ((b.pelvis.y - STAND_Y - 0.02f) / 0.09f).coerceIn(0f, 1f)
            val low = lerp(0.35f, 0.03f, phase)
            val z = lerp(0.55f, 0.05f, phase)
            val pts = (0..10).map { i ->
                val t = i / 10f
                val k = sin(t * Math.PI.toFloat())
                V(lerp(b.handL.x + 0.05f, b.handR.x - 0.05f, t), lerp(b.handL.y, low, k), lerp(b.handL.z, z, k))
            }
            for (i in 0 until 10) rod(pts[i], pts[i + 1], 0.006f, ACCENT, 0.1f)
        }
        return Demo("corda", listOf(r(0f), r(0.09f)), setOf(CALVES), setOf(QUADS, DELT_SIDE), listOf(Gear.grips(), rope), 620, yaw = 30f)
    }

    fun jumpingJack(): Demo {
        val s = sh(STAND, 0f)
        return Demo("polichinelo", listOf(sym(STAND, 0f, v(0.28f, s.y - 0.58f, 0.04f), v(0.08f, ANKLE_Y, 0f), v(1f, 0f, -0.3f), footDir = V.FWD, thumb = V.FWD), sym(v(0f, STAND_Y + 0.02f, 0f), 0f, v(0.62f, s.y + 0.20f, 0.03f), v(0.27f, 0.17f, 0f), v(0.4f, -0.4f, -1f), footDir = v(0.1f, -0.4f, 1f), thumb = v(0f, 0.3f, 1f)), sym(v(0f, 0.87f, 0f), 0f, v(0.17f, s.y + 0.54f, 0.03f), v(0.40f, ANKLE_Y, 0f), v(1f, 0f, -0.2f), footDir = v(0.2f, 0f, 1f), thumb = v(0.3f, 0f, -1f))), setOf(DELT_SIDE, CALVES), setOf(QUADS, ABDUCTORS), emptyList(), 1200, yaw = 15f)
    }

    fun boxJump(): Demo {
        val s = squat(Eq.NONE, Load.NONE, depth = 0.62f).keys
        val z = 0.62f; val h = 0.45f
        val down = s[2].copy(handL = v(0.3f, 0.75f, -0.42f), handR = v(-0.3f, 0.75f, -0.42f), elbowL = v(0.4f, 0f, -1f), elbowR = v(-0.4f, 0f, -1f), thumbL = V.FWD, thumbR = V.FWD)
        val air = sym(v(0f, 1.22f, 0.34f), 18f, v(0.2f, 1.62f, 0.85f), v(0.18f, 0.72f, 0.46f), v(1f, -0.4f, 0f), v(0.3f, 0.2f, 1f), thumb = V.UP)
        val land = s[1].let { q ->
            val o = v(0f, h - 0.012f, z)
            q.copy(pelvis = q.pelvis + o, handL = q.handL + o, handR = q.handR + o, footL = q.footL + o, footR = q.footR + o)
        }
        return Demo("salto-caixa", listOf(s[0], down, air, land), setOf(QUADS, GLUTES), setOf(CALVES, HAMSTRINGS), listOf(Gear.step(h, z + 0.05f, 0.25f, 0.36f)), 3200, yaw = 62f)
    }

    fun burpee(): Demo {
        val pu = pushUp().keys[0]; val stand = squat(Eq.NONE, Load.NONE).keys[0]
        val o = v(0f, 0f, 0.30f)
        val plank = pu.copy(pelvis = pu.pelvis + o, handL = pu.handL + o, handR = pu.handR + o, footL = pu.footL + o, footR = pu.footR + o, footDirL = V.FWD, footDirR = V.FWD)
        val hz = plank.handL.z
        val crouch = sym(v(0f, 0.42f, hz - 0.56f), 66f, v(0.25f, 0f, hz), tiptoe(0.17f, hz - 0.18f, 30f), v(0.5f, 0f, -1f), v(0.5f, 0f, 1f), toe = 30f, footDir = V.FWD, palm = V.DOWN, thumb = v(-1f, 0f, 0.05f), nod = -20f)
        fun at(r: Rig, d: V, oo: Boolean) = r.copy(pelvis = r.pelvis + d, handL = r.handL + d, handR = r.handR + d, footL = r.footL + d, footR = r.footR + d, palmL = if (oo) V.ZERO else r.palmL)
        val st = at(stand, v(0f, 0f, hz - 0.28f), false).copy(palmL = v(-1f, 0f, 0f), palmR = v(1f, 0f, 0f), thumbL = V.FWD, thumbR = V.FWD)
        val s = sh(st.pelvis, 0f)
        val jump = at(st, v(0f, 0.20f, 0f), false).copy(handL = v(0.2f, s.y + 0.20f + ARM, s.z), handR = v(-0.2f, s.y + 0.20f + ARM, s.z), footDirL = v(0f, -0.35f, 0.9f), footDirR = v(0f, -0.35f, 0.9f), elbowL = v(1f, 0f, 0f), elbowR = v(-1f, 0f, 0f), palmL = V.FWD, palmR = V.FWD, thumbL = v(-1f, 0f, 0f), thumbR = v(1f, 0f, 0f))
        return Demo("burpee", listOf(plank, crouch, st, jump), setOf(QUADS, Muscle.CHEST), setOf(DELT_FRONT, TRICEPS, ABS, GLUTES), emptyList(), 3600, yaw = 62f)
    }

    fun swing(): Demo {
        val f = v(0.24f, ANKLE_Y, 0f); val s1 = sh(v(0f, STAND_Y - 0.02f, 0f), -2f)
        val back = sym(v(0f, 0.82f, -0.28f), 62f, v(0.05f, 0.62f, -0.14f), f, v(0.6f, 0f, -1f), v(0.3f, 0f, 1f))
        val top = sym(v(0f, STAND_Y - 0.02f, 0f), -2f, v(0.05f, s1.y - 0.04f, s1.z + 0.57f), f, v(1f, -0.3f, 0f))
        val mid = sym(v(0f, 0.90f, -0.10f), 22f, v(0.05f, 0.74f, 0.32f), f, v(0.8f, 0f, -1f))
        return Demo("balanco", listOf(back, mid, top), setOf(GLUTES, HAMSTRINGS), setOf(LOWER_BACK, DELT_FRONT, ABS), listOf(Gear.kettlebell { b -> (b.handL + b.handR) * 0.5f - (b.shL + b.shR) * 0.5f }), 2200, yaw = 65f)
    }

    /** Levantamento olímpico: do chão até os ombros ([over] = até acima da cabeça). */
    fun clean(eq0: Eq, over: Boolean, hang: Boolean, snatch: Boolean = false): Demo {
        val eq = eq0.oneOf(Eq.BARBELL, Eq.DUMBBELL, Eq.KETTLEBELL); val x = if (snatch && eq == Eq.BARBELL) 0.46f else 0.27f
        val d = deadlift(Eq.BARBELL).keys; fun h(r: Rig) = r.copy(handL = r.handL.let { V(x, it.y, it.z) }, handR = r.handR.let { V(-x, it.y, it.z) })
        val s = sh(STAND, -3f); val e = v(1f, 0.55f, -0.1f)
        val pull = sym(v(0f, STAND_Y, 0f), -3f, v(x, s.y - (if (snatch) 0.10f else 0.22f), s.z + 0.20f), tiptoe(0.14f, 0.14f, 20f), e, toe = 20f, footDir = V.FWD)
        val rack = sym(v(0f, 0.80f, -0.08f), 8f, V.ZERO, v(0.18f, ANKLE_Y, 0.02f), v(0.25f, -0.35f, 1f), v(0.4f, 0f, 1f)).let { r ->
            val q = sh(r.pelvis, 8f) + torsoUp(8f) * 0.03f + torsoFwd(8f) * 0.135f
            r.copy(handL = V(0.25f, q.y, q.z), handR = V(-0.25f, q.y, q.z))
        }
        val top = sym(STAND, -2f, v(x, s.y + (if (x > 0.4f) 0.585f else 0.625f), s.z), v(0.17f, ANKLE_Y, 0.02f), v(1f, -0.3f, 0.2f))
        val start = if (hang) listOf(h(d[1])) else listOf(h(d[0]), h(d[1]))
        return Demo("olimpico-$eq-$over-$hang-$snatch", start + pull + (if (snatch) listOf(top) else if (over) listOf(rack, top) else listOf(rack)), setOf(GLUTES, QUADS, TRAPS), setOf(HAMSTRINGS, LOWER_BACK, DELT_FRONT, CALVES), held(eq), 3600, yaw = 45f)
    }

    fun ballSlam(wall: Boolean): Demo {
        val k = squat(Eq.NONE, Load.GOBLET).keys; val s = sh(STAND, 0f)
        val up = sym(STAND, -4f, v(0.11f, s.y + 0.52f, s.z + 0.06f), v(0.2f, ANKLE_Y, 0.02f), v(1f, 0f, 0.5f), thumb = v(-0.3f, 0f, -1f))
        val low = sym(v(0f, 0.66f, -0.26f), 52f, v(0.11f, 0.36f, 0.30f), v(0.2f, ANKLE_Y, 0.02f), v(1f, 0f, -0.5f), thumb = V.FWD)
        val keys = if (wall) k.reversed().map { it.copy(handL = it.handL + v(0.06f, 0f, 0.03f), handR = it.handR + v(-0.06f, 0f, 0.03f)) } + sym(STAND, 0f, s + v(0.11f, 0.24f, 0.42f), v(0.2f, ANKLE_Y, 0.02f), v(1f, -0.4f, 0.3f), thumb = V.UP) + up else listOf(up, sym(v(0f, 0.84f, -0.10f), 22f, sh(v(0f, 0.84f, -0.10f), 22f) + v(0.11f, 0.10f, 0.50f), v(0.2f, ANKLE_Y, 0.02f), v(1f, 0f, 0.1f), thumb = V.UP), low)
        return Demo("bola-$wall", keys, if (wall) setOf(QUADS, DELT_FRONT) else setOf(ABS, LATS), setOf(GLUTES, TRICEPS), listOf({ b -> inHand(3) { ball((b.handL + b.handR) * 0.5f, 0.115f, IRON, 0.15f) } }), 2400, yaw = 50f)
    }

    fun battleRopes(): Demo {
        val p = v(0f, 0.76f, -0.14f)
        fun r(a: Float): Rig {
            val s = sh(p, 24f)
            return sym(p, 24f, V.ZERO, v(0.22f, ANKLE_Y, 0f), v(0.6f, -0.5f, -0.8f), v(0.35f, 0f, 1f)).copy(handL = v(0.22f, s.y - 0.26f + a, s.z + 0.40f), handR = v(-0.22f, s.y - 0.26f - a, s.z + 0.40f), thumbL = v(-0.2f, 0.3f, -1f), thumbR = v(0.2f, 0.3f, -1f))
        }
        return Demo("corda-naval", listOf(r(0.17f), r(-0.17f)), setOf(DELT_FRONT, DELT_SIDE), setOf(ABS, FOREARM, QUADS), listOf({ b -> for ((h, x) in listOf(b.handL to 0.22f, b.handR to -0.22f)) {
            var q = h
            for (i in 1..12) {
                val t = i / 12f
                val n = V(x * (1 - 0.4f * t), 0.025f + (h.y - 0.02f) * (1 - t) * (1 - t) * (0.6f + 0.4f * cos(t * 9f + h.y * 6f)), h.z + 1.1f * t)
                rod(q, n, 0.018f, 0x3A3F4A, 0.05f)
                q = n
            }
        } }), 760, yaw = 50f)
    }

    fun sled(): Demo {
        fun key(i: Int): Rig {
            val a = i / 4f * 2 * Math.PI.toFloat()
            val p = v(0f, 0.80f, -0.42f)
            fun f(q: Float, s: Float): Pair<V, Float> = if (sin(q) >= 0) tiptoe(0.11f * s, -0.72f + 0.32f * cos(q), 38f) to 38f else v(0.11f * s, 0.24f, -0.72f + 0.32f * cos(q)) to 20f
            val (l, tl) = f(a, 1f)
            val (r, tr) = f(a + Math.PI.toFloat(), -1f)
            return sym(p, 52f, v(0.22f, 0.95f, 0.42f), l, v(0.6f, -0.6f, -0.3f), v(0.05f, -0.2f, 1f), thumb = V.UP, footDir = V.FWD).copy(footR = r, toeL = tl, toeR = tr)
        }
        return Demo("treno", (0 until 4).map { key(it) }, setOf(QUADS, GLUTES), setOf(CALVES, HAMSTRINGS), listOf(Gear.raw {
            for (x in listOf(-0.22f, 0.22f)) {
                rod(V(x, 0.08f, 0.44f), V(x, 1.10f, 0.42f), 0.02f)
                beam(V(x, 0.05f, 0.30f), V(x, 0.05f, 1.15f), 0.03f)
            }
            beam(V(-0.22f, 0.08f, 0.75f), V(0.22f, 0.08f, 0.75f))
            rod(V(0f, 0.08f, 0.75f), V(0f, 0.45f, 0.75f), 0.022f)
            for (i in 0..2) disc(V(0f, 0.14f + i * 0.048f, 0.75f), V.UP, 0.21f, 0.022f)
        }), 1300, loop = true, yaw = 62f)
    }

    /** Sem demonstração própria: o boneco parado, respirando, com os músculos do grupo destacados. */
    fun idle(group: String): Demo {
        val main = when (group) {
            "Peito" -> CHEST
            "Costas" -> setOf(LATS, TRAPS)
            "Ombros" -> setOf(DELT_FRONT, DELT_SIDE, DELT_REAR)
            "Bíceps" -> setOf(BICEPS)
            "Tríceps" -> setOf(TRICEPS)
            "Pernas" -> setOf(QUADS, HAMSTRINGS, GLUTES, CALVES)
            "Abdômen" -> setOf(ABS, OBLIQUES)
            else -> emptySet()
        }
        val s = sh(STAND, 0f)
        fun r(u: Float) = sym(STAND, -1f * u, v(0.30f, s.y - 0.57f + 0.006f * u, 0.06f), FEET, v(0.7f, 0f, -1f), curl = -1.5f * u, thumb = v(-0.4f, 0f, 1f))
        return Demo("parado-$group", listOf(r(0f), r(1f)), main, periodMs = 4200, yaw = if (group == "Costas" || group == "Tríceps") 150f else 32f)
    }
}
