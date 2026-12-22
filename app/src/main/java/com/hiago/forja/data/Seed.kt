package com.hiago.forja.data

/** Exercícios que já vêm no app. Dá para renomear, apagar ou criar novos. */
object Seed {
    private val base = listOf(
        "Peito" to listOf("Supino reto (barra)", "Supino reto (halteres)", "Supino inclinado (barra)", "Supino inclinado (halteres)", "Supino declinado (barra)", "Crucifixo (halteres)", "Crossover (polia)", "Voador (peck deck)", "Flexão de braço", "Paralelas (peito)"),
        "Costas" to listOf("Barra fixa", "Puxada frontal (polia)", "Remada curvada (barra)", "Remada unilateral (halter)", "Remada baixa (polia)", "Remada cavalinho", "Pulldown braços estendidos", "Levantamento terra"),
        "Ombros" to listOf("Desenvolvimento (barra)", "Desenvolvimento (halteres)", "Elevação lateral (halteres)", "Elevação lateral (polia)", "Elevação frontal", "Crucifixo inverso", "Face pull", "Encolhimento (halteres)"),
        "Bíceps" to listOf("Rosca direta (barra)", "Rosca alternada (halteres)", "Rosca martelo", "Rosca Scott", "Rosca na polia"),
        "Tríceps" to listOf("Tríceps pulley (corda)", "Tríceps testa", "Tríceps francês", "Supino fechado", "Paralelas (tríceps)"),
        "Pernas" to listOf("Agachamento livre", "Agachamento frontal", "Leg press 45°", "Cadeira extensora", "Mesa flexora", "Cadeira flexora", "Stiff", "Afundo (halteres)", "Agachamento búlgaro", "Agachamento hack", "Elevação pélvica", "Cadeira abdutora", "Cadeira adutora", "Panturrilha em pé", "Panturrilha sentado"),
        "Abdômen" to listOf("Abdominal supra", "Prancha", "Elevação de pernas", "Abdominal na polia"),
        "Cardio" to listOf("Esteira", "Bicicleta", "Elíptico"),
    )

    val muscleGroups = base.map { it.first } + "Outros"

    val exercises: List<Exercise> = base.flatMap { (group, names) ->
        names.map { Exercise(name = it, muscleGroup = group) }
    }
}
