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

# Toca no texto (ou no começo dele) que aparece na tela
tap() {
  adb shell uiautomator dump /sdcard/tela.xml > /dev/null 2>&1
  adb exec-out cat /sdcard/tela.xml | tr '>' '\n' > tela.xml
  local b
  b=$(grep -m1 "text=\"$1" tela.xml | sed -E 's/.*bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]".*/\1 \2 \3 \4/')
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
