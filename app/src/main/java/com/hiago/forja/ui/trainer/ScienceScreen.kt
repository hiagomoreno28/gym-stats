@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.hiago.forja.ui.trainer

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hiago.forja.ui.components.SectionTitle
import com.hiago.forja.ui.theme.BordaCard

private class Topic(val title: String, val body: String)

private val structure = listOf(
    Topic(
        "Quantas séries por músculo",
        "Para crescer, cada músculo responde bem a algo entre 10 e 20 séries difíceis por semana. Menos que isso ainda dá resultado, " +
            "principalmente para quem está começando. Muito mais que isso tende a atrapalhar a recuperação. A seção Volume semanal " +
            "do Trainer mostra onde o seu programa está em relação a essa faixa. Braços e abdômen recebem trabalho indireto nos " +
            "exercícios grandes, então a faixa deles é menor.",
    ),
    Topic(
        "Com que frequência treinar cada músculo",
        "Treinar cada músculo duas vezes por semana costuma render mais do que uma vez só, com o mesmo total de séries. " +
            "Por isso, com 3 a 4 dias, o Trainer prefere divisões de corpo todo ou superior/inferior. Com 5 ou 6 dias dá para " +
            "separar mais (empurrar, puxar, pernas) e ainda repetir cada grupo.",
    ),
    Topic(
        "Sobrecarga progressiva",
        "O músculo só continua se adaptando se o desafio aumenta aos poucos. O Trainer usa a progressão dupla: dentro da faixa " +
            "de repetições (por exemplo 8 a 12), você tenta fazer uma repetição a mais a cada treino. Quando bate o topo da faixa " +
            "em todas as séries, a carga sobe um degrau e você volta para o começo da faixa. Se ficar muito abaixo, ele sugere " +
            "baixar um pouco a carga para voltar a treinar com boa técnica.",
    ),
    Topic(
        "Consistência e descarga",
        "Repetir os mesmos exercícios por algumas semanas deixa claro se você está evoluindo. A cada 4 semanas o Trainer avisa " +
            "de uma semana de descarga: menos séries e sem ir até a falha, para o corpo se recuperar. Depois de 8 semanas vale " +
            "refazer o programa para variar os estímulos.",
    ),
)

private val details = listOf(
    Topic(
        "Escolher os exercícios certos",
        "Cada treino é montado por padrões de movimento (agachar, dobrar o quadril, empurrar, puxar e isolados) e não por nomes. " +
            "Para cada padrão, o Trainer olha primeiro os exercícios que você já faz, pelo seu histórico, e depois os do catálogo " +
            "que combinam com o seu equipamento. Exercícios excluídos e os que forçam uma região com lesão ficam de fora.",
    ),
    Topic(
        "Como ordenar os exercícios",
        "Os exercícios grandes, que usam várias articulações (agachamento, supino, remada), vêm primeiro, quando você está " +
            "descansado e pode usar mais carga. Os isolados (rosca, elevação lateral, extensora) ficam para o final. " +
            "O primeiro exercício do dia ganha séries de aquecimento.",
    ),
    Topic(
        "Quantas repetições fazer",
        "Para hipertrofia, qualquer faixa entre 5 e 30 repetições funciona se a série for difícil. O Trainer usa 6 a 12 nos " +
            "básicos e 10 a 15 nos isolados, que é um bom equilíbrio entre carga e segurança. Para força, os básicos ficam em " +
            "3 a 6. Para definição, as faixas são mais altas e o descanso mais curto. Termine as séries com 1 ou 2 repetições " +
            "sobrando na maioria das vezes.",
    ),
    Topic(
        "Descanso entre séries",
        "Descansar mais nos exercícios grandes (2 a 3 minutos) ajuda a manter a carga e as repetições nas séries seguintes. " +
            "Nos isolados, 1 minuto a 1 minuto e meio basta. O descanso escolhido nas configurações vira o timer de cada " +
            "exercício do programa.",
    ),
    Topic(
        "Nível",
        "Iniciantes evoluem com pouco volume, então o Trainer tira um exercício e limita as séries. No nível avançado, " +
            "os exercícios principais ganham uma série a mais para continuar gerando estímulo.",
    ),
)

@Composable
fun ScienceScreen(onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } },
                title = { Text("Como o Trainer decide") },
            )
        },
    ) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(16.dp)) {
            item {
                Text(
                    "O Trainer segue princípios bem estabelecidos de treino de força e hipertrofia. " +
                        "Abaixo está o porquê de cada decisão. Ele não substitui um profissional, principalmente se você tem lesões.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SectionTitle("Estrutura do programa")
            }
            items(structure) { TopicCard(it) }
            item { SectionTitle("Detalhes do programa") }
            items(details) { TopicCard(it) }
        }
    }
}

@Composable
private fun TopicCard(t: Topic) {
    var open by remember { mutableStateOf(false) }
    Card(
        onClick = { open = !open },
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).animateContentSize(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer), border = BordaCard,
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(t.title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                Icon(if (open) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (open) Text(t.body, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
