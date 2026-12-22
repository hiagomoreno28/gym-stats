package com.hiago.forja.ui.demo

import com.hiago.forja.data.MuscleGuess
import com.hiago.forja.ui.demo.Demos.Curl
import com.hiago.forja.ui.demo.Demos.Grip
import com.hiago.forja.ui.demo.Demos.Load
import com.hiago.forja.ui.demo.Demos.Lunge
import com.hiago.forja.ui.demo.Demos.PushUp

/** Escolhe a demonstração pelo nome do exercício. */
object DemoLibrary {
    private fun has(n: String, vararg keys: String) = keys.any { n.contains(it) }

    private fun equipment(n: String): Eq = when {
        has(n, "smith") -> Eq.SMITH
        has(n, "kettlebell") -> Eq.KETTLEBELL
        has(n, "halter", "dumbbell", " db ") -> Eq.DUMBBELL
        has(n, "elastico", "band)", " band ") -> Eq.BAND
        has(n, "fita de suspensao", "suspension", "trx", "argolas") -> Eq.STRAPS
        has(n, "polia", "cabo", "cable", "crossover", "pulley", "corda", "rope") -> Eq.CABLE
        has(n, "maquina", "machine", "articulad", "hammer strength") -> Eq.MACHINE
        has(n, "anilha", "plate") -> Eq.PLATE
        has(n, "barra)", "barra w", "barra hexagonal", "barbell", " ez", "barra ") -> Eq.BARBELL
        else -> Eq.NONE
    }

    /**
     * Demonstração para um nome em português ou inglês. Se o nome não for reconhecido, mostra o corpo parado com
     * os músculos do [group] destacados, em vez de um movimento que não é o do exercício.
     */
    fun forExercise(name: String, group: String): Demo {
        val n = " " + MuscleGuess.normalize(name).replace(Regex("\\s+"), " ").trim() + " "
        if (has(n, "alongamento", "stretch", "aquecimento", "warm up", "ioga", "yoga", "pilates", "pescoco", " neck ", "levantamento turco", "turkish")) return Demos.idle(group)
        val eq = equipment(n)
        return special(n, eq) ?: abs(n, eq) ?: legs(n, eq) ?: chest(n, eq) ?: back(n, eq) ?: shoulders(n, eq) ?: arms(n, eq) ?: cardio(n) ?: Demos.idle(group)
    }

    /** Nomes que contêm palavras de outros exercícios e precisam ser vistos antes. */
    private fun special(n: String, eq: Eq): Demo? = when {
        has(n, "burpee") -> Demos.burpee()
        has(n, "salto na caixa", "salto lateral na caixa", "box jump") -> Demos.boxJump()
        has(n, "pular corda", "jump rope") -> Demos.jumpRope()
        has(n, "corda naval", "battle rope") -> Demos.battleRopes()
        has(n, "polichinelo", "jumping jack") -> Demos.jumpingJack()
        has(n, "treno ", "sled") -> Demos.sled()
        has(n, "fazendeiro", "farmer") -> Demos.walk(load = true)
        has(n, "bola no chao", "ball slam") -> Demos.ballSlam(wall = false)
        has(n, "bola na parede", "wall ball") -> Demos.ballSlam(wall = true)
        has(n, "caminhada lateral", "lateral band walk") -> Demos.lateralWalk()
        has(n, "balanco", "swing") -> Demos.swing()
        has(n, "arranco", "snatch") -> Demos.clean(eq, over = true, hang = has(n, "suspenso", "hang"), snatch = true)
        has(n, "metida ao peito e empurrada", "clean and press", "clean and jerk") || n.trim() == "arremesso" || has(n, "arremesso com pernas", "split jerk") ->
            Demos.clean(eq, over = true, hang = false)
        has(n, "metida ao peito", " clean ", "power clean") -> Demos.clean(eq, over = false, hang = has(n, "suspensa", "hang"))
        has(n, "terra com tracao alta", "tracao alta", "high pull") -> Demos.clean(eq, over = false, hang = false)
        has(n, "bom dia", "good morning") -> Demos.romanian(Eq.BARBELL, onBack = true)
        has(n, "face pull") -> Demos.facePull()
        has(n, "volta ao mundo", "around the world") -> Demos.aroundTheWorld()
        has(n, "halo") -> Demos.halo()
        has(n, "thruster") -> Demos.squat(eq.takeIf { it != Eq.NONE } ?: Eq.BARBELL, Load.FRONT, press = true)
        else -> null
    }

    private fun abs(n: String, eq: Eq): Demo? = when {
        has(n, "prancha lateral", "side plank") -> Demos.sidePlank()
        has(n, "prancha invertida", "reverse plank") -> Demos.plankHold(3)
        has(n, "saindo da prancha", "plank pushup", "plank push up") -> Demos.plankHold(5)
        has(n, "toque nos ombros", "shoulder tap") -> Demos.plankHold(2)
        has(n, "prancha", "plank") -> Demos.plankHold(0)
        has(n, "escalador", "mountain climber", "homem-aranha", "spiderman") -> Demos.plankHold(1)
        has(n, "perdigueiro", "bird dog") -> Demos.allFours(2)
        has(n, "inclinacao lateral", "side bend") -> Demos.sideBend()
        has(n, "pallof", "palloff") -> Demos.cableTwist(0)
        has(n, "de baixo para cima", "down to up") -> Demos.cableTwist(1)
        has(n, "de cima para baixo", "up to down", "cable twist", "woodchop", "lenhador") -> Demos.cableTwist(2)
        has(n, "giro russo", "russian") -> Demos.russianTwist(weighted = has(n, "com peso", "(weighted"))
        has(n, "rotacao do tronco", "torso rotation") -> Demos.machineCrunch(rotation = true)
        has(n, "landmine 180", "rotacao na landmine", "bandeira do dragao", "dragon flag", "libelula", "dragonfly", "isometrico em l", "l-sit") -> null
        has(n, "abdominal com roda", "ab wheel", "roda abdominal", "rollout") -> Demos.abWheel()
        has(n, "abdominal bicicleta", "bicycle crunch", "cotovelo no joelho", "elbow to knee") -> Demos.bicycleCrunch()
        has(n, "inseto morto", "dead bug") -> Demos.deadBug()
        has(n, "abdominal em v", " v up", "v-up", "canivete", "jack knife", "jackknife", "canoa", "hollow") -> Demos.vUp()
        has(n, "abdominal infra", "reverse crunch") -> Demos.legRaise(bent = true, reverse = true)
        has(n, "tesoura", "scissor", "batendo pernas", "flutter") -> Demos.legRaise(bent = false)
        has(n, "ate a barra", "toes to bar") -> Demos.hangingLegRaise(bent = false, support = false, toBar = true)
        has(n, "elevacao de pernas", "leg raise", "elevacao de joelhos", "knee raise") && !has(n, "lateral leg raise") -> {
            val bent = has(n, "joelhos", "knee")
            when {
                has(n, "barras de apoio", "parallel", "paralela", "captain") -> Demos.hangingLegRaise(bent, support = true)
                has(n, "na barra", "hanging", "suspens") -> Demos.hangingLegRaise(bent, support = false)
                else -> Demos.legRaise(bent)
            }
        }
        has(n, "abdominal", "crunch", "sit up", "sit-up", "toe touch", "heel tap") -> {
            val load = has(n, "com peso", "weighted", "anilha")
            when {
                eq == Eq.CABLE -> Demos.cableCrunch()
                eq == Eq.MACHINE -> Demos.machineCrunch()
                has(n, "declinado", "decline") -> Demos.declineCrunch(load)
                has(n, "tocando os pes", "toe touch") -> Demos.crunch(touch = 1)
                has(n, "calcanhar", "heel tap") -> Demos.crunch(touch = 2)
                else -> Demos.crunch(full = has(n, "completo", "sit up", "sit-up"), oblique = has(n, "obliqu"), weighted = load)
            }
        }
        else -> null
    }

    private fun legs(n: String, eq: Eq): Demo? {
        val one = has(n, "unilateral", "single leg", "uma perna", "one leg")
        return when {
            has(n, "panturrilha", "calf", "gemeos") -> when {
                has(n, "leg press", "calf press") -> Demos.legPress(calf = true)
                has(n, "sentado", "seated") -> Demos.calfRaise(eq, seated = true)
                else -> Demos.calfRaise(eq, seated = false, single = one)
            }
            has(n, "leg press", "leg 45") -> Demos.legPress(single = one, horizontal = has(n, "horizontal"))
            has(n, "quatro apoios", "fire hydrant") -> Demos.allFours(1)
            has(n, "em concha", "clamshell") -> Demos.sideLying(clam = true)
            has(n, "abducao de quadril deitado", "lateral leg raise") -> Demos.sideLying(clam = false)
            has(n, "abdutora", "abducao", "abduction") -> if (eq == Eq.CABLE || eq == Eq.BAND || has(n, "em pe")) Demos.standingHip(0, true) else Demos.abductor(open = true)
            has(n, "adutora", "aducao", "adduction") -> if (eq == Eq.CABLE || eq == Eq.BAND || has(n, "em pe")) Demos.standingHip(1, true) else Demos.abductor(open = false)
            has(n, "coice de gluteo", "coice gluteo", "glute kickback", "gluteo 4 apoios", "rear kick", "gluteo na polia", "gluteo maquina") ->
                if (has(n, "no chao", "on floor", "4 apoios")) Demos.allFours(0) else Demos.standingHip(2, true)
            has(n, "elevacao pelvica", "hip thrust", "ponte", "glute bridge", "frog pump") -> Demos.hipThrust(eq, floor = has(n, "ponte", "bridge", "frog"), single = one)
            has(n, "entre as pernas", "pull through") -> Demos.romanian(Eq.CABLE, pull = true)
            has(n, "hiperextensao reversa", "reverse hyper") -> Demos.backExtension(3)
            has(n, "nordica", "nordic") -> Demos.nordic()
            has(n, "ghr", "glute ham raise") -> Demos.backExtension(0)
            has(n, "mesa flexora", "lying leg curl", "flexora deitad") -> Demos.lyingLegCurl()
            has(n, "flexora em pe", "standing leg curl", "flexora unilateral em pe") -> Demos.standingLegCurl()
            has(n, "flexora", "leg curl", "hamstring") -> Demos.seatedLegCurl()
            has(n, "extensora", "leg extension") -> Demos.legExtension(one)
            has(n, "terra romeno", "romanian", "stiff", "rdl", "straight leg deadlift") -> Demos.romanian(eq, single = one)
            has(n, "levantamento terra", "deadlift", " terra ", "rack pull") ->
                Demos.deadlift(eq, sumo = has(n, "sumo"), partial = has(n, "parcial", "rack pull"), hex = has(n, "hexagonal", "trap bar"))
            has(n, "subida no banco", "step up", "step-up") -> Demos.lunge(eq, Lunge.STEP_UP)
            has(n, "bulgaro", "bulgarian") -> Demos.lunge(eq, Lunge.BULGARIAN)
            has(n, "uma perna so", "pistol") -> Demos.lunge(eq, Lunge.PISTOL)
            has(n, "afundo", "lunge", "passada", "avanco", "split squat") -> Demos.lunge(
                eq,
                when {
                    has(n, "lateral") -> Lunge.LATERAL
                    has(n, "cruzado", "curtsy") -> Lunge.CURTSY
                    has(n, "salto", "jump") -> Lunge.JUMP
                    has(n, "para tras", "reverse") -> Lunge.REVERSE
                    has(n, "parado", "split") -> Lunge.SPLIT
                    else -> Lunge.FORWARD
                },
                overhead = has(n, "acima da cabeca", "overhead"),
            )
            has(n, "agachamento", "squat", "wall sit", "salto do sapo", "frog jump") -> squat(n, eq)
            has(n, "hack", "pendulo", "pendulum") -> Demos.hackSquat()
            else -> null
        }
    }

    private fun squat(n: String, eq: Eq): Demo {
        val bar = if (eq == Eq.NONE) Eq.BARBELL else eq
        return when {
            has(n, "parede", "wall sit") -> Demos.wallSit()
            has(n, "sissy") -> Demos.sissy()
            has(n, "hack") && eq != Eq.BARBELL -> Demos.hackSquat()
            has(n, "pendulo", "pendulum") -> Demos.hackSquat(pendulum = true)
            has(n, "cinto", "belt") -> Demos.squat(eq, Load.BELT)
            has(n, "lateral") -> Demos.lunge(eq, Lunge.LATERAL)
            has(n, "salto", "jump") -> Demos.squat(Eq.NONE, Load.NONE, jump = true, depth = 0.52f, sumo = has(n, "sapo", "frog"))
            has(n, "landmine") -> Demos.squat(Eq.BARBELL, Load.GOBLET, landmine = true)
            has(n, "empurrada", "and press") -> Demos.squat(Eq.DUMBBELL, Load.FRONT, press = true)
            has(n, "sumo") -> Demos.squat(eq, if (eq == Eq.BARBELL) Load.BACK else if (eq == Eq.NONE) Load.NONE else Load.SIDES, sumo = true)
            has(n, "goblet") -> Demos.squat(if (eq == Eq.KETTLEBELL) eq else Eq.DUMBBELL, Load.GOBLET)
            has(n, "frontal", "front squat") -> Demos.squat(bar, Load.FRONT)
            has(n, "zercher") -> Demos.squat(bar, Load.ZERCHER)
            has(n, "acima da cabeca", "overhead") -> Demos.squat(bar, Load.OVERHEAD)
            has(n, "caixa", "box") -> Demos.squat(bar, Load.BACK, depth = 0.55f, box = true)
            eq == Eq.MACHINE -> Demos.hackSquat()
            eq == Eq.STRAPS || eq == Eq.CABLE || has(n, "peso do corpo", "bodyweight", "agachamento com remada") -> Demos.squat(eq, Load.NONE)
            eq == Eq.DUMBBELL || eq == Eq.KETTLEBELL -> Demos.squat(eq, Load.SIDES)
            else -> Demos.squat(bar, Load.BACK, depth = if (has(n, "profundo", "full")) 0.37f else 0.43f)
        }
    }

    private fun chest(n: String, eq: Eq): Demo? {
        val incline = if (has(n, "inclinado", "incline")) 38f else 0f
        val decline = has(n, "declinado", "decline")
        return when {
            has(n, "crucifixo inverso", "reverse fly", "rear delt", "voador invertido", "pullapart", "pull apart") -> null
            has(n, "supino", "jm press", "bench press", "chest press", "floor press", "hex press", "squeeze press", "plate press", "plate squeeze", "svend") -> when {
                has(n, "svend", "plate press", "plate squeeze", "com anilha") -> Demos.standingPress(Eq.PLATE)
                has(n, "supino em pe") || (eq == Eq.BAND && !has(n, "reto")) -> Demos.standingPress(eq)
                has(n, "supino fechado", "close grip", "jm ", "pegada fechada") -> Demos.benchPress(eq, incline, Grip.NARROW)
                has(n, "hexagonal", "hex press", "halteres unidos", "squeeze") -> Demos.benchPress(Eq.DUMBBELL, touching = true)
                has(n, "no chao", "floor press") -> Demos.benchPress(eq, floor = true)
                has(n, "sentado", "seated") || eq == Eq.MACHINE -> Demos.chestPressMachine(incline > 0f)
                has(n, "chest press") && eq == Eq.NONE -> Demos.chestPressMachine(incline > 0f)
                decline -> Demos.declinePress(eq)
                else -> Demos.benchPress(eq, incline, if (has(n, "aberta", "wide")) Grip.WIDE else Grip.NORMAL, feetUp = has(n, "pes elevados", "feet up"))
            }
            has(n, "peck", "pec deck", "voador", "butterfly") -> Demos.pecDeck()
            has(n, "crossover", "cross over") -> Demos.crossover(if (has(n, "baixa", "low")) 0.15f else if (has(n, "media", " mid")) 1.35f else 2.0f, single = has(n, "unilateral", "single"))
            has(n, "crucifixo", " fly", "flye") -> when {
                eq == Eq.CABLE -> Demos.crossover(1.1f, seated = has(n, "sentado", "seated"))
                eq == Eq.MACHINE -> Demos.pecDeck()
                eq == Eq.STRAPS -> Demos.pushUp(PushUp.RINGS)
                decline -> Demos.declinePress(Eq.DUMBBELL, fly = true)
                else -> Demos.fly(incline, eq)
            }
            has(n, "parada de mao", "handstand") -> Demos.handstand(push = has(n, "flexao", "push"))
            has(n, "pike") -> Demos.pikePushUp()
            has(n, "flexao", "push up", "push-up", "pushup") -> Demos.pushUp(
                when {
                    has(n, "diamante", "diamond") -> PushUp.DIAMOND
                    has(n, "fechada", "close") -> PushUp.CLOSE
                    has(n, "joelho", "ajoelhado", "knee") -> PushUp.KNEES
                    has(n, "inclinada", "incline") -> PushUp.INCLINE
                    decline || has(n, "declinada") -> PushUp.DECLINE
                    has(n, "um braco", "one arm") -> PushUp.ONE_ARM
                    has(n, "argolas", "ring") -> PushUp.RINGS
                    else -> PushUp.NORMAL
                },
            )
            has(n, "triceps no banco", "bench dip", "banco triceps", "mergulho no banco") -> Demos.benchDip(floor = false)
            has(n, "triceps no chao", "floor triceps dip") -> Demos.benchDip(floor = true)
            has(n, "paralelas sentado", "seated dip") -> Demos.seatedDip()
            (has(n, "paralela", " dip", "mergulho")) -> Demos.dips(chest = !has(n, "triceps"), rings = has(n, "argolas", "ring "))
            else -> null
        }
    }

    private fun back(n: String, eq: Eq): Demo? {
        val one = has(n, "unilateral", "single arm", "one arm", "serrote")
        return when {
            has(n, "alavanca frontal", "front lever") -> null
            has(n, "suspensao na barra", "dead hang") -> Demos.pullUp(hang = true)
            has(n, "barra fixa", "pull up", "pull-up", "pullup", "chin up", "chin-up", "graviton", "muscle up") -> Demos.pullUp(
                supinated = has(n, "supinada", "chin"), wide = has(n, "aberta", "wide"), rings = has(n, "argolas", "ring "), scap = has(n, "escapular", "scapular"),
            )
            has(n, "bracos estendidos", "straight arm", "extensao de ombros", "shoulder extension") -> Demos.straightArmPulldown(rope = has(n, "corda", "rope"))
            has(n, "pullover") -> Demos.pullover()
            has(n, "puxada", "pulldown", "pull down", "vertical traction", "high row") -> Demos.pulldown(
                narrow = has(n, "fechad", "close", "neutra", "triangulo"), supinated = has(n, "supinada", "reverse grip"), single = one,
                machine = eq == Eq.MACHINE, band = eq == Eq.BAND,
            )
            has(n, "remada alta", "upright") -> Demos.uprightRow(eq)
            has(n, "remada invertida", "inverted row") -> Demos.invertedRow(straps = false)
            has(n, "remada renegada", "renegade") -> Demos.plankHold(4)
            has(n, "cavalinho", "t bar", "t-bar", "landmine row", "remada na barra landmine", "meadows") -> Demos.tBarRow()
            has(n, "remada", " row ", " rows ", "low row") -> when {
                eq == Eq.STRAPS -> Demos.invertedRow(straps = true)
                has(n, "banco inclinado", "chest supported", "apoiad") -> Demos.chestSupportedRow(0)
                eq == Eq.MACHINE || has(n, "articulada", "iso-lateral") -> Demos.seatedRow(machine = true, wide = has(n, "aberta", "wide"))
                has(n, "baixa", "seated", "sentad") || eq == Eq.CABLE -> Demos.seatedRow(wide = has(n, "aberta", "wide"), single = one)
                one || n.trim() == "dumbbell row" -> Demos.oneArmRow(eq)
                has(n, "pendlay") -> Demos.row(eq, pitch = 74f, floorStart = true)
                else -> Demos.row(eq, supinated = has(n, "supinada", "reverse grip"))
            }
            has(n, "extensao lombar", "back extension", "hiperextensao", "hyperextension", "super-homem", "superman") ->
                Demos.backExtension(if (has(n, "super")) 2 else if (eq == Eq.MACHINE) 1 else 0)
            has(n, "encolhimento", "shrug") -> Demos.shrug(eq)
            else -> null
        }
    }

    private fun shoulders(n: String, eq: Eq): Demo? {
        val one = has(n, "unilateral", "single arm", "one arm")
        return when {
            has(n, "desenvolvimento", "overhead press", "shoulder press", "military", "militar", "arnold", "push press") -> Demos.overheadPress(
                eq.takeIf { it != Eq.PLATE && it != Eq.STRAPS } ?: Eq.BARBELL,
                seated = has(n, "sentado", "seated") || !has(n, "em pe", "standing", "overhead press") && (eq == Eq.MACHINE || eq == Eq.DUMBBELL),
                arnold = has(n, "arnold"), push = has(n, "impulso", "push press"),
            )
            has(n, "crucifixo inverso", "reverse fly", "rear delt", "voador invertido", "pullapart", "pull apart") ->
                if (has(n, "no banco", "chest supported")) Demos.chestSupportedRow(1) else Demos.reverseFly(eq, single = one)
            has(n, "elevacao em y", " y raise") -> Demos.chestSupportedRow(2)
            has(n, "elevacao lateral", "lateral raise") -> Demos.lateralRaise(if (eq == Eq.PLATE || eq == Eq.BARBELL || eq == Eq.STRAPS || eq == Eq.SMITH) Eq.DUMBBELL else eq, single = one, seated = has(n, "sentado", "seated"))
            has(n, "elevacao frontal", "front raise", "overhead plate raise") -> Demos.frontRaise(eq, overhead = has(n, "acima da cabeca", "overhead"))
            else -> null
        }
    }

    private fun arms(n: String, eq: Eq): Demo? {
        val one = has(n, "unilateral", "single arm", "one-arm", "one arm")
        return when {
            has(n, "rolo de punho", "wrist roller") -> null
            has(n, "punho", "wrist") -> Demos.wristCurl(reverse = has(n, "inversa", "extension", "reverse"), behind = has(n, "por tras", "behind"))
            has(n, "triceps", " tricep ", "pushdown", "pressdown", "skull", "kickback") -> when {
                has(n, "testa", "skull", "lying triceps") -> Demos.skullCrusher(eq)
                has(n, "coice", "kickback") -> Demos.kickback(cable = eq == Eq.CABLE)
                has(n, "suspensao", "suspension") -> Demos.strapsTriceps()
                has(n, "frances", "overhead", "acima") || (has(n, "extension") && !has(n, "cross") && (eq != Eq.MACHINE)) ->
                    Demos.overheadExtension(eq.takeIf { it == Eq.BARBELL || it == Eq.CABLE } ?: Eq.DUMBBELL, single = one)
                else -> Demos.pushdown(rope = has(n, "corda", "rope"), single = one, band = eq == Eq.BAND)
            }
            has(n, "scott", "preacher") -> Demos.preacherCurl(eq)
            has(n, "spider") -> Demos.preacherCurl(eq, spider = true)
            has(n, "concentrada", "concentration") -> Demos.concentrationCurl()
            has(n, "banco inclinado", "incline curl") -> Demos.inclineCurl()
            has(n, "polia alta", "overhead curl") -> Demos.highCableCurl()
            has(n, "rosca", " curl", "biceps") -> Demos.curl(
                eq,
                when {
                    has(n, "martelo", "hammer", "pinwheel") || (has(n, "corda", "rope")) -> Curl.HAMMER
                    has(n, "zottman") -> Curl.ZOTTMAN
                    has(n, "inversa", "reverse") -> Curl.REVERSE
                    else -> Curl.SUPINE
                },
                single = one, alternate = has(n, "alternada", "alternate"), cross = has(n, "cruzada", "cross body", "pinwheel"),
                behind = has(n, "por tras", "behind"), drag = has(n, "arrastada", "drag"),
            )
            else -> null
        }
    }

    private fun cardio(n: String): Demo? = when {
        has(n, "bicicleta de ar", "air bike", "assault") -> Demos.bike(air = true)
        has(n, "bicicleta", "bike", "cycling", "spinning", "ergometr") -> Demos.bike()
        has(n, "remo ", "rowing") -> Demos.rower()
        has(n, "eliptico", "elliptical", "transport") -> Demos.walk(elliptical = true)
        has(n, "escada", "stair") -> Demos.walk(stairs = true)
        has(n, "esteira", "treadmill") -> Demos.walk(run = true, treadmill = true)
        has(n, "joelhos altos", "high knee") -> Demos.walk(run = true, high = true)
        has(n, "corrida", "running", "sprint") -> Demos.walk(run = true)
        has(n, "caminhada", "walking", "hiking") -> Demos.walk()
        else -> null
    }
}
