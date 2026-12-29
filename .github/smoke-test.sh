#!/usr/bin/env bash
# Teste de fumaça: instala o APK, abre o app e usa o "monkey" do Android para tocar em tudo.
# Falha se o app travar (crash ou ANR) ou se não estiver mais rodando no fim.
set -u
APK="$1"
PKG=com.hiago.forja

adb install -r "$APK" || exit 1
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS || true
adb logcat -c

status=0
adb shell am start -W -n $PKG/.MainActivity || status=1
sleep 5
if [ -z "$(adb shell pidof $PKG)" ]; then
  echo "O app fechou logo depois de abrir."
  status=1
fi

# Toca no texto (ou no começo dele) que aparece na tela; tap_desc procura pela descrição de um ícone
tap() { tap_attr text "$1"; }
tap_desc() { tap_attr content-desc "$1"; }
tap_ultimo() { achar text "$1" ultimo && adb shell input tap $cx $cy; }
tap_attr() { achar "$1" "$2" && adb shell input tap $cx $cy; }
# Procura um atributo que começa com o texto dado e guarda o centro dele em cx e cy
achar() {
  local attr="$1" alvo="$2" qual="${3:-primeiro}"
  adb shell uiautomator dump /sdcard/tela.xml > /dev/null 2>&1
  adb exec-out cat /sdcard/tela.xml | tr '>' '\n' > tela.xml
  local b
  b=$(grep -F " $attr=\"$alvo" tela.xml | { [ "$qual" = ultimo ] && tail -1 || head -1; } | sed -E 's/.*bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]".*/\1 \2 \3 \4/')
  [ -n "$b" ] || { echo "Não achei \"$alvo\" na tela."; return 1; }
  set -- $b
  cx=$(( ($1 + $3) / 2 )); cy=$(( ($2 + $4) / 2 ))
}

# Põe os dados de exemplo no banco do app (o emulador do teste permite acesso de root)
carrega_dados() {
  local dir=/data/data/$PKG/databases dono
  adb root > /dev/null; sleep 3; adb wait-for-device
  adb shell am force-stop $PKG; sleep 1
  rm -rf banco; mkdir banco
  adb pull $dir/forja.db banco/ > /dev/null || return 1
  adb pull $dir/forja.db-wal banco/ > /dev/null 2>&1
  sqlite3 -bail banco/forja.db < .github/dados-de-exemplo.sql || return 1
  sqlite3 banco/forja.db "PRAGMA wal_checkpoint(TRUNCATE);" > /dev/null
  [ "$(sqlite3 banco/forja.db 'SELECT COUNT(*) FROM workout_sets')" -gt 300 ] || return 1
  dono=$(adb shell stat -c %u:%g $dir/forja.db | tr -d '\r')
  adb shell rm -f $dir/forja.db-wal $dir/forja.db-shm
  adb push banco/forja.db $dir/forja.db > /dev/null || return 1
  adb shell chown "$dono" $dir/forja.db; adb shell restorecon $dir/forja.db
  adb shell am start -W -n $PKG/.MainActivity
}

# Fotos das demonstrações 3D (ficam nos artefatos do build, para conferir o desenho num Android de verdade)
mkdir -p telas
if [ $status -eq 0 ]; then
  tap "Exercícios" && sleep 12 && adb exec-out screencap -p > telas/1-lista.png
  tap "Abdominal" && sleep 5 && adb exec-out screencap -p > telas/2-exercicio.png
  sleep 1; adb exec-out screencap -p > telas/3-exercicio.png
  size=$(adb shell wm size | tail -1 | grep -oE '[0-9]+x[0-9]+')
  w=${size%x*}; h=${size#*x}
  adb shell input swipe $((w * 25 / 100)) $((h * 40 / 100)) $((w * 85 / 100)) $((h * 40 / 100)) 400; sleep 1
  adb exec-out screencap -p > telas/4-girado.png
  adb shell input keyevent BACK; sleep 3
  adb exec-out screencap -p > telas/5-lista.png

  # Substituir exercício: numa rotina nova e no treino começado do zero
  adb shell input keyevent BACK; sleep 1
  adb shell am start -W -n $PKG/.MainActivity; sleep 2
  tap "Treino" && sleep 2
  adb shell input swipe $((w / 2)) $((h * 75 / 100)) $((w / 2)) $((h * 20 / 100)) 400; sleep 2
  tap "Nova rotina" && sleep 2 && tap "Adicionar exercícios" && sleep 3 && tap "Abdominal" && tap "ADICIONAR 1" && sleep 2
  adb exec-out screencap -p > telas/6-rotina.png
  tap_desc "Opções de" && sleep 2 && tap "Substituir exercício" && sleep 3 && adb exec-out screencap -p > telas/7-trocar.png
  # a lista já abre filtrada em Abdômen, então a Prancha aparece sem buscar
  tap "Prancha" && sleep 2 && adb exec-out screencap -p > telas/8-rotina-trocada.png
  adb shell input keyevent BACK; sleep 2
  adb shell input swipe $((w / 2)) $((h * 30 / 100)) $((w / 2)) $((h * 85 / 100)) 300; sleep 2
  # os botões em degradê mostram o texto em maiúsculas
  tap "COMEÇAR TREINO VAZIO" && sleep 3 && tap "Adicionar exercício" && sleep 3 && tap "Abdominal" && tap "ADICIONAR 1" && sleep 3
  # com uma série já feita, o app pergunta o que fazer com ela
  tap_desc "Marcar série" && sleep 1; tap_desc "Opções de" && sleep 2 && adb exec-out screencap -p > telas/9-treino-menu.png
  tap "Substituir exercício" && sleep 3 && tap "Prancha" && sleep 2 && adb exec-out screencap -p > telas/10-treino-pergunta.png
  tap "MANTER AS FEITAS" && sleep 2 && adb exec-out screencap -p > telas/11-treino-trocado.png

  # As abas são o último texto da tela com aquele nome (o Histórico também mostra "Exercícios" nos cards)
  # Agora com o app cheio de dados: uma foto de cada tela
  foto() { sleep "${2:-2}"; adb exec-out screencap -p > "telas/$1.png"; }
# Rola a tela e confere que ela rolou mesmo (o emulador às vezes engasga e perde o gesto)
  posicoes() { adb shell uiautomator dump /sdcard/tela.xml > /dev/null 2>&1; adb exec-out cat /sdcard/tela.xml | grep -o 'text="[^"]*"\|bounds="[^"]*"' | md5sum; }
  desce() {
    local antes i; antes=$(posicoes)
    for i in 1 2 3; do
      adb shell input swipe $((w / 2)) $((h * 66 / 100)) $((w / 2)) $((h * 18 / 100)) 900; sleep 2
      [ "$(posicoes)" != "$antes" ] && { echo "Rolou na tentativa $i."; return 0; }
    done
    echo "A tela não rolou."; status=1
  }
  volta() { adb shell input keyevent BACK; sleep 2; }
  # as fotos seguintes saem no tamanho de um celular comum; as de cima ficam na tela pequena do emulador
  adb shell wm size 1080x2340; adb shell wm density 420; w=1080; h=2340
  if carrega_dados; then
    foto 20-treino 4
    tap "CONTINUAR TREINO" && foto 21-treino-aberto 4
    tap "W" && foto 22-tipo-de-serie && volta
    tap "FINALIZAR" && foto 23-finalizar && tap_ultimo "FINALIZAR" && foto 24-resumo 4
    tap "Compartilhar" && foto 25-compartilhar 4 && volta
    tap "CONCLUIR"; sleep 2
    foto 26-treino-sem-nada-aberto
    tap "Superior" && foto 27-rotina 3
    # arrasta o primeiro exercício para baixo do segundo
    if achar content-desc "Arrastar"; then
      adb shell input draganddrop $cx $cy $cx $((cy + h * 24 / 100)) 1500; foto 28-rotina-arrastada
    fi
    volta
    tap_ultimo "Histórico" && foto 30-historico
    tap_desc "Calendário" && foto 31-calendario && desce && foto 32-calendario-fim && volta
    tap_desc "Backup" && foto 33-backup && volta
    tap_ultimo "Exercícios" && foto 34-exercicios 6
    tap "Buscar" && sleep 1 && adb shell input text "supino%sreto" && sleep 1 && adb shell input keyevent BACK
    sleep 1; tap "Supino reto (barra)" && foto 35-exercicio 5 && desce && foto 36-exercicio-evolucao
    volta
    tap_ultimo "Trainer" && foto 40-trainer-vazio
    tap "MONTAR MEU PLANO" && foto 41-montar-plano 4 && desce && foto 42-montar-plano-fim 4
    tap "SALVAR" && sleep 4
    tap_ultimo "Trainer" && foto 43-trainer 5 && desce && foto 44-trainer-meio 3 && desce && foto 45-trainer-fim 3
    adb shell input swipe $((w / 2)) $((h * 20 / 100)) $((w / 2)) $((h * 85 / 100)) 100; sleep 2
    adb shell input swipe $((w / 2)) $((h * 20 / 100)) $((w / 2)) $((h * 85 / 100)) 100; sleep 2
    tap_desc "Configurações" && foto 46-programa && tap "Nível" && foto 47-nivel && volta && volta
    tap_ultimo "Estatísticas" && foto 50-estatisticas 3 && desce && foto 51-estatisticas-meio && desce && foto 52-estatisticas-fim 4
    adb shell input swipe $((w / 2)) $((h * 20 / 100)) $((w / 2)) $((h * 85 / 100)) 100; sleep 2
    adb shell input swipe $((w / 2)) $((h * 20 / 100)) $((w / 2)) $((h * 85 / 100)) 100; sleep 2
    tap "Recordes" && foto 53-recordes 4 && tap "Por exercício" && foto 54-recordes-por-exercicio && volta
    tap "Corpo" && foto 55-corpo && tap_desc "Novo registro" && foto 56-corpo-registro && volta && volta
  else
    echo "Não deu para carregar os dados de exemplo."
    status=1
  fi
  adb shell wm size reset; adb shell wm density reset; sleep 3
  faltando=$(for f in 20-treino 21-treino-aberto 24-resumo 27-rotina 30-historico 31-calendario 33-backup 36-exercicio-evolucao 43-trainer 46-programa 50-estatisticas 53-recordes 55-corpo; do [ -s telas/$f.png ] || echo $f; done)
  if [ -n "$faltando" ]; then
    echo "Não consegui chegar nestas telas:" $faltando
    status=1
  fi

  if adb logcat -d | grep "DemoEngine"; then
    echo "A demonstração 3D deu erro."
    status=1
  fi
fi

if [ $status -eq 0 ]; then
  # 3000 toques/gestos aleatórios só dentro do Forja, sempre com a mesma semente para ser repetível
  adb shell monkey -p $PKG -s 4242 --throttle 120 --pct-syskeys 0 --pct-appswitch 5 \
    --ignore-security-exceptions -v 3000 > monkey.txt 2>&1 || status=1
  tail -n 20 monkey.txt
  if grep -q "// CRASH\|// NOT RESPONDING" monkey.txt; then
    echo "O monkey encontrou um travamento."
    status=1
  fi
fi

adb logcat -d > logcat.txt || true
if grep -q "FATAL EXCEPTION" logcat.txt; then
  echo "Erro fatal no log:"
  grep -A 40 "FATAL EXCEPTION" logcat.txt | head -80
  status=1
fi
exit $status
