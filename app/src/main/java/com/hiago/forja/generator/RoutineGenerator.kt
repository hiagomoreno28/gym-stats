package com.hiago.forja.generator

import java.text.Normalizer

/**
 * Gerador de rotinas: monta uma divisão de treino a partir do objetivo, dias por semana,
 * tempo disponível e equipamento. Prefere os exercícios que você já faz (pelo histórico).
 * Lógica pura, sem banco de dados, para dar para testar fácil.
 */
object RoutineGenerator {

    enum class Goal(val label: String, val hint: String) {
        HYPERTROPHY("Hipertrofia", "Ganhar massa muscular: 8 a 12 repetições"),
        STRENGTH("Força", "Ficar mais forte: cargas altas, 3 a 6 repetições nos básicos"),
        ENDURANCE("Definição", "Mais repetições e ritmo: 12 a 15 repetições"),
    }

    enum class Equip(val label: String) { GYM("Academia completa"), DUMBBELLS("Só halteres"), BODY("Peso do corpo") }

    enum class Time(val label: String, val exercises: Int) { XSHORT("30 min", 4), SHORT("45 min", 5), MEDIUM("1 hora", 6), LONG("1h15+", 7) }

    enum class Level(val label: String, val hint: String) {
        BEGINNER("Iniciante", "Menos exercícios e séries, foco em aprender o movimento"),
        INTERMEDIATE("Intermediário", "Volume padrão para quem já treina há alguns meses"),
        ADVANCED("Avançado", "Mais séries nos exercícios principais"),
    }

    enum class Rest(val label: String, val hint: String, val compound: Int, val isolation: Int) {
        SHORT("Curto", "60s nos básicos, 45s nos isolados", 60, 45),
        MEDIUM("Médio", "2 min nos básicos, 75s nos isolados", 120, 75),
        LONG("Longo", "3 min nos básicos, 90s nos isolados", 180, 90),
    }

    enum class Variety(val label: String, val hint: String) {
        CONSTANT("Constante", "Mesmos exercícios nos dias repetidos, bom para medir progresso"),
        VARIED("Variada", "Exercícios diferentes nos dias repetidos do mesmo tipo"),
    }

    enum class Injury(val label: String, val avoid: List<String>) {
        SHOULDER("Ombro", listOf("desenvolvimento (barra)", "desenvolvimento (smith", "desenvolvimento em pe", "desenvolvimento sentado (barra", "desenvolvimento sentado (halter", "triceps no banco", "triceps no chao", "overhead press", "military", "militar", "paralela", " dip", "remada alta", "upright", "flexao pike", "pike")),
        KNEE("Joelho", listOf("agachamento livre", "back squat", "agachamento frontal", "afundo", "passada", "lunge", "bulgaro", "cadeira extensora", "leg extension", "pendulo", "hack")),
        LOWER_BACK("Lombar", listOf("levantamento terra", "deadlift", "remada curvada", "bent over", "agachamento livre", "back squat", "stiff", "bom dia", "good morning", "desenvolvimento (barra)")),
        ELBOW("Cotovelo", listOf("triceps testa", "skull", "frances", "overhead triceps", "paralela", " dip", "triceps no banco", "triceps no chao", "diamante")),
        WRIST("Punho", listOf("flexao de braco", "flexao declinada", "flexao diamante", "parada de mao", "push up", "rosca direta", "barbell curl", "agachamento frontal", "front squat")),
    }

    enum class Focus(val label: String, val patterns: List<Pattern>) {
        NONE("Equilibrado", emptyList()),
        CHEST("Peito", listOf(Pattern.INCLINE_PRESS, Pattern.CHEST_FLY)),
        BACK("Costas", listOf(Pattern.VERT_PULL, Pattern.ROW)),
        SHOULDERS("Ombros", listOf(Pattern.LATERAL, Pattern.REAR_DELT)),
        ARMS("Braços", listOf(Pattern.BICEPS, Pattern.TRICEPS)),
        LEGS("Pernas", listOf(Pattern.KNEE_EXT, Pattern.KNEE_FLEX)),
        GLUTES("Glúteos", listOf(Pattern.GLUTE, Pattern.LUNGE)),
    }

    /** Tipos de movimento. [compound] = multiarticular (vem primeiro, menos repetições). */
    enum class Pattern(val group: String, val compound: Boolean) {
        SQUAT("Pernas", true), LEG_PRESS("Pernas", true), HINGE("Pernas", true), LUNGE("Pernas", true),
        KNEE_EXT("Pernas", false), KNEE_FLEX("Pernas", false), GLUTE("Pernas", false), CALF("Pernas", false),
        CHEST_PRESS("Peito", true), INCLINE_PRESS("Peito", true), CHEST_FLY("Peito", false),
        VERT_PULL("Costas", true), ROW("Costas", true),
        SHOULDER_PRESS("Ombros", true), LATERAL("Ombros", false), REAR_DELT("Ombros", false),
        BICEPS("Bíceps", false), TRICEPS("Tríceps", false), CORE("Abdômen", false),
    }

    /** Opção de exercício para um movimento. [keys] já normalizadas; [not] exclui nomes parecidos. */
    class Option(val name: String, val pattern: Pattern, val equip: Set<Equip>, val keys: List<String>, val not: List<String> = emptyList())

    private val G = setOf(Equip.GYM)
    private val GD = setOf(Equip.GYM, Equip.DUMBBELLS)
    private val ALL = setOf(Equip.GYM, Equip.DUMBBELLS, Equip.BODY)
    private val DB = setOf(Equip.GYM, Equip.DUMBBELLS)
    private val GB = setOf(Equip.GYM, Equip.BODY)

    private fun o(name: String, p: Pattern, e: Set<Equip>, keys: List<String>, not: List<String> = emptyList()) = Option(name, p, e, keys, not)

    /** Catálogo em ordem de preferência dentro de cada movimento. */
    val options: List<Option> = listOf(
        o("Agachamento livre", Pattern.SQUAT, G, listOf("agachamento livre", "agachamento na caixa", "agachamento com pausa", "agachamento sumo (barra", "back squat", "squat (barbell)"), listOf("frontal", "front", "bulgaro", "goblet", "smith", "hack")),
        o("Agachamento hack", Pattern.SQUAT, G, listOf("hack", "pendulo", "pendulum")),
        o("Agachamento goblet (halter)", Pattern.SQUAT, DB, listOf("goblet")),
        o("Agachamento (peso do corpo)", Pattern.SQUAT, setOf(Equip.BODY), listOf("agachamento (peso do corpo)", "air squat", "bodyweight squat")),
        o("Agachamento frontal", Pattern.SQUAT, G, listOf("agachamento frontal", "front squat")),
        o("Leg press 45°", Pattern.LEG_PRESS, G, listOf("leg press", "leg 45"), listOf("panturrilha")),
        o("Agachamento búlgaro", Pattern.LEG_PRESS, ALL, listOf("bulgaro", "bulgarian")),
        o("Stiff", Pattern.HINGE, GD, listOf("stiff", "romanian", "rdl", "terra romeno")),
        o("Levantamento terra", Pattern.HINGE, G, listOf("levantamento terra", "deadlift"), listOf("romeno", "romanian", "stiff")),
        o("Ponte de glúteo", Pattern.HINGE, setOf(Equip.BODY), listOf("ponte de gluteo", "glute bridge")),
        o("Afundo (halteres)", Pattern.LUNGE, ALL, listOf("afundo", "lunge", "passada", "avanco"), listOf("bulgaro")),
        o("Agachamento búlgaro", Pattern.LUNGE, ALL, listOf("bulgaro", "bulgarian")),
        o("Cadeira extensora", Pattern.KNEE_EXT, G, listOf("extensora", "leg extension")),
        o("Afundo (halteres)", Pattern.KNEE_EXT, setOf(Equip.DUMBBELLS, Equip.BODY), listOf("afundo", "lunge", "passada"), listOf("bulgaro")),
        o("Mesa flexora", Pattern.KNEE_FLEX, G, listOf("mesa flexora", "lying leg curl", "flexora deitad")),
        o("Cadeira flexora", Pattern.KNEE_FLEX, G, listOf("cadeira flexora", "seated leg curl", "flexora sentad")),
        o("Stiff (halteres)", Pattern.KNEE_FLEX, setOf(Equip.DUMBBELLS), listOf("stiff", "terra romeno", "romanian", "rdl")),
        o("Ponte de glúteo unilateral", Pattern.KNEE_FLEX, setOf(Equip.BODY), listOf("ponte de gluteo unilateral", "single leg glute bridge")),
        o("Elevação pélvica", Pattern.GLUTE, ALL, listOf("elevacao pelvica", "hip thrust")),
        o("Cadeira abdutora", Pattern.GLUTE, G, listOf("abdutora", "abduc")),
        o("Panturrilha em pé", Pattern.CALF, ALL, listOf("panturrilha em pe", "standing calf", "calf raise"), listOf("sentad", "seated")),
        o("Panturrilha sentado", Pattern.CALF, G, listOf("panturrilha sentad", "seated calf")),

        o("Supino reto (barra)", Pattern.CHEST_PRESS, G, listOf("supino reto", "bench press"), listOf("inclin", "declin", "fechad", "close", "halter", "dumbbell")),
        o("Supino reto (halteres)", Pattern.CHEST_PRESS, DB, listOf("supino reto (halter", "dumbbell bench", "bench press (dumbbell)")),
        o("Supino máquina", Pattern.CHEST_PRESS, G, listOf("supino maquina", "chest press", "supino sentado", "supino articulado")),
        o("Flexão de braço", Pattern.CHEST_PRESS, setOf(Equip.BODY), listOf("flexao de braco", "push up", "push-up", "pushup"), listOf("diamante", "pike")),
        o("Supino inclinado (halteres)", Pattern.INCLINE_PRESS, DB, listOf("supino inclinado (halter", "incline bench press (dumbbell)", "incline dumbbell")),
        o("Supino inclinado (barra)", Pattern.INCLINE_PRESS, G, listOf("supino inclinado", "incline bench press"), listOf("halter", "dumbbell")),
        o("Flexão declinada (pés elevados)", Pattern.INCLINE_PRESS, setOf(Equip.BODY), listOf("flexao declinada", "decline push")),
        o("Crucifixo (halteres)", Pattern.CHEST_FLY, DB, listOf("crucifixo (halter", "dumbbell fly", "chest fly (dumbbell)"), listOf("inverso", "reverse")),
        o("Crossover (polia)", Pattern.CHEST_FLY, G, listOf("crossover", "cross over", "cable fly")),
        o("Voador (peck deck)", Pattern.CHEST_FLY, G, listOf("peck", "pec deck", "voador"), listOf("invert", "reverse")),
        o("Flexão de braço aberta", Pattern.CHEST_FLY, setOf(Equip.BODY), listOf("flexao de braco aberta", "wide push")),

        o("Puxada frontal (polia)", Pattern.VERT_PULL, G, listOf("puxada", "lat pulldown", "pulldown"), listOf("bracos estendidos", "straight arm")),
        o("Barra fixa", Pattern.VERT_PULL, GB, listOf("barra fixa", "pull up", "pull-up", "chin up", "chin-up")),
        o("Pullover (halter)", Pattern.VERT_PULL, setOf(Equip.DUMBBELLS), listOf("pullover")),
        o("Remada curvada (barra)", Pattern.ROW, G, listOf("remada curvada", "bent over row"), listOf("halter", "dumbbell")),
        o("Remada baixa (polia)", Pattern.ROW, G, listOf("remada baixa", "seated cable row", "seated row", "remada sentad")),
        o("Remada unilateral (halter)", Pattern.ROW, DB, listOf("remada unilateral", "serrote", "dumbbell row", "one arm row")),
        o("Remada cavalinho", Pattern.ROW, G, listOf("cavalinho", "t bar", "t-bar")),
        o("Remada invertida", Pattern.ROW, setOf(Equip.BODY), listOf("remada invertida", "inverted row", "australian")),

        o("Desenvolvimento (halteres)", Pattern.SHOULDER_PRESS, DB, listOf("desenvolvimento (halter", "shoulder press (dumbbell)", "dumbbell shoulder press", "arnold")),
        o("Desenvolvimento (barra)", Pattern.SHOULDER_PRESS, G, listOf("desenvolvimento", "overhead press", "military", "militar", "shoulder press"), listOf("halter", "dumbbell")),
        o("Flexão pike", Pattern.SHOULDER_PRESS, setOf(Equip.BODY), listOf("pike")),
        o("Elevação lateral (halteres)", Pattern.LATERAL, DB, listOf("elevacao lateral", "lateral raise"), listOf("polia", "cable", "maquina", "machine")),
        o("Elevação lateral (polia)", Pattern.LATERAL, G, listOf("elevacao lateral (polia", "elevacao lateral unilateral (polia", "cable lateral", "lateral raise (cable)")),
        o("Elevação lateral (garrafa ou mochila)", Pattern.LATERAL, setOf(Equip.BODY), listOf("elevacao lateral (garrafa")),
        o("Face pull", Pattern.REAR_DELT, G, listOf("face pull")),
        o("Crucifixo inverso", Pattern.REAR_DELT, DB, listOf("crucifixo inverso", "reverse fly", "rear delt", "voador invertido")),
        o("Y no chão (deitado)", Pattern.REAR_DELT, setOf(Equip.BODY), listOf("y no chao", "prone y")),

        o("Rosca direta (barra)", Pattern.BICEPS, G, listOf("rosca direta", "barbell curl", "bicep curl (barbell)"), listOf("halter", "dumbbell")),
        o("Rosca alternada (halteres)", Pattern.BICEPS, DB, listOf("rosca alternada", "dumbbell curl", "bicep curl (dumbbell)")),
        o("Rosca martelo", Pattern.BICEPS, DB, listOf("martelo", "hammer curl")),
        o("Rosca Scott", Pattern.BICEPS, G, listOf("scott", "preacher")),
        o("Rosca na polia", Pattern.BICEPS, G, listOf("rosca na polia", "cable curl")),
        o("Barra fixa supinada", Pattern.BICEPS, setOf(Equip.BODY), listOf("barra fixa supinada", "chin-up (pegada", "chin up")),
        o("Tríceps pulley (corda)", Pattern.TRICEPS, G, listOf("triceps pulley", "pushdown", "triceps corda", "rope")),
        o("Tríceps testa", Pattern.TRICEPS, G, listOf("triceps testa", "skull", "lying triceps")),
        o("Tríceps francês", Pattern.TRICEPS, DB, listOf("frances", "overhead triceps", "overhead extension")),
        o("Paralelas (tríceps)", Pattern.TRICEPS, GB, listOf("paralela", "triceps no banco", "triceps no chao", " dip", "dips")),
        o("Flexão diamante", Pattern.TRICEPS, setOf(Equip.BODY), listOf("diamante", "diamond")),
        o("Abdominal supra", Pattern.CORE, ALL, listOf("abdominal supra", "abdominal infra", "abdominal declinado", "abdominal bicicleta", "abdominal obliquo", "abdominal (maquina", "crunch"), listOf("polia", "cable")),
        o("Prancha", Pattern.CORE, ALL, listOf("prancha", "plank")),
        o("Elevação de pernas", Pattern.CORE, ALL, listOf("elevacao de pernas", "elevacao de joelhos", "leg raise", "knee raise")),
        o("Abdominal na polia", Pattern.CORE, G, listOf("abdominal na polia", "cable crunch")),
    )

    // ---------------- divisões ----------------
    class DayTemplate(val title: String, val subtitle: String, val slots: List<Pattern>)

    private fun day(title: String, subtitle: String, vararg s: Pattern) = DayTemplate(title, subtitle, s.toList())

    private val fullA = day("Corpo todo A", "Agachamento, empurrar e puxar", Pattern.SQUAT, Pattern.CHEST_PRESS, Pattern.ROW, Pattern.SHOULDER_PRESS, Pattern.KNEE_FLEX, Pattern.BICEPS, Pattern.TRICEPS, Pattern.CORE)
    private val fullB = day("Corpo todo B", "Posterior, puxada e inclinado", Pattern.HINGE, Pattern.VERT_PULL, Pattern.INCLINE_PRESS, Pattern.LEG_PRESS, Pattern.LATERAL, Pattern.CALF, Pattern.TRICEPS, Pattern.CORE)
    private val fullC = day("Corpo todo C", "Unilateral e acessórios", Pattern.LUNGE, Pattern.CHEST_PRESS, Pattern.VERT_PULL, Pattern.GLUTE, Pattern.REAR_DELT, Pattern.BICEPS, Pattern.LATERAL, Pattern.CORE)
    private val push = day("Empurrar", "Peito, ombros e tríceps", Pattern.CHEST_PRESS, Pattern.SHOULDER_PRESS, Pattern.INCLINE_PRESS, Pattern.LATERAL, Pattern.CHEST_FLY, Pattern.TRICEPS, Pattern.TRICEPS)
    private val pull = day("Puxar", "Costas, posterior de ombro e bíceps", Pattern.VERT_PULL, Pattern.ROW, Pattern.ROW, Pattern.REAR_DELT, Pattern.BICEPS, Pattern.BICEPS, Pattern.CORE)
    private val legs = day("Pernas", "Quadríceps, posteriores, glúteos e panturrilha", Pattern.SQUAT, Pattern.HINGE, Pattern.LEG_PRESS, Pattern.KNEE_EXT, Pattern.KNEE_FLEX, Pattern.CALF, Pattern.CORE)
    private val upper = day("Superior", "Peito, costas, ombros e braços", Pattern.CHEST_PRESS, Pattern.ROW, Pattern.SHOULDER_PRESS, Pattern.VERT_PULL, Pattern.LATERAL, Pattern.BICEPS, Pattern.TRICEPS)
    private val lower = day("Inferior", "Pernas, glúteos e abdômen", Pattern.SQUAT, Pattern.HINGE, Pattern.LUNGE, Pattern.KNEE_FLEX, Pattern.KNEE_EXT, Pattern.CALF, Pattern.CORE)
    private val chestTri = day("Peito e tríceps", "", Pattern.CHEST_PRESS, Pattern.INCLINE_PRESS, Pattern.CHEST_FLY, Pattern.CHEST_FLY, Pattern.TRICEPS, Pattern.TRICEPS, Pattern.TRICEPS)
    private val backBi = day("Costas e bíceps", "", Pattern.VERT_PULL, Pattern.ROW, Pattern.ROW, Pattern.VERT_PULL, Pattern.BICEPS, Pattern.BICEPS, Pattern.BICEPS)
    private val shouldersCore = day("Ombros e abdômen", "", Pattern.SHOULDER_PRESS, Pattern.LATERAL, Pattern.REAR_DELT, Pattern.LATERAL, Pattern.REAR_DELT, Pattern.CORE, Pattern.CORE)
    private val chest = day("Peito", "", Pattern.CHEST_PRESS, Pattern.INCLINE_PRESS, Pattern.CHEST_FLY, Pattern.CHEST_PRESS, Pattern.CHEST_FLY, Pattern.CORE, Pattern.CORE)
    private val back = day("Costas", "", Pattern.VERT_PULL, Pattern.ROW, Pattern.ROW, Pattern.VERT_PULL, Pattern.REAR_DELT, Pattern.HINGE, Pattern.CORE)
    private val shoulders = day("Ombros", "", Pattern.SHOULDER_PRESS, Pattern.LATERAL, Pattern.REAR_DELT, Pattern.LATERAL, Pattern.SHOULDER_PRESS, Pattern.REAR_DELT, Pattern.CORE)
    private val arms = day("Braços", "", Pattern.BICEPS, Pattern.TRICEPS, Pattern.BICEPS, Pattern.TRICEPS, Pattern.BICEPS, Pattern.TRICEPS, Pattern.CORE)

    class Split(val label: String, val hint: String, val days: List<DayTemplate>)

    fun splitsFor(days: Int): List<Split> = when (days) {
        2 -> listOf(Split("Corpo todo A/B", "Cada treino trabalha o corpo inteiro", listOf(fullA, fullB)))
        3 -> listOf(
            Split("Corpo todo A/B/C", "Ótimo para frequência alta em cada músculo", listOf(fullA, fullB, fullC)),
            Split("Empurrar / Puxar / Pernas", "Clássico PPL", listOf(push, pull, legs)),
        )
        4 -> listOf(
            Split("Superior / Inferior", "Cada músculo duas vezes por semana", listOf(upper, lower, upper, lower)),
            Split("ABCD", "Peito/tríceps, costas/bíceps, pernas, ombros", listOf(chestTri, backBi, legs, shouldersCore)),
        )
        5 -> listOf(
            Split("PPL + Superior/Inferior", "Mistura volume e frequência", listOf(push, pull, legs, upper, lower)),
            Split("ABCDE", "Um grupo por dia", listOf(chest, back, legs, shoulders, arms)),
        )
        else -> listOf(Split("PPL 2x", "Empurrar, puxar e pernas duas vezes", listOf(push, pull, legs, push, pull, legs)))
    }

    /** Substitutos quando um movimento não pode ser usado. */
    private val fallback = mapOf(
        Pattern.SQUAT to listOf(Pattern.LEG_PRESS, Pattern.GLUTE),
        Pattern.LUNGE to listOf(Pattern.LEG_PRESS, Pattern.GLUTE),
        Pattern.LEG_PRESS to listOf(Pattern.GLUTE, Pattern.KNEE_FLEX),
        Pattern.KNEE_EXT to listOf(Pattern.GLUTE, Pattern.LEG_PRESS),
        Pattern.HINGE to listOf(Pattern.GLUTE, Pattern.KNEE_FLEX),
        Pattern.KNEE_FLEX to listOf(Pattern.GLUTE),
        Pattern.SHOULDER_PRESS to listOf(Pattern.LATERAL),
        Pattern.CHEST_PRESS to listOf(Pattern.INCLINE_PRESS, Pattern.CHEST_FLY),
        Pattern.INCLINE_PRESS to listOf(Pattern.CHEST_PRESS, Pattern.CHEST_FLY),
        Pattern.TRICEPS to listOf(Pattern.CHEST_PRESS),
        Pattern.ROW to listOf(Pattern.VERT_PULL),
        Pattern.VERT_PULL to listOf(Pattern.ROW),
    )

    // ---------------- resultado ----------------
    /** Exercício do usuário (só o que o gerador precisa). [uses] = quantas séries já fez. */
    class Known(val id: Long, val name: String, val uses: Int)

    /** Escolha possível para uma vaga: um exercício existente ou um que será criado. */
    data class Choice(val name: String, val group: String, val existingId: Long?)

    data class Item(
        val pattern: Pattern?, val choices: List<Choice>, val index: Int, val sets: Int, val reps: String, val warmup: Int,
        val restSeconds: Int? = null,
    ) {
        val choice get() = choices[index % choices.size]
    }

    data class Day(val name: String, val subtitle: String, val items: List<Item>, val tip: String = "")

    /** Dicas do treinador mostradas em cada dia (texto próprio do Forja). */
    val tips = listOf(
        "Desça o peso em 2 a 3 segundos e suba com força. A parte lenta é onde o músculo mais trabalha.",
        "Use a mesma posição de pés, pegada e banco toda vez. Assim dá para comparar as cargas de verdade.",
        "Pare cada série com 1 ou 2 repetições sobrando. Ir até a falha em todo exercício atrapalha a recuperação.",
        "Faça a amplitude completa que for confortável. Dor na articulação é sinal para ajustar, não para insistir.",
        "Anote todas as séries. É com esses números que o Trainer sugere a carga da próxima vez.",
        "Aqueça o primeiro exercício com séries leves subindo a carga aos poucos antes das séries valendo.",
    )

    private fun cardioItem(equip: Equip): Item {
        val c = if (equip == Equip.BODY) Choice("Caminhada", "Cardio", null) else Choice("Esteira", "Cardio", null)
        return Item(null, listOf(c), 0, 1, "10 min", 0)
    }

    data class Input(
        val goal: Goal, val days: Int, val split: Int, val time: Time, val equip: Equip, val focus: Focus,
        val level: Level = Level.INTERMEDIATE,
        val rest: Rest = Rest.MEDIUM,
        val variety: Variety = Variety.VARIED,
        val cardio: Boolean = false,
        /** nomes (normalizados) que nunca devem entrar */
        val excluded: Set<String> = emptySet(),
        val injuries: Set<Injury> = emptySet(),
    )

    fun normalize(s: String): String =
        Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")

    private fun matches(o: Option, name: String): Boolean {
        val n = " " + normalize(name) + " "
        return o.keys.any { n.contains(it) } && o.not.none { n.contains(it) }
    }

    /** Todas as escolhas para um movimento, da melhor para a pior. */
    fun choicesFor(p: Pattern, equip: Equip, known: List<Known>, avoid: (String) -> Boolean = { false }): List<Choice> {
        val opts = options.filter { it.pattern == p && equip in it.equip }
        val out = mutableListOf<Pair<Choice, Int>>()
        val seen = mutableSetOf<String>()
        opts.forEachIndexed { rank, o ->
            val mine = known.filter { matches(o, it.name) }.sortedByDescending { it.uses }
            if (mine.isEmpty()) {
                if (seen.add(normalize(o.name))) out += Choice(o.name, p.group, null) to (rank * 10)
            } else mine.forEach { k ->
                if (seen.add(normalize(k.name))) {
                    // já usou: sobe bastante na lista (quanto mais usa, mais sobe)
                    val bonus = if (k.uses > 0) 1000 + k.uses else 0
                    out += Choice(k.name, p.group, k.id) to (rank * 10 - bonus)
                }
            }
        }
        return out.filter { !avoid(it.first.name) }.sortedBy { it.second }.map { it.first }
    }

    private fun prescription(goal: Goal, level: Level, p: Pattern, position: Int): Triple<Int, String, Int> {
        val base = basePrescription(goal, p, position)
        return when (level) {
            Level.BEGINNER -> Triple(minOf(base.first, 3), base.second, minOf(base.third, 1))
            Level.INTERMEDIATE -> base
            Level.ADVANCED -> Triple(if (p.compound) base.first + 1 else base.first, base.second, base.third)
        }
    }

    private fun basePrescription(goal: Goal, p: Pattern, position: Int): Triple<Int, String, Int> {
        val first = position == 0 && p.compound
        return when (goal) {
            Goal.HYPERTROPHY -> when {
                first -> Triple(4, "6-10", 2)
                p.compound -> Triple(3, "8-12", 0)
                p == Pattern.CORE -> Triple(3, "12-15", 0)
                else -> Triple(3, "10-15", 0)
            }
            Goal.STRENGTH -> when {
                first -> Triple(5, "3-5", 3)
                p.compound && position <= 2 -> Triple(4, "4-6", 1)
                p.compound -> Triple(3, "6-8", 0)
                else -> Triple(3, "8-12", 0)
            }
            Goal.ENDURANCE -> when {
                first -> Triple(3, "10-12", 1)
                p.compound -> Triple(3, "12-15", 0)
                else -> Triple(3, "15-20", 0)
            }
        }
    }

    fun generate(input: Input, known: List<Known>): List<Day> {
        val split = splitsFor(input.days).let { it[input.split.coerceIn(0, it.size - 1)] }
        val count = mutableMapOf<String, Int>()
        val used = mutableMapOf<Pattern, Int>() // quantas vezes cada movimento já apareceu (para variar)
        val letters = "ABCDEFG"
        return split.days.mapIndexed { di, t ->
            val n0 = (input.time.exercises + if (input.level == Level.BEGINNER) -1 else 0).coerceAtLeast(3)
            var slots = t.slots.take(n0)
            // foco: mais um exercício do grupo escolhido nos dias que já treinam esse grupo (ou no corpo todo)
            val extra = input.focus.patterns.firstOrNull { f -> slots.any { it.group == f.group } }
            if (extra != null) {
                val at = slots.indexOfFirst { !it.compound }.let { if (it < 0) slots.size else it }
                slots = slots.take(at) + extra + slots.drop(at)
            }
            val n = (count[t.title] ?: 0) + 1
            count[t.title] = n
            val dayNames = mutableSetOf<String>()
            val items = slots.mapIndexedNotNull { i, p0 ->
                // se o movimento não tem opção (lesão, excluídos, equipamento), tenta um parecido
                for (p in listOf(p0) + (fallback[p0] ?: emptyList())) {
                    val choices = choicesFor(p, input.equip, known) { name ->
                        val nn = " " + normalize(name) + " "
                        normalize(name) in input.excluded || input.injuries.any { inj -> inj.avoid.any { nn.contains(it) } }
                    }.filter { normalize(it.name) !in dayNames }
                    if (choices.isEmpty()) continue
                    val idx = if (input.variety == Variety.VARIED) used[p] ?: 0 else 0
                    used[p] = (used[p] ?: 0) + 1
                    dayNames += normalize(choices[idx % choices.size].name)
                    val (sets, reps, warm) = prescription(input.goal, input.level, p, i)
                    return@mapIndexedNotNull Item(p, choices, idx, sets, reps, warm, if (p.compound) input.rest.compound else input.rest.isolation)
                }
                null
            } + if (input.cardio) listOf(cardioItem(input.equip)) else emptyList()
            val repeated = split.days.count { it.title == t.title } > 1
            val name = "${letters[di]} · ${t.title}" + if (repeated) " ${n}" else ""
            Day(name, t.subtitle.ifBlank { slots.map { it.group }.distinct().joinToString(", ") }, items, tips[(di + t.title.length) % tips.size])
        }
    }
}
