#!/usr/bin/env bash
set -euo pipefail

PACKAGE=br.com.pontopedagio.app
ACTIVITY=.MainActivity
OUT=qa-national
mkdir -p "$OUT"

collect_debug() {
  adb exec-out uiautomator dump /dev/tty > "$OUT/final-ui.xml" 2>/dev/null || true
  adb exec-out screencap -p > "$OUT/final-screen.png" 2>/dev/null || true
  adb shell pidof "$PACKAGE" > "$OUT/pid.txt" 2>/dev/null || true
  adb logcat -d > "$OUT/logcat.txt" 2>/dev/null || true
}
trap collect_debug EXIT

dump_ui() {
  adb exec-out uiautomator dump /dev/tty | sed -n '/<?xml/,/<\/hierarchy>/p' | sed 's#</hierarchy>.*#</hierarchy>#' > "$1"
}

tap_label() {
  local label="$1"
  local tree=/tmp/ponto-pedagio-ui.xml
  dump_ui "$tree"
  local point
  point="$(python3 - "$tree" "$label" <<'PY'
import re
import sys
import xml.etree.ElementTree as ET

tree = ET.parse(sys.argv[1]).getroot()
needle = sys.argv[2].casefold()
for node in tree.iter("node"):
    texts = (node.attrib.get("text", ""), node.attrib.get("content-desc", ""))
    if any(needle in value.casefold() for value in texts):
        values = [int(value) for value in re.findall("[0-9]+", node.attrib.get("bounds", ""))]
        if len(values) == 4:
            print((values[0] + values[2]) // 2, (values[1] + values[3]) // 2)
            raise SystemExit(0)
raise SystemExit("Node not found: " + needle)
PY
)"
  adb shell input tap "$point"
  sleep 1
}

adb install app/build/outputs/apk/debug/app-debug.apk
adb logcat -c
adb shell am start -n "$PACKAGE/$ACTIVITY"
sleep 2

tap_label "Menu de atendimentos e configurações"
tap_label "Base nacional de pedágios"
tap_label "Atualizar agora"

updated=0
for attempt in $(seq 1 150); do
  dump_ui /tmp/status.xml
  if grep -Fq "Base nacional atualizada" /tmp/status.xml; then
    updated=1
    break
  fi
  if grep -Fq "Atualização não aplicada" /tmp/status.xml; then
    cp /tmp/status.xml "$OUT/online-result.xml"
    exit 1
  fi
  sleep 2
done
test "$updated" = 1
cp /tmp/status.xml "$OUT/online-result.xml"
grep -Eq '[1-9][0-9]* tarifas de automóvel de referência' "$OUT/online-result.xml"
tap_label "OK"

adb shell svc wifi disable || true
adb shell svc data disable || true
adb shell settings put global airplane_mode_on 1 || true
adb shell am broadcast -a android.intent.action.AIRPLANE_MODE --ez state true || true
adb shell am force-stop "$PACKAGE"
adb shell am start -n "$PACKAGE/$ACTIVITY"
sleep 2

tap_label "Menu de atendimentos e configurações"
tap_label "Base nacional de pedágios"
dump_ui "$OUT/offline-result.xml"
grep -Fq "Registros locais:" "$OUT/offline-result.xml"
grep -Eq 'Tarifas de automóvel de referência: [1-9][0-9]*' "$OUT/offline-result.xml"
grep -Fq 'Recorte prioritário: 1.000 km de Lorena/SP' "$OUT/offline-result.xml"
grep -Fq 'Sem coordenadas na fonte:' "$OUT/offline-result.xml"
! grep -Fq "Nenhuma base local foi instalada ainda." "$OUT/offline-result.xml"
# The emulator adb transport may reconnect after a UI dump; never accept a partial pull.
pull_catalog_file() {
  local name="$1"
  local temp="$OUT/$name.tmp"
  local expected actual attempt
  for attempt in 1 2 3 4 5; do
    if expected="$(timeout 15 adb shell run-as "$PACKAGE" sha256sum "files/$name" 2>/dev/null)" &&
       timeout 20 adb exec-out run-as "$PACKAGE" cat "files/$name" > "$temp" &&
       test -s "$temp"; then
      actual="$(sha256sum "$temp")"
      if [[ "${actual%% *}" == "${expected%% *}" ]]; then
        mv "$temp" "$OUT/$name"
        return 0
      fi
    fi
    sleep 2
  done
  echo "Could not verify Android catalog artifact: $name" >&2
  return 1
}
pull_catalog_file national-toll-catalog-v1.snapshot
pull_catalog_file national-toll-catalog-v1.manifest
if grep -Fq "UFs cobertas: 27/27" "$OUT/offline-result.xml"; then
  printf 'full\n' > "$OUT/coverage-status.txt"
else
  printf 'partial\n' > "$OUT/coverage-status.txt"
fi
