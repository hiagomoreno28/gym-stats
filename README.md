# Forja

App Android de treino, feito sob medida. Registra treinos com séries, carga e repetições, tem rotinas, timer de descanso, histórico e estatísticas. Os dados ficam no próprio celular.

## Como instalar no celular

1. Abra a página **Releases** deste repositório no celular e baixe o `forja.apk` da release **ultima**.
   (Também dá para pegar em **Actions → Gerar APK → último build → Artifacts**.)
2. Toque no arquivo. Na primeira vez, o Android pede para permitir instalar apps desta fonte: permita.
3. Para atualizar, é só baixar o APK novo e instalar por cima. Os dados continuam lá.

Cada push na branch `main` gera um APK novo automaticamente.

## Trazer o histórico do Hevy

No Hevy: Perfil → Configurações → Exportar e importar dados → Exportar treinos.
No Forja: Histórico → ícone de backup e importação → Escolher arquivo CSV.

## Funções

- **Treino:** começar vazio ou a partir de uma rotina. Cargas e repetições vêm preenchidas com a última vez. Marque cada série como feita, e o timer de descanso dispara sozinho (vibra no fim). Toque no número da série para marcá-la como aquecimento (A).
- **Rotinas:** lista de exercícios com número de séries. Qualquer treino do histórico pode virar rotina.
- **Histórico:** todos os treinos, editáveis (corrigir carga, apagar série, adicionar exercício, renomear, excluir).
- **Exercícios:** lista com busca e grupos musculares. Criar, renomear, excluir ou juntar dois exercícios (útil depois de importar do Hevy). Os exercícios do Hevy entram já com o nome em português (tabela em `data/ExerciseNames.kt`).
- **Estatísticas:** volume por semana, treinos por semana, sequência de semanas, séries por grupo muscular, recordes e 1RM estimado por exercício, com gráfico de evolução.
- **Backup completo:** um arquivo JSON com tudo (treinos, exercícios com notas e descanso, rotinas, medições, metas, lembrete, plano do Trainer, descanso padrão). Restaurar troca o conteúdo do app pelo do arquivo.
- **Backup automático:** escolha uma pasta (de preferência uma que sincronize com a nuvem) e o Forja grava um backup completo por semana, guardando os 8 mais recentes.
- **Desfazer:** apagar série, exercício do treino, treino, exercício do catálogo, rotina ou medição mostra um aviso com "Desfazer".
- **Exportar CSV:** só os treinos, no formato do Hevy, para planilhas ou outros apps.

## Para mexer no código

Kotlin + Jetpack Compose + Room. Abra a pasta no Android Studio e rode, ou gere o APK com:

```
./gradlew assembleRelease
```

O APK sai em `app/build/outputs/apk/release/`.

Estrutura:

- `data/` – banco de dados (tabelas, consultas, migrações) e importador do Hevy
- `repo/` – a lógica de cada assunto: treinos, exercícios, rotinas, plano do Trainer, backup
- `stats/` – contas das estatísticas (o pesado é agregado direto no banco)
- `MainViewModel.kt` – liga as telas aos repositórios
- `ui/` – telas (treino, histórico, exercícios, estatísticas, rotinas, Trainer)

## Testes

```
./gradlew testDebugUnitTest
```

Rodam no computador, sem celular (o banco usa o Robolectric): importação do Hevy, backup e reimportação,
migrações do banco desde a primeira versão, repositórios, recordes, progressão do Trainer e estatísticas.

A cada push, o GitHub Actions roda os testes, gera o APK (com R8, que deixa o app menor), instala esse APK
num emulador Android e toca em tudo aleatoriamente por alguns minutos. Só publica na release **ultima**
se nada disso falhar.

A chave de assinatura `app/forja.keystore` fica no repositório de propósito: assim todo APK novo instala por cima do anterior sem perder dados. Serve só para uso pessoal; para publicar na Play Store seria preciso uma chave privada.
