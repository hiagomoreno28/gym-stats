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
tap_attr() {
  local attr="$1"; shift
  adb shell uiautomator dump /sdcard/tela.xml > /dev/null 2>&1
  adb exec-out cat /sdcard/tela.xml | tr '>' '\n' > tela.xml
  local b
  b=$(grep -m1 " $attr=\"$1" tela.xml | sed -E 's/.*bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]".*/\1 \2 \3 \4/')
  [ -n "$b" ] || { echo "Não achei \"$1\" na tela."; return 1; }
  set -- $b
  adb shell input tap $(( ($1 + $3) / 2 )) $(( ($2 + $4) / 2 ))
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
  tap "Nova rotina" && sleep 2 && tap "Adicionar exercícios" && sleep 3 && tap "Abdominal" && tap "Adicionar (" && sleep 2
  adb exec-out screencap -p > telas/6-rotina.png
  tap "Substituir exercício" && sleep 3 && adb exec-out screencap -p > telas/7-trocar.png
  # a lista já abre filtrada em Abdômen, então a Prancha aparece sem buscar
  tap "Prancha" && sleep 2 && adb exec-out screencap -p > telas/8-rotina-trocada.png
  adb shell input keyevent BACK; sleep 2
  adb shell input swipe $((w / 2)) $((h * 30 / 100)) $((w / 2)) $((h * 85 / 100)) 300; sleep 2
  # os botões em degradê mostram o texto em maiúsculas
  tap "COMEÇAR TREINO VAZIO" && sleep 3 && tap "ADICIONAR EXERCÍCIO" && sleep 3 && tap "Abdominal" && tap "Adicionar (" && sleep 3
  # com uma série já feita, o app pergunta o que fazer com ela
  tap_desc "Feita" && sleep 1; tap_desc "Opções" && sleep 1 && adb exec-out screencap -p > telas/9-treino-menu.png
  tap "Substituir exercício" && sleep 3 && tap "Prancha" && sleep 2 && adb exec-out screencap -p > telas/10-treino-pergunta.png
  tap "Manter as feitas" && sleep 2 && adb exec-out screencap -p > telas/11-treino-trocado.png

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
