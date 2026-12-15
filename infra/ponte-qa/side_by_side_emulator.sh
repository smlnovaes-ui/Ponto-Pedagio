#!/usr/bin/env bash
# Internal emulator QA only; no APKs from this test may be distributed.
set -euo pipefail
mkdir -p qa-dist
if ! adb shell pm path br.com.pontopedagio.qa | grep -F package:; then
  echo "Missing first QA app; cannot prove coexistence"; exit 1
fi
adb install /tmp/ponto-pilot-qa/app-debug.apk
adb install /tmp/ponto-pilot-qa/app-debug-androidTest.apk
adb shell pm path br.com.pontopedagio.qa | grep -F package:
adb shell pm path br.com.pontopedagio.piloto | grep -F package:
adb shell pm grant br.com.pontopedagio.piloto android.permission.ACCESS_COARSE_LOCATION
adb shell pm grant br.com.pontopedagio.piloto android.permission.ACCESS_FINE_LOCATION
adb shell pm grant br.com.pontopedagio.piloto android.permission.POST_NOTIFICATIONS
adb shell cmd location set-location-enabled true
(
 for i in {1..12}; do
   adb emu geo fix -45.122 -22.730
   sleep 4
 done
) >qa-dist/piloto-geofix.txt 2>&1 &
gps=$!
trap 'kill "$gps" 2>/dev/null || true' EXIT
adb shell am instrument -w -r -e class br.com.pontopedagio.app.PilotDeviceTest \
 br.com.pontopedagio.piloto.test/androidx.test.runner.AndroidJUnitRunner | tee qa-dist/piloto-gps.txt
grep -F 'OK (1 test)' qa-dist/piloto-gps.txt
adb exec-out run-as br.com.pontopedagio.piloto cat files/trilha_corrida_atual.csv >qa-dist/piloto-gps.csv
adb shell pm path br.com.pontopedagio.qa | grep -F package:

# Controlled Android notification in the isolated debug APK only.
adb shell cmd notification allow_listener br.com.pontopedagio.piloto/br.com.pontopedagio.app.WhatsAppRadarService
sleep 2
adb shell am instrument -w -r -e class br.com.pontopedagio.app.PilotRadarTest \
 br.com.pontopedagio.piloto.test/androidx.test.runner.AndroidJUnitRunner | tee qa-dist/piloto-radar.txt
grep -F 'OK (1 test)' qa-dist/piloto-radar.txt
adb shell cmd notification disallow_listener br.com.pontopedagio.piloto/br.com.pontopedagio.app.WhatsAppRadarService
