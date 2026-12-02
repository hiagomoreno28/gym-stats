package com.hiago.forja.ui.demo

import com.hiago.forja.data.MuscleGuess
import kotlin.math.cos
import kotlin.math.sin

/** Equipamentos desenhados junto com o boneco. */
sealed class Prop {
    data class Barbell(val length: Float = 1.5f, val plates: Boolean = true) : Prop()
    data object Dumbbells : Prop()
    data object Grips : Prop()
    /** banco sob as costas (ou sob o peito, se [prone]); [legs] estende o banco até os joelhos; [seat] = assento do banco inclinado */
    data class Bench(val prone: Boolean = false, val legs: Boolean = false, val seat: Boolean = false) : Prop()
    data class Seat(val back: Boolean = true) : Prop()
    data object BackPad : Prop()
    /** cabo de cada mão até a polia; [split] > 0 usa duas polias afastadas; [center] = um cabo só saindo do meio das mãos */
    data class Cable(val anchor: V, val split: Float = 0f, val center: Boolean = false) : Prop()
    data object PullBar : Prop()
    data object DipBars : Prop()
    data object Roller : Prop()
    data object Platform : Prop()
    data object HipBar : Prop()
    data object ShoulderPad : Prop()
    data object PreacherPad : Prop()
    data object Pedals : Prop()
}

/**
 * Demonstração: quadros-chave do movimento (do início até o fim da fase principal).
 * Normal: vai e volta com pausas curtas. [loop]: anda em círculo pelos quadros (caminhada, bicicleta).
 */
class Demo(val keys: List<Rig>, val props: List<Prop> = emptyList(), val periodMs: Int = 2800, val loop: Boolean = false)

private enum class Eq { BARBELL, DUMBBELL, CABLE, MACHINE, NONE }

object DemoLibrary {
    private fun v(x: Float, y: Float, z: Float) = V(x, y, z)
    private val STAND = V(0f, 0.905f, 0f)
    private val FEET = V(0.12f, ANKLE_Y, 0.02f)
    private val SEAT = V(0f, 0.56f, 0f)
    private val SEAT_FEET = V(0.17f, ANKLE_Y, 0.44f)
    private val KNEE_UP = V(0.15f, 1f, 0.6f)

    private fun sh(p: V, pitch: Float, curl: Float = 0f) = shoulderCenter(p, pitch, curl)

    /** Mão pendurada ao lado do corpo (braço solto), [dz] para a frente. */
    private fun hang(p: V, pitch: Float, x: Float = 0.21f, dz: Float = 0.03f): V {
        val s = sh(p, pitch)
        return V(x, s.y - 0.52f, s.z + dz)
    }

    private fun weightProps(eq: Eq, barLen: Float = 1.5f): List<Prop> = when (eq) {
        Eq.BARBELL -> listOf(Prop.Barbell(barLen))
        Eq.DUMBBELL -> listOf(Prop.Dumbbells)
        Eq.MACHINE, Eq.CABLE -> listOf(Prop.Grips)
        Eq.NONE -> emptyList()
    }

    // ---------------- Peito ----------------
    private fun benchPress(eq: Eq, pitch: Float, narrow: Boolean): Demo {
        val flat = pitch <= -80f
        val p = if (flat) v(0f, 0.58f, 0.1f) else v(0f, 0.56f, 0.12f)
        val s = sh(p, pitch)
        val fwd = torsoFwd(pitch)
        val up = torsoUp(pitch)
        val db = eq == Eq.DUMBBELL
        val x = when { narrow -> 0.16f; db -> 0.3f; else -> 0.28f }
        val chest = s + fwd * 0.14f - up * 0.07f
        val bottom = V(x, chest.y, chest.z)
        val top = V(if (db) 0.19f else x, s.y + 0.5f, s.z + 0.02f)
        val elbow = if (narrow) v(0.35f, -0.7f, 0.7f) else v(1f, -0.6f, 0.35f)
        val foot = if (flat) v(0.28f, ANKLE_Y, 0.62f) else v(0.26f, ANKLE_Y, 0.62f)
        val k = KNEE_UP
        return Demo(
            listOf(
                sym(p, pitch, top, foot, elbow, k),
                sym(p, pitch, lerp(top, bottom, 0.55f) + v(0f, 0f, 0.03f), foot, elbow, k),
                sym(p, pitch, bottom, foot, elbow, k),
            ),
            listOf(Prop.Bench(seat = !flat)) + weightProps(eq),
            periodMs = 3000,
        )
    }

    private fun seatedChestPress(): Demo {
        val pitch = -10f
        val s = sh(SEAT, pitch)
        val back = v(0.3f, s.y - 0.06f, s.z + 0.08f)
        val front = v(0.2f, s.y - 0.04f, s.z + 0.52f)
        val elbow = v(1f, -0.5f, -0.4f)
        return Demo(
            listOf(sym(SEAT, pitch, back, SEAT_FEET, elbow), sym(SEAT, pitch, front, SEAT_FEET, elbow)),
            listOf(Prop.Seat(), Prop.Grips),
        )
    }

    private fun benchFly(): Demo {
        val p = v(0f, 0.58f, 0.1f)
        val s = sh(p, -90f)
        val e = v(1f, -0.5f, 0f)
        val f = v(0.28f, ANKLE_Y, 0.62f)
        return Demo(
            listOf(
                sym(p, -90f, v(0.12f, s.y + 0.5f, s.z), f, e, KNEE_UP),
                sym(p, -90f, v(0.42f, s.y + 0.38f, s.z), f, e, KNEE_UP),
                sym(p, -90f, v(0.62f, s.y + 0.04f, s.z), f, e, KNEE_UP),
            ),
            listOf(Prop.Bench(), Prop.Dumbbells),
            periodMs = 3200,
        )
    }

    private fun pecDeck(): Demo {
        val pitch = -8f
        val s = sh(SEAT, pitch)
        val e = v(0.3f, -1f, -0.3f)
        return Demo(
            listOf(
                sym(SEAT, pitch, v(0.6f, s.y + 0.02f, s.z + 0.12f), SEAT_FEET, e),
                sym(SEAT, pitch, v(0.42f, s.y + 0.02f, s.z + 0.38f), SEAT_FEET, e),
                sym(SEAT, pitch, v(0.1f, s.y + 0.02f, s.z + 0.44f), SEAT_FEET, e),
            ),
            listOf(Prop.Seat(), Prop.Grips),
        )
    }

    private fun crossover(): Demo {
        val p = v(0f, 0.89f, -0.03f)
        val pitch = 15f
        val s = sh(p, pitch)
        val e = v(0.3f, -1f, -0.3f)
        return Demo(
            listOf(
                sym(p, pitch, v(0.66f, s.y + 0.1f, s.z - 0.02f), FEET, e),
                sym(p, pitch, v(0.5f, s.y - 0.12f, s.z + 0.26f), FEET, e),
                sym(p, pitch, v(0.08f, s.y - 0.36f, s.z + 0.38f), FEET, e),
            ),
            listOf(Prop.Cable(v(0f, 2.0f, -0.1f), split = 0.95f), Prop.Grips),
            periodMs = 3000,
        )
    }

    /** Corpo reto apoiado nos pés: dado o ombro na altura [sy], acha quadril e inclinação. */
    private fun plankBody(ankle: V, sy: Float): Pair<V, Float> {
        val len = SPINE - 0.04f + THIGH + SHIN - 0.02f
        val c = ((sy - ankle.y) / len).coerceIn(0f, 1f)
        val pitch = Math.toDegrees(kotlin.math.acos(c.toDouble())).toFloat()
        val up = torsoUp(pitch)
        val pelvis = V(0f, ankle.y, ankle.z) + up * (THIGH + SHIN - 0.02f)
        return pelvis to pitch
    }

    private fun pushUp(): Demo {
        val ankle = v(0.1f, 0.12f, -0.8f)
        val (pTop, aTop) = plankBody(ankle, 0.58f)
        val (pBot, aBot) = plankBody(ankle, 0.22f)
        val sTop = sh(pTop, aTop)
        val hand = v(0.25f, 0.05f, sTop.z + 0.02f)
        val e = v(0.7f, 1f, -0.6f)
        return Demo(
            listOf(
                sym(pTop, aTop, hand, ankle, e, V.DOWN, toe = 85f),
                sym(pBot, aBot, hand, ankle, e, V.DOWN, toe = 85f),
            ),
            periodMs = 2400,
        )
    }

    private fun dips(): Demo {
        val hand = v(0.26f, 1.25f, 0f)
        fun key(sy: Float, sz: Float, pitch: Float): Rig {
            val up = torsoUp(pitch)
            val s = v(0f, sy, sz)
            val p = s - up * (SPINE - 0.04f)
            return sym(p, pitch, hand, v(0.1f, p.y - 0.55f, p.z - 0.4f), v(0.2f, 0f, -1f), V.FWD)
        }
        return Demo(listOf(key(1.76f, 0.0f, 8f), key(1.4f, -0.06f, 22f)), listOf(Prop.DipBars))
    }

    // ---------------- Costas ----------------
    private fun pullUp(): Demo {
        val hand = v(0.34f, 2.15f, 0f)
        fun key(sy: Float, sz: Float, pitch: Float): Rig {
            val p = v(0f, sy, sz) - torsoUp(pitch) * (SPINE - 0.04f)
            return sym(p, pitch, hand, v(0.09f, p.y - 0.72f, p.z - 0.25f), v(1f, -1f, -0.2f), V.FWD)
        }
        return Demo(listOf(key(1.64f, 0f, 0f), key(1.98f, -0.08f, -12f)), listOf(Prop.PullBar), periodMs = 3000)
    }

    private fun pulldown(narrow: Boolean): Demo {
        val pitch = -14f
        val s = sh(SEAT, pitch)
        val x = if (narrow) 0.1f else 0.36f
        val e = if (narrow) v(0.3f, -1f, 0.3f) else v(1f, -1f, -0.4f)
        return Demo(
            listOf(
                sym(SEAT, pitch, v(x, s.y + 0.5f, s.z + 0.1f), SEAT_FEET, e),
                sym(SEAT, pitch, v(x - 0.04f, s.y + 0.02f, s.z + 0.2f), SEAT_FEET, e),
            ),
            listOf(
                Prop.Seat(back = false),
                Prop.Cable(v(0f, 2.5f, s.z + 0.12f), center = true),
                if (narrow) Prop.Grips else Prop.Barbell(1.2f, plates = false),
            ),
        )
    }

    private fun straightArmPulldown(): Demo {
        val p = v(0f, 0.88f, -0.06f)
        val pitch = 25f
        val s = sh(p, pitch)
        val e = v(0.5f, 0f, -1f)
        return Demo(
            listOf(
                sym(p, pitch, v(0.2f, s.y + 0.36f, s.z + 0.38f), FEET, e),
                sym(p, pitch, v(0.2f, s.y - 0.02f, s.z + 0.52f), FEET, e),
                sym(p, pitch, v(0.2f, s.y - 0.48f, s.z + 0.16f), FEET, e),
            ),
            listOf(Prop.Cable(v(0f, 2.2f, 0.95f), center = true), Prop.Barbell(0.8f, plates = false)),
        )
    }

    private fun bentRow(eq: Eq): Demo {
        val p = v(0f, 0.84f, -0.12f)
        val pitch = 55f
        val s = sh(p, pitch)
        val up = torsoUp(pitch)
        val fwd = torsoFwd(pitch)
        val belly = p + up * 0.22f + fwd * 0.16f
        val x = if (eq == Eq.DUMBBELL) 0.22f else 0.25f
        val e = v(0.35f, 0.6f, -1f)
        val f = v(0.14f, ANKLE_Y, 0.04f)
        return Demo(
            listOf(sym(p, pitch, v(x, s.y - 0.52f, s.z + 0.03f), f, e), sym(p, pitch, v(x, belly.y, belly.z), f, e)),
            weightProps(if (eq == Eq.NONE || eq == Eq.MACHINE) Eq.BARBELL else eq),
        )
    }

    private fun seatedRow(): Demo {
        val p = v(0f, 0.46f, 0f)
        val f = v(0.15f, 0.3f, 0.74f)
        val k = V(0.15f, 1f, 0.3f)
        val e = v(0.3f, 0f, -1f)
        val s1 = sh(p, 22f)
        val belly = p + torsoUp(-6f) * 0.24f + torsoFwd(-6f) * 0.16f
        return Demo(
            listOf(
                sym(p, 22f, v(0.12f, s1.y - 0.08f, s1.z + 0.5f), f, e, k),
                sym(p, -6f, v(0.14f, belly.y, belly.z), f, e, k),
            ),
            listOf(Prop.Seat(back = false), Prop.Platform, Prop.Cable(v(0f, 0.4f, 1.2f), center = true), Prop.Grips),
            periodMs = 3000,
        )
    }

    private fun hinge(p: V, pitch: Float, handY: Float, handZ: Float, f: V, x: Float = 0.24f): Rig =
        sym(p, pitch, v(x, handY, handZ), f, v(0.4f, -0.2f, -1f), v(0.2f, 0f, 1f))

    private fun deadlift(eq: Eq): Demo {
        val f = v(0.13f, ANKLE_Y, -0.03f)
        return Demo(
            listOf(
                hinge(v(0f, 0.56f, -0.28f), 64f, 0.24f, 0.05f, f),
                hinge(v(0f, 0.72f, -0.2f), 42f, 0.56f, 0.06f, f),
                hinge(v(0f, 0.9f, -0.01f), -2f, 0.88f, 0.07f, f),
            ),
            weightProps(if (eq == Eq.NONE || eq == Eq.MACHINE) Eq.BARBELL else eq),
            periodMs = 3200,
        )
    }

    private fun romanian(eq: Eq): Demo {
        val f = v(0.13f, ANKLE_Y, -0.03f)
        return Demo(
            listOf(
                hinge(v(0f, 0.9f, -0.01f), -2f, 0.88f, 0.07f, f),
                hinge(v(0f, 0.87f, -0.12f), 40f, 0.62f, 0.11f, f),
                hinge(v(0f, 0.85f, -0.24f), 74f, 0.43f, 0.1f, f),
            ),
            weightProps(if (eq == Eq.NONE || eq == Eq.MACHINE) Eq.BARBELL else eq),
            periodMs = 3200,
        )
    }

    private fun shrug(eq: Eq): Demo {
        val h = hang(STAND, 0f, 0.23f)
        val e = v(0.5f, 0f, -1f)
        return Demo(
            listOf(sym(STAND, 0f, h, FEET, e), sym(STAND, 0f, h, FEET, e, shrug = 0.08f)),
            weightProps(if (eq == Eq.NONE) Eq.DUMBBELL else eq),
            periodMs = 2000,
        )
    }

    // ---------------- Pernas ----------------
    private fun squat(eq: Eq, machine: Boolean): Demo {
        val f = v(0.17f, ANKLE_Y, 0.03f)
        val k = v(0.45f, 0f, 1f)
        val db = eq == Eq.DUMBBELL && !machine
        fun key(p: V, pitch: Float): Rig {
            val s = sh(p, pitch)
            val up = torsoUp(pitch)
            val fwd = torsoFwd(pitch)
            return if (db) sym(p, pitch, v(0.24f, s.y - 0.52f, s.z + 0.05f), f, v(0.4f, 0f, -1f), k)
            else {
                val bar = s + up * 0.05f - fwd * 0.09f
                sym(p, pitch, v(0.42f, bar.y, bar.z), f, v(0.3f, -1f, -0.6f), k)
            }
        }
        val lean = if (machine) 0.6f else 1f
        return Demo(
            listOf(
                key(v(0f, 0.9f, 0f), 4f),
                key(v(0f, 0.68f, -0.1f), 4f + 24f * lean),
                key(v(0f, 0.47f, -0.17f), 4f + 36f * lean),
            ),
            when {
                machine -> listOf(Prop.BackPad)
                db -> listOf(Prop.Dumbbells)
                else -> listOf(Prop.Barbell())
            },
            periodMs = 3000,
        )
    }

    private fun legPress(): Demo {
        val p = v(0f, 0.45f, 0f)
        val pitch = -50f
        val dir = v(0f, 0.6f, 0.8f)
        val fdir = v(0f, 0.8f, -0.6f)
        val k = v(0.35f, 1f, -0.2f)
        val hand = v(0.32f, 0.42f, 0.12f)
        fun key(reach: Float) = sym(p, pitch, hand, v(0.17f, 0f, 0f) + p + dir * reach, v(0.3f, -1f, 0f), k, fdir)
        return Demo(listOf(key(0.82f), key(0.42f)), listOf(Prop.Bench(seat = true), Prop.Platform), periodMs = 3000)
    }

    private fun lunge(eq: Eq): Demo {
        fun key(p: V, back: V, toe: Float): Rig {
            val s = sh(p, 4f)
            val hand = v(0.23f, s.y - 0.52f, s.z + 0.03f)
            return Rig(
                p, 4f, hand, hand.mirror(),
                v(0.12f, ANKLE_Y, 0.32f), back,
                v(0.5f, 0f, -1f), v(-0.5f, 0f, -1f),
                v(0.1f, 0f, 1f), v(0f, -1f, 0.4f),
                toeR = toe,
            )
        }
        return Demo(
            listOf(
                key(v(0f, 0.86f, -0.02f), v(-0.12f, 0.11f, -0.36f), 30f),
                key(v(0f, 0.5f, -0.03f), v(-0.12f, 0.14f, -0.36f), 62f),
            ),
            weightProps(if (eq == Eq.BARBELL) Eq.DUMBBELL else eq),
            periodMs = 3000,
        )
    }

    private val machineSeat = v(0f, 0.6f, 0f)
    private val sideHands = v(0.28f, 0.52f, 0.06f)

    private fun legExtension(): Demo {
        val k = v(0.1f, 1f, 0.2f)
        val e = v(0.3f, -0.2f, -1f)
        return Demo(
            listOf(
                sym(machineSeat, -8f, sideHands, v(0.13f, 0.2f, 0.47f), e, k),
                sym(machineSeat, -8f, sideHands, v(0.13f, 0.66f, 0.84f), e, k),
            ),
            listOf(Prop.Seat(), Prop.Roller),
        )
    }

    private fun seatedLegCurl(): Demo {
        val k = v(0.1f, 1f, 0.2f)
        val e = v(0.3f, -0.2f, -1f)
        return Demo(
            listOf(
                sym(machineSeat, -10f, sideHands, v(0.13f, 0.64f, 0.84f), e, k),
                sym(machineSeat, -10f, sideHands, v(0.13f, 0.24f, 0.36f), e, k),
            ),
            listOf(Prop.Seat(), Prop.Roller),
        )
    }

    private fun lyingLegCurl(): Demo {
        val p = v(0f, 0.62f, 0f)
        val hand = v(0.24f, 0.48f, 0.78f)
        val e = v(0.4f, 0.2f, -1f)
        val k = V.DOWN
        return Demo(
            listOf(
                sym(p, 90f, hand, v(0.11f, 0.62f, -0.84f), e, k, V.DOWN),
                sym(p, 90f, hand, v(0.11f, 0.98f, -0.4f), e, k, V.DOWN),
            ),
            listOf(Prop.Bench(prone = true, legs = true), Prop.Roller),
        )
    }

    private fun standingLegCurl(): Demo {
        val p = v(0f, 0.9f, 0f)
        val hand = v(0.2f, 1.15f, 0.42f)
        fun key(foot: V) = Rig(
            p, 10f, hand, hand.mirror(), v(0.11f, ANKLE_Y, 0.02f), foot,
            v(0.5f, -0.5f, -0.3f), v(-0.5f, -0.5f, -0.3f), v(0.1f, 0f, 1f), v(0f, -0.3f, 1f),
        )
        return Demo(listOf(key(v(-0.11f, 0.1f, 0f)), key(v(-0.11f, 0.58f, -0.32f))), listOf(Prop.Grips))
    }

    private fun calfRaise(eq: Eq): Demo {
        val lift = 0.075f
        val toeAngle = Math.toDegrees(kotlin.math.asin((lift / FOOT).toDouble())).toFloat()
        fun key(up: Float, toe: Float): Rig {
            val p = STAND + v(0f, up, 0f)
            return sym(p, 0f, hang(p, 0f, 0.23f), FEET + v(0f, up, 0f), v(0.5f, 0f, -1f), toe = toe)
        }
        return Demo(
            listOf(key(0f, 0f), key(lift, toeAngle)),
            weightProps(if (eq == Eq.DUMBBELL || eq == Eq.BARBELL) eq else Eq.NONE),
            periodMs = 2000,
        )
    }

    private fun hipThrust(): Demo {
        val s = v(0f, 0.54f, -0.47f)
        val f = v(0.19f, ANKLE_Y, 0.48f)
        fun key(pitch: Float): Rig {
            val p = s - torsoUp(pitch) * (SPINE - 0.04f)
            val bar = p + torsoFwd(pitch) * 0.15f
            return sym(p, pitch, v(0.3f, bar.y, bar.z), f, v(0.6f, -1f, -0.2f), v(0.15f, 1f, 0.3f))
        }
        return Demo(listOf(key(-55f), key(-92f)), listOf(Prop.ShoulderPad, Prop.HipBar))
    }

    private fun abductor(open: Boolean): Demo {
        val e = v(0.3f, -0.2f, -1f)
        val closed = sym(SEAT, -8f, sideHands, v(0.12f, 0.2f, 0.46f), e, v(0.1f, 1f, 0.6f))
        val wide = sym(SEAT, -8f, sideHands, v(0.42f, 0.2f, 0.38f), e, v(1f, 1f, 0.6f))
        return Demo(if (open) listOf(closed, wide) else listOf(wide, closed), listOf(Prop.Seat()))
    }

    // ---------------- Ombros ----------------
    private fun overheadPress(eq: Eq, seated: Boolean): Demo {
        val db = eq == Eq.DUMBBELL
        val p = if (seated) SEAT else STAND
        val f = if (seated) SEAT_FEET else FEET
        val pitch = -4f
        val s = sh(p, pitch)
        val keys = if (db) listOf(
            sym(p, pitch, v(0.38f, s.y + 0.04f, s.z + 0.03f), f, v(1f, -1f, 0f)),
            sym(p, pitch, v(0.16f, s.y + 0.52f, s.z + 0.01f), f, v(1f, -1f, 0f)),
        ) else listOf(
            sym(p, pitch, v(0.25f, s.y + 0.02f, s.z + 0.13f), f, v(0.4f, -1f, 0.5f)),
            sym(p, pitch, v(0.25f, s.y + 0.22f, s.z + 0.15f), f, v(0.6f, -1f, 0.3f)),
            sym(p, pitch, v(0.25f, s.y + 0.52f, s.z + 0.01f), f, v(1f, -1f, 0f)),
        )
        return Demo(
            keys,
            (if (seated) listOf(Prop.Seat()) else emptyList<Prop>()) + weightProps(if (eq == Eq.NONE) Eq.BARBELL else eq),
        )
    }

    private fun lateralRaise(eq: Eq): Demo {
        val s = sh(STAND, 0f)
        val e = v(0.2f, 0.6f, -1f)
        return Demo(
            listOf(
                sym(STAND, 0f, v(0.23f, s.y - 0.51f, 0.07f), FEET, e),
                sym(STAND, 0f, v(0.5f, s.y - 0.3f, 0.08f), FEET, e),
                sym(STAND, 0f, v(0.66f, s.y - 0.02f, 0.06f), FEET, e),
            ),
            if (eq == Eq.CABLE) listOf(Prop.Cable(v(0f, 0.1f, 0.2f), split = 0.3f), Prop.Grips) else weightProps(if (eq == Eq.NONE) Eq.DUMBBELL else eq),
        )
    }

    private fun frontRaise(eq: Eq): Demo {
        val s = sh(STAND, 0f)
        val e = v(1f, -0.4f, 0f)
        return Demo(
            listOf(
                sym(STAND, 0f, v(0.2f, s.y - 0.51f, 0.1f), FEET, e),
                sym(STAND, 0f, v(0.19f, s.y - 0.3f, s.z + 0.42f), FEET, e),
                sym(STAND, 0f, v(0.18f, s.y + 0.02f, s.z + 0.52f), FEET, e),
            ),
            weightProps(if (eq == Eq.NONE) Eq.DUMBBELL else eq),
        )
    }

    private fun reverseFly(): Demo {
        val p = v(0f, 0.86f, -0.14f)
        val pitch = 68f
        val s = sh(p, pitch)
        val e = v(0.3f, 0.6f, -1f)
        val f = v(0.14f, ANKLE_Y, 0.04f)
        return Demo(
            listOf(
                sym(p, pitch, v(0.14f, s.y - 0.5f, s.z + 0.04f), f, e),
                sym(p, pitch, v(0.5f, s.y - 0.28f, s.z + 0.03f), f, e),
                sym(p, pitch, v(0.64f, s.y - 0.03f, s.z), f, e),
            ),
            listOf(Prop.Dumbbells),
        )
    }

    private fun facePull(): Demo {
        val pitch = -6f
        val s = sh(STAND, pitch)
        val e = v(1f, 0.4f, -0.6f)
        return Demo(
            listOf(
                sym(STAND, pitch, v(0.08f, s.y + 0.04f, s.z + 0.52f), FEET, e),
                sym(STAND, pitch, v(0.23f, s.y + 0.17f, s.z + 0.1f), FEET, e),
            ),
            listOf(Prop.Cable(v(0f, 1.6f, 1.3f), center = true), Prop.Grips),
        )
    }

    private fun uprightRow(eq: Eq): Demo {
        val s = sh(STAND, 0f)
        val e = v(1f, 1f, -0.2f)
        return Demo(
            listOf(
                sym(STAND, 0f, v(0.12f, s.y - 0.5f, 0.1f), FEET, e),
                sym(STAND, 0f, v(0.12f, s.y + 0.01f, s.z + 0.13f), FEET, e),
            ),
            weightProps(if (eq == Eq.NONE) Eq.BARBELL else eq, 1.2f),
        )
    }

    // ---------------- Braços ----------------
    /** Rosca: cotovelo parado ao lado do corpo, mão fazendo um arco. */
    private fun curlKeys(p: V, pitch: Float, f: V, x: Float, elbowAt: V, upperDir: V, degs: List<Float>, pole: V): List<Rig> {
        val fwd = upperDir.cross(V(1f, 0f, 0f)).norm()
        return degs.map { d ->
            val r = rad(d)
            val fore = (upperDir * cos(r) + fwd * sin(r)).norm()
            sym(p, pitch, V(x, 0f, 0f) + elbowAt + fore * FOREARM, f, pole)
        }
    }

    private fun curl(eq: Eq): Demo {
        val s = sh(STAND, 0f)
        val x = if (eq == Eq.BARBELL || eq == Eq.CABLE) 0.2f else 0.21f
        val elbow = v(0f, s.y - UPPER_ARM, s.z + 0.01f)
        return Demo(
            curlKeys(STAND, 0f, FEET, x, elbow, V.DOWN, listOf(8f, 60f, 110f, 145f), v(0.2f, 0f, -1f)),
            when (eq) {
                Eq.CABLE -> listOf(Prop.Cable(v(0f, 0.1f, 0.6f), center = true), Prop.Barbell(0.6f, plates = false))
                Eq.NONE -> listOf(Prop.Dumbbells)
                else -> weightProps(eq, 1.2f)
            },
            periodMs = 2600,
        )
    }

    private fun preacherCurl(eq: Eq): Demo {
        val p = v(0f, 0.6f, 0f)
        val pitch = 14f
        val s = sh(p, pitch)
        val upper = v(0f, -0.72f, 0.7f).norm()
        val elbow = s + upper * UPPER_ARM
        return Demo(
            curlKeys(p, pitch, SEAT_FEET, 0.2f, elbow, upper, listOf(10f, 60f, 115f), v(0f, -1f, 0.3f)),
            listOf(Prop.Seat(back = false), Prop.PreacherPad) + weightProps(if (eq == Eq.NONE) Eq.BARBELL else eq, 1.2f),
        )
    }

    private fun pushdown(): Demo {
        val pitch = 10f
        val s = sh(STAND, pitch)
        val elbow = v(0f, s.y - UPPER_ARM + 0.01f, s.z + 0.02f)
        return Demo(
            curlKeys(STAND, pitch, FEET, 0.13f, elbow, V.DOWN, listOf(105f, 55f, 5f), v(0.2f, 0f, -1f)),
            listOf(Prop.Cable(v(0f, 2.0f, 0.45f), center = true), Prop.Grips),
            periodMs = 2400,
        )
    }

    private fun skullCrusher(): Demo {
        val p = v(0f, 0.58f, 0.1f)
        val s = sh(p, -90f)
        val upper = v(0f, 0.97f, 0.25f).norm()
        val elbow = s + upper * UPPER_ARM
        val f = v(0.28f, ANKLE_Y, 0.62f)
        val dir = upper
        val fwd = v(0f, 0f, -1f)
        val keys = listOf(5f, 60f, 115f).map { d ->
            val r = rad(d)
            val fore = (dir * cos(r) + fwd * sin(r)).norm()
            sym(p, -90f, V(0.13f, 0f, 0f) + elbow + fore * FOREARM, f, v(0f, 1f, 0.5f), KNEE_UP)
        }
        return Demo(keys, listOf(Prop.Bench(), Prop.Barbell(1.2f)))
    }

    private fun overheadExtension(): Demo {
        val s = sh(STAND, 0f)
        val elbow = v(0f, s.y + UPPER_ARM - 0.01f, s.z + 0.05f)
        val keys = listOf(5f, 70f, 135f).map { d ->
            val r = rad(d)
            val fore = (V.UP * cos(r) + V.BACK * sin(r)).norm()
            sym(STAND, 0f, V(0.09f, 0f, 0f) + elbow + fore * FOREARM, FEET, v(0.2f, 1f, 0.5f))
        }
        return Demo(keys, listOf(Prop.Dumbbells))
    }

    private fun kickback(): Demo {
        val p = v(0f, 0.86f, -0.12f)
        val pitch = 60f
        val s = sh(p, pitch)
        val back = torsoUp(pitch) * -1f
        val elbow = s + back * UPPER_ARM
        val f = v(0.14f, ANKLE_Y, 0.04f)
        val keys = listOf(90f + 60f, 70f, 0f).map { d ->
            // d = ângulo entre antebraço e a direção do braço (0 = estendido para trás)
            val r = rad(d)
            val fore = (back * cos(r) + V.DOWN.let { it - back * it.dot(back) }.norm() * sin(r)).norm()
            sym(p, pitch, V(0.2f, 0f, 0f) + elbow + fore * FOREARM, f, v(0.2f, 1f, -0.4f))
        }
        return Demo(keys, listOf(Prop.Dumbbells))
    }

    // ---------------- Abdômen ----------------
    private fun crunch(): Demo {
        val p = v(0f, 0.12f, 0f)
        val f = v(0.15f, ANKLE_Y, 0.5f)
        fun key(curl: Float): Rig {
            // mãos cruzadas no peito
            val s = sh(p, -90f, curl)
            val upper = rotateToward(torsoUp(-90f), torsoFwd(-90f), curl)
            val front = rotateToward(torsoFwd(-90f), torsoUp(-90f) * -1f, curl)
            val chest = s - upper * 0.1f + front * 0.12f
            return sym(p, -90f, v(-0.1f, chest.y, chest.z), f, v(1f, 0f, 0.3f), KNEE_UP, curl = curl, nod = curl * 0.4f)
        }
        return Demo(listOf(key(0f), key(42f)), periodMs = 2200)
    }

    private fun plank(): Demo {
        val ankle = v(0.1f, 0.12f, -0.8f)
        fun key(sy: Float): Rig {
            val (p, a) = plankBody(ankle, sy)
            val s = sh(p, a)
            return sym(p, a, v(0.12f, 0.06f, s.z + 0.24f), ankle, v(0.3f, -1f, 0f), V.DOWN, toe = 85f)
        }
        return Demo(listOf(key(0.34f), key(0.37f)), periodMs = 4000)
    }

    private fun legRaise(): Demo {
        val p = v(0f, 0.12f, 0f)
        val hand = v(0.26f, 0.06f, 0.1f)
        val e = v(1f, 0.3f, 0f)
        val k = v(0.1f, 1f, 0.2f)
        fun key(y: Float, z: Float) = sym(p, -90f, hand, v(0.08f, y, z), e, k, V.UP)
        return Demo(listOf(key(0.1f, 0.84f), key(0.62f, 0.6f), key(0.94f, 0.14f)), periodMs = 3000)
    }

    // ---------------- Cardio ----------------
    private fun walk(): Demo {
        val e = v(0.3f, 0f, -1f)
        fun key(lz: Float, ly: Float, ltoe: Float, rz: Float, ry: Float, rtoe: Float, bob: Float, armL: Float): Rig {
            val p = v(0f, 0.88f + bob, 0f)
            val s = sh(p, 4f)
            val hl = v(0.21f, s.y - 0.42f, s.z + armL)
            val hr = v(-0.21f, s.y - 0.42f, s.z - armL)
            return Rig(
                p, 4f, hl, hr, v(0.11f, ly, lz), v(-0.11f, ry, rz), e, e.mirror(),
                v(0.1f, 0f, 1f), v(-0.1f, 0f, 1f), toeL = ltoe, toeR = rtoe,
            )
        }
        return Demo(
            listOf(
                key(0.3f, ANKLE_Y, -10f, -0.3f, 0.12f, 35f, -0.02f, -0.16f),
                key(0.0f, ANKLE_Y, 0f, 0.0f, 0.22f, 10f, 0.01f, 0f),
                key(-0.3f, 0.12f, 35f, 0.3f, ANKLE_Y, -10f, -0.02f, 0.16f),
                key(0.0f, 0.22f, 10f, 0.0f, ANKLE_Y, 0f, 0.01f, 0f),
            ),
            periodMs = 1300, loop = true,
        )
    }

    private fun bike(): Demo {
        val p = v(0f, 0.92f, 0f)
        val pitch = 30f
        val hand = v(0.22f, 1.08f, 0.55f)
        val c = v(0f, 0.36f, 0.28f)
        val r0 = 0.17f
        val keys = (0 until 4).map { i ->
            val a = i * Math.PI.toFloat() / 2f
            val l = c + v(0.12f, r0 * cos(a), r0 * sin(a))
            val r = c + v(-0.12f, -r0 * cos(a), -r0 * sin(a))
            Rig(p, pitch, hand, hand.mirror(), l, r, v(0.6f, -1f, -0.2f), v(-0.6f, -1f, -0.2f), v(0.1f, 0.3f, 1f), v(-0.1f, 0.3f, 1f))
        }
        return Demo(keys, listOf(Prop.Pedals), periodMs = 1100, loop = true)
    }

    private fun equipment(n: String): Eq = when {
        listOf("halter", "dumbbell", "db ").any { n.contains(it) } -> Eq.DUMBBELL
        listOf("polia", "cabo", "cable", "crossover", "pulley", "corda", "rope").any { n.contains(it) } -> Eq.CABLE
        listOf("maquina", "machine", "smith", "articulad", "hammer strength").any { n.contains(it) } -> Eq.MACHINE
        listOf("barra", "barbell", " ez", "w ").any { n.contains(it) } -> Eq.BARBELL
        else -> Eq.NONE
    }

    private fun has(n: String, vararg keys: String) = keys.any { n.contains(it) }

    /** Escolhe a demonstração pelo nome do exercício (português ou inglês) e, se não reconhecer, pelo grupo muscular. */
    fun forExercise(name: String, group: String): Demo {
        val n = " " + MuscleGuess.normalize(name) + " "
        val eq = equipment(n)
        val seated = has(n, "sentado", "seated")
        return when {
            has(n, "supino fechado", "close grip") -> benchPress(Eq.BARBELL, -90f, narrow = true)
            has(n, "supino sentado", "chest press", "supino maquina", "supino articulado") ||
                (has(n, "supino") && eq == Eq.MACHINE) -> seatedChestPress()
            has(n, "inclinado", "incline") && has(n, "supino", "press", "crucifixo", "fly") ->
                benchPress(if (eq == Eq.NONE) Eq.BARBELL else eq, -55f, false)
            has(n, "declinado", "decline") -> benchPress(if (eq == Eq.NONE) Eq.BARBELL else eq, -108f, false)
            has(n, "supino", "bench press") -> benchPress(if (eq == Eq.NONE) Eq.BARBELL else eq, -90f, false)
            has(n, "crucifixo inverso", "reverse fly", "rear delt", "voador invertido") -> reverseFly()
            has(n, "crossover", "cross over", "cable fly", "crucifixo na polia", "crucifixo polia") -> crossover()
            has(n, "peck", "pec deck", "voador") -> pecDeck()
            has(n, "crucifixo", " fly", "flye") -> benchFly()
            has(n, "flexao de braco", "push up", "push-up", "pushup") || (has(n, "flexao") && !has(n, "flexora")) -> pushUp()
            has(n, "paralela", " dip") -> dips()
            has(n, "barra fixa", "pull up", "pull-up", "chin up", "chin-up", "graviton") -> pullUp()
            has(n, "bracos estendidos", "straight arm", "pullover") -> straightArmPulldown()
            has(n, "puxada", "pulldown", "pull down", "lat ") -> pulldown(has(n, "fechad", "close", "neutra", "triangulo"))
            has(n, "remada alta", "upright") -> uprightRow(eq)
            has(n, "remada baixa", "seated row", "remada sentada", "cable row", "remada na polia", "remada sentado") -> seatedRow()
            has(n, "remada", " row") -> if (eq == Eq.CABLE) seatedRow() else bentRow(eq)
            has(n, "terra romeno", "romanian", "stiff", "rdl", "good morning") -> romanian(eq)
            has(n, "levantamento terra", "deadlift", " terra ") -> deadlift(eq)
            has(n, "elevacao pelvica", "hip thrust", "glute bridge", "ponte") -> hipThrust()
            has(n, "elevacao de pernas", "leg raise", "knee raise", "elevacao de joelhos") -> legRaise()
            has(n, "leg press", "leg 45") -> legPress()
            has(n, "hack", "pendulo", "pendulum", "agachamento maquina", "agachamento smith") -> squat(eq, machine = true)
            has(n, "bulgaro", "bulgarian", "afundo", "lunge", "passada", "avanco", "split squat", "step up") -> lunge(eq)
            has(n, "agachamento", "squat") -> squat(eq, machine = eq == Eq.MACHINE)
            has(n, "extensora", "leg extension") -> legExtension()
            has(n, "mesa flexora", "lying leg curl", "flexora deitad") -> lyingLegCurl()
            has(n, "flexora em pe", "standing leg curl", "flexora unilateral em pe") -> standingLegCurl()
            has(n, "flexora", "leg curl", "hamstring curl") -> seatedLegCurl()
            has(n, "panturrilha", "calf", "gemeos") -> calfRaise(eq)
            has(n, "abdutora", "abduc") -> abductor(open = true)
            has(n, "adutora", "aduc") -> abductor(open = false)
            has(n, "desenvolvimento", "overhead press", "shoulder press", "military", "militar", "arnold") ->
                overheadPress(eq, seated || eq == Eq.MACHINE)
            has(n, "elevacao lateral", "lateral raise", " lateral") -> lateralRaise(eq)
            has(n, "elevacao frontal", "front raise", "frontal") -> frontRaise(eq)
            has(n, "face pull") -> facePull()
            has(n, "encolhimento", "shrug") -> shrug(eq)
            has(n, "testa", "skull", "lying triceps") -> skullCrusher()
            has(n, "frances", "overhead extension", "triceps acima", "overhead triceps") -> overheadExtension()
            has(n, "coice", "kickback") -> kickback()
            has(n, "triceps", "pushdown", "pulley") -> pushdown()
            has(n, "scott", "preacher") -> preacherCurl(eq)
            has(n, "rosca", "curl", "biceps") -> curl(eq)
            has(n, "prancha", "plank") -> plank()
            has(n, "abdominal", "crunch", "sit up", "russian", "obliqu", "abdomen") -> crunch()
            has(n, "bicicleta", "bike", "cycling", "spinning", "ergometro") -> bike()
            has(n, "esteira", "treadmill", "corrida", "caminhada", "running", "walk", "eliptico", "elliptical", "escada", "stair") -> walk()
            else -> when (group) {
                "Peito" -> benchPress(Eq.BARBELL, -90f, false)
                "Costas" -> bentRow(Eq.BARBELL)
                "Ombros" -> overheadPress(Eq.DUMBBELL, false)
                "Bíceps" -> curl(Eq.DUMBBELL)
                "Tríceps" -> pushdown()
                "Pernas" -> squat(Eq.BARBELL, false)
                "Abdômen" -> crunch()
                "Cardio" -> walk()
                else -> frontRaise(Eq.DUMBBELL)
            }
        }
    }
}
