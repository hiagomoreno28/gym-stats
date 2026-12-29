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
No Forja: Histórico → ícone de backup → Importar do Hevy → Escolher arquivo CSV.

## Funções

- **Treino:** começar vazio ou a partir de uma rotina. Cargas e repetições vêm preenchidas com a última vez. Marque cada série como feita, e o timer de descanso dispara sozinho (vibra no fim). Toque no número da série para mudar o tipo (aquecimento, falha, drop set).
- **Rotinas:** lista de exercícios com número de séries. Qualquer treino do histórico pode virar rotina.
- **Histórico:** todos os treinos, editáveis (corrigir carga, apagar série, adicionar exercício, renomear, excluir).
- **Substituir exercício:** no menu ⋮ do exercício (treino ativo ou do histórico) e em cada item da rotina. Mantém posição, séries e metas; se parte das séries já foi feita, pergunta se elas ficam no exercício antigo.
- **Exercícios:** não têm aba própria. A tela de cada um (movimento 3D, recordes, gráfico, histórico) abre pelo menu ⋮ do exercício no treino e na rotina, pelo Trainer, pelas Estatísticas e pelos Recordes. Nela dá para renomear, excluir ou juntar dois exercícios (útil depois de importar do Hevy). Criar é na hora de adicionar a um treino ou rotina. Os exercícios do Hevy entram já com o nome em português (tabela em `data/ExerciseNames.kt`).
- **Calendário:** no Histórico ou tocando na meta da semana. É onde se ajustam a meta e o lembrete.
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
- `ui/` – telas (treino, histórico, exercício, estatísticas, rotinas, Trainer)
- `ui/components/Kit.kt` – peças do padrão visual (veja abaixo)
- `ui/demo/` – demonstração 3D dos exercícios (veja abaixo)

### Padrão visual

Toda tela é montada com as peças de `ui/components/Kit.kt` e as cores de `ui/theme/Theme.kt`:

- um só botão em degradê por tela (`GradientButton`); as outras ações são botão cinza, link laranja ou ícone;
- `TabHeader` nas abas, `BackHeader` nas telas internas e `SectionTitle` nas seções;
- exercício em lista é sempre `ExerciseRow`, com a miniatura 3D;
- nada de diálogo no meio da tela: toda janela é um `ForjaSheet`, que sobe de baixo;
- decimais com vírgula (`fmtKg`); só o CSV usa ponto (`fmtKgPonto`).

### Demonstração 3D

Cada exercício é mostrado por um corpo humano 3D desenhado na hora pela placa de vídeo do celular (OpenGL ES 3), com os
músculos trabalhados em laranja. Não há vídeos nem imagens: o corpo é uma malha só (`app/src/main/assets/boneco.bin`).

- `DemoLibrary.kt` escolhe o movimento pelo nome do exercício, em português ou inglês. Nome desconhecido mostra o corpo parado com o grupo muscular aceso.
- `Demos.kt` tem os movimentos: diz onde ficam mãos, pés e quadril em cada momento, e quais músculos acendem.
- `Props.kt` tem os equipamentos (barra, halteres, polia, bancos, máquinas).
- `Skeleton.kt` calcula as juntas a partir das mãos e dos pés; `BodyRenderer.kt` desenha; `DemoEngine.kt` cuida da thread e do contexto OpenGL.
- `Scene.kt` monta a cena e desvia barra, halteres e anilhas para passarem rente ao corpo em vez de atravessá-lo.
- `tools/boneco/gerar.py` gera a malha e as duas texturas da pele (Python com numpy, scipy e bpy). Só é preciso rodar para mudar o corpo. Os músculos estão em `tools/boneco/musculos.py`, desenhados fibra por fibra.

O corpo parte da malha base e dos ajustes de forma do [MakeHuman / MPFB2](https://github.com/makehumancommunity/mpfb2), que são CC0 (domínio público).

## Testes

```
./gradlew testDebugUnitTest
```

Rodam no computador, sem celular (o banco usa o Robolectric): importação do Hevy, backup e reimportação,
migrações do banco desde a primeira versão, repositórios, recordes, progressão do Trainer, estatísticas e as poses das demonstrações.

A cada push, o GitHub Actions roda os testes, gera o APK (com R8, que deixa o app menor), instala esse APK
num emulador Android e toca em tudo aleatoriamente por alguns minutos. Só publica na release **ultima**
se nada disso falhar.

A chave de assinatura `app/forja.keystore` fica no repositório de propósito: assim todo APK novo instala por cima do anterior sem perder dados. Serve só para uso pessoal; para publicar na Play Store seria preciso uma chave privada.
