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
