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
}

class Demo(val a: Pose, val b: Pose, val props: List<Prop> = emptyList(), val periodMs: Int = 2600)

private enum class Eq { BARBELL, DUMBBELL, CABLE, MACHINE, NONE }

object DemoLibrary {
    private fun chest(pitch: Float): V {
        val r = Math.toRadians(pitch.toDouble())
        return V(0f, -sin(r).toFloat(), cos(r).toFloat())
    }

    private fun weightProps(eq: Eq, barLen: Float = 1.5f): List<Prop> = when (eq) {
        Eq.BARBELL -> listOf(Prop.Barbell(barLen))
        Eq.DUMBBELL -> listOf(Prop.Dumbbells)
        Eq.MACHINE, Eq.CABLE -> listOf(Prop.Grips)
        Eq.NONE -> emptyList()
    }

    private val seatedLegs = LegP(90f, 90f, 6f)
    private val seatPelvis = V(0f, 0.55f, 0f)

    // ---------------- Peito ----------------
    private fun benchPress(eq: Eq, pitch: Float, narrow: Boolean): Demo {
        val c = chest(pitch)
        val flat = pitch <= -80f
        val legs = if (flat) LegP(90f, 90f, 10f) else seatedLegs
        val pelvis = V(0f, 0.52f, 0f)
        val bottom = ArmP(-15f, if (narrow) 25f else 65f, 0f, fw = 1f, fwDir = c)
        val top = ArmP(90f, if (narrow) 6f else 10f, 0f, fw = 1f, fwDir = c)
        return Demo(
            Pose(pitch, pelvis, bottom, legL = legs, anchor = Anchor.NONE),
            Pose(pitch, pelvis, top, legL = legs, anchor = Anchor.NONE),
            listOf(Prop.Bench(seat = !flat)) + weightProps(eq),
        )
    }

    private fun seatedChestPress(): Demo = Demo(
        Pose(-8f, seatPelvis, ArmP(-15f, 62f, 0f, fw = 1f, fwDir = V.FWD), legL = seatedLegs, anchor = Anchor.NONE),
        Pose(-8f, seatPelvis, ArmP(88f, 8f, 0f, fw = 1f, fwDir = V.FWD), legL = seatedLegs, anchor = Anchor.NONE),
        listOf(Prop.Seat(), Prop.Grips),
    )

    private fun benchFly(): Demo {
        val p = V(0f, 0.52f, 0f)
        val legs = LegP(90f, 90f, 10f)
        return Demo(
            Pose(-90f, p, ArmP(90f, 82f, 20f, V.UP), legL = legs, anchor = Anchor.NONE),
            Pose(-90f, p, ArmP(90f, 6f, 20f, V.UP), legL = legs, anchor = Anchor.NONE),
            listOf(Prop.Bench(), Prop.Dumbbells),
        )
    }

    private fun pecDeck(): Demo = Demo(
        Pose(-6f, seatPelvis, ArmP(85f, 85f, 30f, V.FWD), legL = seatedLegs, anchor = Anchor.NONE),
        Pose(-6f, seatPelvis, ArmP(85f, 12f, 30f, V.FWD), legL = seatedLegs, anchor = Anchor.NONE),
        listOf(Prop.Seat(), Prop.Grips),
    )

    private fun crossover(): Demo {
        val legs = LegP(5f, 10f, 8f)
        return Demo(
            Pose(15f, armL = ArmP(65f, 80f, 15f, V.FWD), legL = legs),
            Pose(15f, armL = ArmP(75f, 8f, 15f, V.FWD), legL = legs),
            listOf(Prop.Cable(V(0f, 2.0f, -0.1f), split = 0.95f), Prop.Grips),
        )
    }

    private fun pushUp(): Demo = Demo(
        Pose(74f, armL = ArmP(90f, 12f, 0f), legL = LegP(-74f, 0f, 5f, 90f)),
        Pose(87f, armL = ArmP(140f, 50f, 0f, fw = 1f, fwDir = V.DOWN), legL = LegP(-87f, 0f, 5f, 90f)),
        periodMs = 2200,
    )

    private fun dips(): Demo {
        val legs = LegP(10f, 70f)
        return Demo(
            Pose(12f, V(0f, 1.3f, 0f), ArmP(0f, 12f, 0f, fw = 1f, fwDir = V.DOWN), legL = legs, anchor = Anchor.HANDS),
            Pose(18f, V(0f, 1.3f, 0f), ArmP(-95f, 12f, 0f, fw = 1f, fwDir = V.DOWN), legL = legs, anchor = Anchor.HANDS),
            listOf(Prop.DipBars),
        )
    }

    // ---------------- Costas ----------------
    private fun pullUp(): Demo {
        val legs = LegP(15f, 60f)
        val bar = V(0f, 2.15f, 0f)
        return Demo(
            Pose(0f, bar, ArmP(175f, 22f, 0f), legL = legs, anchor = Anchor.HANDS),
            Pose(-5f, bar, ArmP(10f, 45f, 0f, fw = 1f, fwDir = V.UP), legL = legs, anchor = Anchor.HANDS),
            listOf(Prop.PullBar),
        )
    }

    private fun pulldown(narrow: Boolean): Demo = Demo(
        Pose(-12f, seatPelvis, ArmP(168f, if (narrow) 8f else 28f, 0f), legL = seatedLegs, anchor = Anchor.NONE),
        Pose(-12f, seatPelvis, ArmP(10f, if (narrow) 25f else 60f, 0f, fw = 1f, fwDir = V.UP), legL = seatedLegs, anchor = Anchor.NONE),
        listOf(
            Prop.Seat(back = false),
            Prop.Cable(V(0f, 2.5f, 0.05f), center = true),
            if (narrow) Prop.Grips else Prop.Barbell(1.2f, plates = false),
        ),
    )

    private fun straightArmPulldown(): Demo {
        val legs = LegP(10f, 15f)
        return Demo(
            Pose(25f, armL = ArmP(150f, 15f, 0f), legL = legs),
            Pose(25f, armL = ArmP(15f, 15f, 0f), legL = legs),
            listOf(Prop.Cable(V(0f, 2.2f, 0.95f), center = true), Prop.Barbell(0.8f, plates = false)),
        )
    }

    private fun bentRow(eq: Eq): Demo {
        val legs = LegP(25f, 35f)
        return Demo(
            Pose(55f, armL = ArmP(55f, 10f, 0f), legL = legs),
            Pose(55f, armL = ArmP(-20f, 20f, 0f, fw = 1f, fwDir = V.DOWN), legL = legs),
            weightProps(if (eq == Eq.NONE || eq == Eq.MACHINE) Eq.BARBELL else eq),
        )
    }

    private fun seatedRow(): Demo {
        val pelvis = V(0f, 0.45f, 0f)
        val legs = LegP(80f, 20f, 8f)
        return Demo(
            Pose(25f, pelvis, ArmP(115f, 10f, 0f), legL = legs, anchor = Anchor.NONE),
            Pose(-5f, pelvis, ArmP(-15f, 18f, 0f, fw = 1f, fwDir = V.FWD), legL = legs, anchor = Anchor.NONE),
            listOf(Prop.Seat(back = false), Prop.Platform, Prop.Cable(V(0f, 0.5f, 1.6f), center = true), Prop.Grips),
        )
    }

    private fun deadlift(eq: Eq): Demo = Demo(
        Pose(62f, armL = ArmP(62f, 8f, 0f), legL = LegP(60f, 75f, 6f)),
        Pose(0f, armL = ArmP(0f, 8f, 0f), legL = LegP(0f, 0f, 6f)),
        weightProps(if (eq == Eq.NONE || eq == Eq.MACHINE) Eq.BARBELL else eq),
        periodMs = 3000,
    )

    private fun romanian(eq: Eq): Demo = Demo(
        Pose(0f, armL = ArmP(0f, 8f, 0f), legL = LegP(0f, 5f)),
        Pose(75f, armL = ArmP(75f, 8f, 0f), legL = LegP(10f, 18f)),
        weightProps(if (eq == Eq.NONE || eq == Eq.MACHINE) Eq.BARBELL else eq),
        periodMs = 3000,
    )

    private fun shrug(eq: Eq): Demo = Demo(
        Pose(0f, armL = ArmP(0f, 10f, 0f)),
        Pose(0f, armL = ArmP(0f, 10f, 0f), shrug = 0.08f),
        weightProps(if (eq == Eq.NONE) Eq.DUMBBELL else eq),
        periodMs = 1800,
    )

    // ---------------- Pernas ----------------
    private fun squat(eq: Eq, machine: Boolean): Demo {
        val arms = when {
            machine -> ArmP(10f, 30f, 150f, V.FWD)
            eq == Eq.DUMBBELL -> ArmP(20f, 15f, 135f, V.FWD)
            else -> ArmP(-30f, 45f, 0f, fw = 1f, fwDir = V(0f, 0.9f, -0.4f))
        }
        val props = when {
            machine -> listOf(Prop.BackPad)
            eq == Eq.DUMBBELL -> listOf(Prop.Dumbbells)
            else -> listOf(Prop.Barbell())
        }
        return Demo(
            Pose(8f, armL = arms, legL = LegP(0f, 0f, 10f)),
            Pose(if (machine) 20f else 40f, armL = arms, legL = LegP(95f, 125f, 12f)),
            props, periodMs = 2800,
        )
    }

    private fun legPress(): Demo {
        val p = V(0f, 0.45f, 0f)
        val arms = ArmP(15f, 20f, 0f)
        return Demo(
            Pose(-55f, p, arms, legL = LegP(125f, 5f, 8f), anchor = Anchor.NONE),
            Pose(-55f, p, arms, legL = LegP(165f, 95f, 10f), anchor = Anchor.NONE),
            listOf(Prop.Bench(seat = true), Prop.Platform),
        )
    }

    private fun lunge(eq: Eq): Demo = Demo(
        Pose(4f, armL = ArmP(0f, 10f, 0f), legL = LegP(20f, 5f), legR = LegP(-20f, 10f, 4f, 40f)),
        Pose(4f, armL = ArmP(0f, 10f, 0f), legL = LegP(80f, 85f), legR = LegP(-15f, 95f, 4f, 60f)),
        weightProps(if (eq == Eq.BARBELL) Eq.DUMBBELL else eq),
        periodMs = 2800,
    )

    private fun legExtension(): Demo = Demo(
        Pose(-8f, seatPelvis, ArmP(15f, 25f, 0f), legL = LegP(90f, 90f, 6f), anchor = Anchor.NONE),
        Pose(-8f, seatPelvis, ArmP(15f, 25f, 0f), legL = LegP(90f, 5f, 6f), anchor = Anchor.NONE),
        listOf(Prop.Seat(), Prop.Roller),
    )

    private fun seatedLegCurl(): Demo = Demo(
        Pose(-10f, seatPelvis, ArmP(15f, 25f, 0f), legL = LegP(95f, 5f, 6f), anchor = Anchor.NONE),
        Pose(-10f, seatPelvis, ArmP(15f, 25f, 0f), legL = LegP(95f, 105f, 6f), anchor = Anchor.NONE),
        listOf(Prop.Seat(), Prop.Roller),
    )

    private fun lyingLegCurl(): Demo {
        val p = V(0f, 0.62f, 0f)
        val arms = ArmP(172f, 25f, 0f)
        return Demo(
            Pose(90f, p, arms, legL = LegP(-90f, 0f, 5f), anchor = Anchor.NONE),
            Pose(90f, p, arms, legL = LegP(-90f, 110f, 5f), anchor = Anchor.NONE),
            listOf(Prop.Bench(prone = true, legs = true), Prop.Roller),
        )
    }

    private fun standingLegCurl(): Demo = Demo(
        Pose(10f, armL = ArmP(70f, 15f, 0f), legL = LegP(0f, 0f), legR = LegP(0f, 0f), anchor = Anchor.LEFT_FOOT),
        Pose(10f, armL = ArmP(70f, 15f, 0f), legL = LegP(0f, 0f), legR = LegP(5f, 105f), anchor = Anchor.LEFT_FOOT),
        listOf(Prop.Grips),
    )

    private fun calfRaise(eq: Eq): Demo = Demo(
        Pose(0f, armL = ArmP(0f, 10f, 0f), legL = LegP(0f, 0f, 6f, 0f)),
        Pose(0f, armL = ArmP(0f, 10f, 0f), legL = LegP(0f, 0f, 6f, 62f)),
        weightProps(if (eq == Eq.DUMBBELL || eq == Eq.BARBELL) eq else Eq.NONE),
        periodMs = 1800,
    )

    private fun hipThrust(): Demo = Demo(
        Pose(-72f, armL = ArmP(10f, 60f, 0f), legL = LegP(118f, 128f, 10f)),
        Pose(-92f, armL = ArmP(10f, 60f, 0f), legL = LegP(92f, 95f, 10f)),
        listOf(Prop.ShoulderPad, Prop.HipBar),
    )

    private fun abductor(open: Boolean): Demo {
        val closed = LegP(90f, 90f, 4f)
        val wide = LegP(90f, 90f, 34f)
        return Demo(
            Pose(-8f, seatPelvis, ArmP(15f, 25f, 0f), legL = if (open) closed else wide, anchor = Anchor.NONE),
            Pose(-8f, seatPelvis, ArmP(15f, 25f, 0f), legL = if (open) wide else closed, anchor = Anchor.NONE),
            listOf(Prop.Seat()),
        )
    }

    // ---------------- Ombros ----------------
    private fun overheadPress(eq: Eq, seated: Boolean): Demo {
        val db = eq == Eq.DUMBBELL
        val bottom = if (db) ArmP(0f, 85f, 0f, fw = 1f, fwDir = V.UP) else ArmP(35f, 55f, 0f, fw = 1f, fwDir = V.UP)
        val top = ArmP(172f, if (db) 15f else 12f, 0f, fw = 1f, fwDir = V.UP)
        val pelvis = if (seated) seatPelvis else V(0f, 0.95f, 0f)
        val legs = if (seated) seatedLegs else LegP(0f, 0f, 8f)
        val anchor = if (seated) Anchor.NONE else Anchor.FEET
        return Demo(
            Pose(-3f, pelvis, bottom, legL = legs, anchor = anchor),
            Pose(-3f, pelvis, top, legL = legs, anchor = anchor),
            (if (seated) listOf(Prop.Seat()) else emptyList<Prop>()) + weightProps(if (eq == Eq.NONE) Eq.BARBELL else eq),
        )
    }

    private fun lateralRaise(eq: Eq): Demo = Demo(
        Pose(0f, armL = ArmP(0f, 10f, 10f, V.UP)),
        Pose(0f, armL = ArmP(0f, 85f, 15f, V.UP)),
        if (eq == Eq.CABLE) listOf(Prop.Cable(V(0f, 0.1f, 0.2f), split = 0.3f), Prop.Grips) else weightProps(if (eq == Eq.NONE) Eq.DUMBBELL else eq),
    )

    private fun frontRaise(eq: Eq): Demo = Demo(
        Pose(0f, armL = ArmP(5f, 10f, 5f, V.UP)),
        Pose(0f, armL = ArmP(90f, 10f, 5f, V.UP)),
        weightProps(if (eq == Eq.NONE) Eq.DUMBBELL else eq),
    )

    private fun reverseFly(): Demo {
        val legs = LegP(20f, 25f)
        return Demo(
            Pose(70f, armL = ArmP(70f, 10f, 15f, V.DOWN), legL = legs),
            Pose(70f, armL = ArmP(70f, 82f, 15f, V.DOWN), legL = legs),
            listOf(Prop.Dumbbells),
        )
    }

    private fun facePull(): Demo = Demo(
        Pose(-5f, armL = ArmP(90f, 10f, 0f), legL = LegP(5f, 10f, 8f)),
        Pose(-5f, armL = ArmP(95f, 80f, 0f, fw = 1f, fwDir = V(0f, 0.5f, -0.85f)), legL = LegP(5f, 10f, 8f)),
        listOf(Prop.Cable(V(0f, 1.6f, 1.4f), center = true), Prop.Grips),
    )

    private fun uprightRow(eq: Eq): Demo = Demo(
        Pose(0f, armL = ArmP(0f, 8f, 0f)),
        Pose(0f, armL = ArmP(25f, 80f, 0f, fw = 1f, fwDir = V(0f, 0.9f, 0.4f))),
        weightProps(if (eq == Eq.NONE) Eq.BARBELL else eq, 1.2f),
    )

    // ---------------- Braços ----------------
    private fun curl(eq: Eq): Demo = Demo(
        Pose(0f, armL = ArmP(5f, 8f, 5f, V.FWD)),
        Pose(0f, armL = ArmP(8f, 8f, 140f, V.FWD)),
        when (eq) {
            Eq.CABLE -> listOf(Prop.Cable(V(0f, 0.1f, 0.6f), center = true), Prop.Barbell(0.6f, plates = false))
            Eq.NONE -> listOf(Prop.Dumbbells)
            else -> weightProps(eq, 1.2f)
        },
        periodMs = 2200,
    )

    private fun preacherCurl(eq: Eq): Demo = Demo(
        Pose(10f, seatPelvis, ArmP(55f, 10f, 10f, V.UP), legL = seatedLegs, anchor = Anchor.NONE),
        Pose(10f, seatPelvis, ArmP(55f, 10f, 125f, V.UP), legL = seatedLegs, anchor = Anchor.NONE),
        listOf(Prop.Seat(back = false)) + weightProps(if (eq == Eq.NONE) Eq.BARBELL else eq, 1.2f),
        periodMs = 2200,
    )

    private fun pushdown(): Demo = Demo(
        Pose(10f, armL = ArmP(5f, 6f, 105f, V.FWD), legL = LegP(5f, 10f, 8f)),
        Pose(10f, armL = ArmP(5f, 6f, 0f, V.FWD), legL = LegP(5f, 10f, 8f)),
        listOf(Prop.Cable(V(0f, 2.0f, 0.45f), center = true), Prop.Grips),
        periodMs = 2000,
    )

    private fun skullCrusher(): Demo {
        val p = V(0f, 0.52f, 0f)
        val legs = LegP(90f, 90f, 10f)
        return Demo(
            Pose(-90f, p, ArmP(100f, 10f, 0f, V.BACK), legL = legs, anchor = Anchor.NONE),
            Pose(-90f, p, ArmP(100f, 10f, 120f, V.BACK), legL = legs, anchor = Anchor.NONE),
            listOf(Prop.Bench(), Prop.Barbell(1.2f)),
        )
    }

    private fun overheadExtension(): Demo = Demo(
        Pose(0f, armL = ArmP(170f, 12f, 20f, V.BACK)),
        Pose(0f, armL = ArmP(170f, 12f, 140f, V.BACK)),
        listOf(Prop.Dumbbells),
    )

    private fun kickback(): Demo {
        val legs = LegP(25f, 30f)
        return Demo(
            Pose(60f, armL = ArmP(-30f, 8f, 0f, fw = 1f, fwDir = V.DOWN), legL = legs),
            Pose(60f, armL = ArmP(-30f, 8f, 0f), legL = legs),
            listOf(Prop.Dumbbells),
        )
    }

    // ---------------- Abdômen ----------------
    private fun crunch(): Demo {
        val p = V(0f, 0.12f, 0f)
        val legs = LegP(135f, 105f, 8f)
        return Demo(
            Pose(-90f, p, ArmP(30f, 12f, 0f), legL = legs, anchor = Anchor.NONE),
            Pose(-55f, p, ArmP(40f, 12f, 0f), legL = legs, anchor = Anchor.NONE),
            periodMs = 2000,
        )
    }

    private fun plank(): Demo = Demo(
        Pose(80f, armL = ArmP(90f, 12f, 0f, fw = 1f, fwDir = V.FWD), legL = LegP(-80f, 0f, 5f, 90f)),
        Pose(82f, armL = ArmP(92f, 12f, 0f, fw = 1f, fwDir = V.FWD), legL = LegP(-82f, 0f, 5f, 90f)),
        periodMs = 3600,
    )

    private fun legRaise(): Demo {
        val p = V(0f, 0.12f, 0f)
        return Demo(
            Pose(-90f, p, ArmP(0f, 25f, 0f), legL = LegP(95f, 0f, 4f), anchor = Anchor.NONE),
            Pose(-90f, p, ArmP(0f, 25f, 0f), legL = LegP(172f, 5f, 4f), anchor = Anchor.NONE),
        )
    }

    // ---------------- Cardio ----------------
    private fun walk(): Demo {
        val fwdLeg = LegP(25f, 10f)
        val backLeg = LegP(-20f, 35f, 4f, 20f)
        val armF = ArmP(25f, 8f, 40f, V.FWD)
        val armB = ArmP(-20f, 8f, 30f, V.FWD)
        return Demo(
            Pose(4f, armL = armB, armR = armF, legL = fwdLeg, legR = backLeg),
            Pose(4f, armL = armF, armR = armB, legL = backLeg, legR = fwdLeg),
            periodMs = 1200,
        )
    }

    private fun bike(): Demo {
        val p = V(0f, 0.85f, 0f)
        val arms = ArmP(60f, 10f, 0f)
        val up = LegP(70f, 100f)
        val down = LegP(30f, 40f)
        return Demo(
            Pose(30f, p, arms, legL = up, legR = down, anchor = Anchor.NONE),
            Pose(30f, p, arms, legL = down, legR = up, anchor = Anchor.NONE),
            listOf(Prop.Seat(back = false)),
            periodMs = 1000,
        )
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
            has(n, "declinado", "decline") -> benchPress(if (eq == Eq.NONE) Eq.BARBELL else eq, -110f, false)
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
