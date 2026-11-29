package com.hiago.forja.data

import java.text.Normalizer

/** Adivinha o grupo muscular pelo nome do exercício (português ou inglês). */
object MuscleGuess {
    private val rules: List<Pair<String, List<String>>> = listOf(
        "Ombros" to listOf("crucifixo inverso", "reverse fly", "rear delt", "face pull", "encolhimento", "shrug"),
        "Pernas" to listOf("elevacao pelvica", "hip thrust", "glute", "gluteo", "calf", "panturrilha", "abduc", "aduc", "abdutora", "adutora"),
        "Abdômen" to listOf("crunch", "abdominal", "plank", "prancha", "sit up", "leg raise", "elevacao de pernas", "ab wheel", "russian twist", "obliqu", "abdomen"),
        "Pernas" to listOf("agachamento", "squat", "leg ", "lunge", "afundo", "stiff", "romanian", "rdl", "terra romeno", "bulgaro", "bulgarian", "hack", "flexora", "extensora", "step up", "cadeira", "mesa flexora"),
        "Tríceps" to listOf("triceps", "skull", "testa", "frances", "supino fechado", "close grip", "dip", "paralela", "kickback", "coice"),
        "Bíceps" to listOf("rosca", "curl", "biceps"),
        "Costas" to listOf("deadlift", "levantamento terra", "row", "remada", "pulldown", "puxada", "pull up", "pull-up", "chin up", "barra fixa", "lat ", "pullover", "back extension", "hiperextensao", "graviton"),
        "Peito" to listOf("supino", "bench", "chest", "peito", "crucifixo", "fly", "crossover", "peck", "pec ", "push up", "flexao", "chest press"),
        "Ombros" to listOf("shoulder", "ombro", "overhead press", "desenvolvimento", "military", "lateral", "elevacao", "raise", "arnold", "upright"),
        "Cardio" to listOf("esteira", "treadmill", "bike", "bicicleta", "eliptico", "elliptical", "running", "corrida", "cardio", "escada", "stair"),
    )

    fun normalize(s: String): String =
        Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")

    fun guess(name: String): String {
        val n = " " + normalize(name) + " "
        for ((group, keys) in rules) if (keys.any { n.contains(it) }) return group
        return "Outros"
    }
}
