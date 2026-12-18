#!/usr/bin/env bash
set -Eeuo pipefail

PACKAGE=br.com.pontopedagio.app
ACTIVITY=.MainActivity
OUT=qa-national
mkdir -p "$OUT"
LOG="$OUT/diagnostics.log"
: > "$LOG"
category=INFRASTRUCTURE
step=emulator
expected='ADB conectado somente ao emulador'
emulator_ready=0
log() { printf '%s\n' "$*" | tee -a "$LOG"; }
begin() {
  category="$1"; step="$2"; expected="$3"
  log "CHECK [$category/$step] esperado: $expected"
}
pass() { log "PASS [$category/$step] encontrado: $*"; }
fail() {
  log "FAIL [$category/$step] esperado: $expected | encontrado: $*"
  printf '::error title=%s/%s::%s\n' "$category" "$step" "$*"
  exit 1
}
unexpected() {
  local rc="$1" line="$2" command="$3"
  log "FAIL [$category/$step] esperado: $expected | motivo: comando falhou (exit=$rc, linha=$line): $command"
}
trap 'unexpected "$?" "$LINENO" "$BASH_COMMAND"' ERR

collect_debug() {
  local rc=$?
  trap - ERR
  set +e
  if [[ "$emulator_ready" == 1 ]]; then
    timeout 20 adb exec-out uiautomator dump /dev/tty > "$OUT/final-ui.xml" 2>"$OUT/final-ui.err"
    timeout 15 adb exec-out screencap -p > "$OUT/final-screen.png" 2>"$OUT/final-screen.err"
    timeout 15 adb shell pidof "$PACKAGE" > "$OUT/pid.txt" 2>"$OUT/pid.err"
    timeout 20 adb logcat -d > "$OUT/logcat.txt" 2>"$OUT/logcat.err"
  fi
  log "RESULT exit=$rc | última etapa=$category/$step"
  if [[ -n "${GITHUB_STEP_SUMMARY:-}" ]]; then
    { printf '### QA catálogo nacional (exit %s)\n\n```text\n' "$rc"; tail -n 40 "$LOG"; printf '```\n'; } >> "$GITHUB_STEP_SUMMARY"
  fi
  exit "$rc"
}
trap collect_debug EXIT

# Preserve XML from every important stage; reject empty or malformed trees.
dump_ui() {
  local file="$1" current_category="$category" current_step="$step" current_expected="$expected"
  local attempt reason raw="$file.raw" candidate="$file.tmp"
  category=INFRASTRUCTURE; step=ui-dump; expected="hierarquia XML válida em $file (durante $current_category/$current_step)"
  for attempt in 1 2 3 4 5; do
    reason=''
    local dumped=0
    if (( attempt >= 3 )); then
      # Some emulator images cannot write XML to /dev/tty. Read a fresh file instead.
      timeout 10 adb shell rm -f /sdcard/ponto-national-qa.xml > /dev/null 2>"$file.adb.err" || true
      if timeout 25 adb shell uiautomator dump /sdcard/ponto-national-qa.xml > "$file.dump.err" 2>"$file.adb.err" &&
         timeout 10 adb exec-out cat /sdcard/ponto-national-qa.xml > "$raw" 2>>"$file.adb.err"; then
        dumped=1
      fi
    elif timeout 25 adb exec-out uiautomator dump /dev/tty > "$raw" 2>"$file.adb.err"; then
      dumped=1
    fi
    if (( ! dumped )); then
      reason="uiautomator/ADB falhou: $(tr '\n' ' ' < "$file.adb.err")"
    else
      sed -n '/<?xml/,/<\/hierarchy>/p' "$raw" | sed 's#</hierarchy>.*#</hierarchy>#' > "$candidate"
      if python3 - "$candidate" 2>"$file.parse.err" <<'PY'
import sys
import xml.etree.ElementTree as ET
ET.parse(sys.argv[1])
PY
      then
        mv "$candidate" "$file"
        if (( attempt > 1 )); then
          log "RECOVERED [INFRASTRUCTURE/ui-dump] tentativa=$attempt/5; contexto=$current_category/$current_step"
        fi
        category="$current_category"; step="$current_step"; expected="$current_expected"
        return 0
      fi
      reason="XML ausente ou malformado: $(tr '\n' ' ' < "$file.parse.err")"
    fi
    log "RETRY [INFRASTRUCTURE/ui-dump] tentativa=$attempt/5; contexto=$current_category/$current_step; motivo=$reason"
    if (( attempt < 5 )); then sleep 1; fi
  done
  rm -f "$candidate"
  fail "cinco tentativas sem hierarquia XML válida; último motivo=$reason; bruto=$raw"
}
ui_text() {
  python3 - "$1" <<'PY'
import sys
import xml.etree.ElementTree as ET
for node in ET.parse(sys.argv[1]).iter("node"):
    for attr in ("text", "content-desc"):
        value = node.get(attr, "").strip()
        if value:
            print(value)
PY
}
assert_ui() {
  local file="$1" pattern="$2" mode="$3" observed
  observed="$(ui_text "$file")"
  if [[ "$mode" == absent ]]; then
    if grep -Fq -- "$pattern" "$file"; then fail "$observed"; fi
  elif ! grep "$mode" -- "$pattern" "$file"; then
    fail "$observed (evidência: $file)"
  fi
  pass "$observed"
}
tap_label() {
  local label="$1" tree="$OUT/tap-$step.xml" point attempt
  for attempt in $(seq 1 30); do
    dump_ui "$tree"
    if point="$(python3 - "$tree" "$label" <<'PYUI'
import re
import sys
import xml.etree.ElementTree as ET
needle = sys.argv[2].casefold()
for node in ET.parse(sys.argv[1]).iter("node"):
    texts = (node.get("text", ""), node.get("content-desc", ""))
    if any(needle in value.casefold() for value in texts):
        values = [int(value) for value in re.findall("[0-9]+", node.get("bounds", ""))]
        if len(values) == 4:
            print((values[0] + values[2]) // 2, (values[1] + values[3]) // 2)
            raise SystemExit(0)
raise SystemExit(1)
PYUI
)"; then
      read -r x y <<< "$point"
      timeout 15 adb shell input tap "$x" "$y"
      sleep 1
      pass "rótulo '$label' em ($point), tentativa=$attempt"
      return 0
    fi
    if [[ "$label" == "Base nacional de pedágios" ]] && grep -Fq 'Menu de atendimentos e configurações' "$tree"; then
      local menu_point
      menu_point="$(python3 - "$tree" <<'PYMENU'
import re, sys, xml.etree.ElementTree as ET
for node in ET.parse(sys.argv[1]).iter("node"):
    if node.get("content-desc") == "Menu de atendimentos e configurações":
        a,b,c,d = map(int, re.findall(r"[0-9]+", node.get("bounds", "")))
        print((a+c)//2, (b+d)//2)
        break
PYMENU
)"
      if [[ -n "$menu_point" ]]; then
        read -r x y <<< "$menu_point"
        timeout 15 adb shell input tap "$x" "$y"
        log "RETRY [UI_NAVIGATION/menu] tentativa=$attempt"
      fi
    fi
    log "WAIT [UI_NAVIGATION/$step] rótulo '$label' ainda ausente; tentativa=$attempt/30"
    sleep 2
  done
  fail "rótulo ausente: $label; tela: $(ui_text "$tree")"
}

launch() {
  local result
  result="$(timeout 25 adb shell am start -W -n "$PACKAGE/$ACTIVITY")"
  grep -Fq 'Status: ok' <<< "$result" || fail "$result"
  pass "$result"
  sleep 2
}

begin INFRASTRUCTURE emulator 'ADB conectado somente ao emulador'
serial="$(adb get-serialno)"
[[ "$serial" == emulator-* ]] || fail "serial=$serial; recusando instalação"
export ANDROID_SERIAL="$serial"
# Avoid Android system heads-up overlays intercepting app taps on the disposable emulator.
adb shell settings put global heads_up_notifications_enabled 0
emulator_ready=1
pass "$serial"
begin INFRASTRUCTURE install 'APK instalado com Success'
installed="$(adb install app/build/outputs/apk/debug/app-debug.apk)"
grep -Fq Success <<< "$installed" || fail "$installed"
pass "$installed"
adb logcat -c
begin INFRASTRUCTURE launch 'Status: ok'
launch

begin UI_NAVIGATION online-menu 'Menu de atendimentos e configurações'
tap_label "$expected"
begin UI_NAVIGATION online-catalog 'Base nacional de pedágios'
tap_label "$expected"
begin ONLINE_UPDATE start-update 'Atualizar agora'
tap_label "$expected"

begin ONLINE_UPDATE wait-update 'Base nacional atualizada (até 150 tentativas)'
updated=0
for attempt in $(seq 1 150); do
  dump_ui "$OUT/online-result.xml"
  if grep -Fq 'Base nacional atualizada' "$OUT/online-result.xml"; then
    updated=1
    pass "tentativa=$attempt; $(ui_text "$OUT/online-result.xml")"
    break
  fi
  if grep -Fq 'Atualização não aplicada' "$OUT/online-result.xml"; then
    fail "atualização rejeitada: $(ui_text "$OUT/online-result.xml")"
  fi
  if (( attempt % 10 == 0 )); then log "WAIT [$category/$step] tentativa=$attempt; $(ui_text "$OUT/online-result.xml")"; fi
  sleep 2
done
[[ "$updated" == 1 ]] || fail "timeout; última tela: $(ui_text "$OUT/online-result.xml")"

begin TARIFF_COVERAGE online-tariffs 'quantidade positiva de tarifas de automóvel de referência'
assert_ui "$OUT/online-result.xml" '[1-9][0-9]* tarifas de automóvel de referência' -Eq
begin CATALOG_BLOCKERS online-count 'contagem de pendências informada'
assert_ui "$OUT/online-result.xml" 'Pendências bloqueantes: [0-9]+' -Eq
begin UI_NAVIGATION dismiss-update 'OK'
tap_label "$expected"

begin INFRASTRUCTURE disable-network 'modo avião ligado, Wi-Fi desligado, sem rede padrão'
adb shell svc wifi disable
adb shell cmd connectivity airplane-mode enable
adb shell svc wifi disable
adb shell svc data disable
airplane="$(adb shell settings get global airplane_mode_on | tr -d '\r')"
[[ "$airplane" == 1 ]] || fail "airplane_mode_on=$airplane"
network_disabled=0
for attempt in $(seq 1 10); do
  adb shell cmd wifi status > "$OUT/wifi-status.txt"
  adb shell dumpsys connectivity > "$OUT/connectivity.txt"
  if grep -Eiq 'wi-?fi is disabled' "$OUT/wifi-status.txt" &&
     grep -Eiq 'Active default network:[[:space:]]*(none|null)[[:space:]]*$' "$OUT/connectivity.txt"; then
    network_disabled=1
    break
  fi
  sleep 1
done
[[ "$network_disabled" == 1 ]] || fail "airplane=$airplane; wifi=$(cat "$OUT/wifi-status.txt"); rede padrão=$(grep -i 'Active default network:' "$OUT/connectivity.txt" || true)"
pass "airplane=$airplane; $(cat "$OUT/wifi-status.txt"); $(grep -i 'Active default network:' "$OUT/connectivity.txt")"

begin OFFLINE_PERSISTENCE restart 'reiniciar aplicativo sem rede'
adb shell am force-stop "$PACKAGE"
launch
begin UI_NAVIGATION offline-menu 'Menu de atendimentos e configurações'
tap_label "$expected"
begin UI_NAVIGATION offline-catalog 'Base nacional de pedágios'
tap_label "$expected"
for attempt in $(seq 1 30); do
  dump_ui "$OUT/offline-result.xml"
  if grep -Fq 'Registros locais:' "$OUT/offline-result.xml"; then break; fi
  log "WAIT [UI_NAVIGATION/offline-catalog] consulta em andamento; tentativa=$attempt/30"
  sleep 2
done
begin OFFLINE_PERSISTENCE local-records 'Registros locais:'
assert_ui "$OUT/offline-result.xml" "$expected" -Fq
begin TARIFF_COVERAGE offline-tariffs 'quantidade positiva de tarifas de automóvel de referência'
assert_ui "$OUT/offline-result.xml" 'Tarifas de automóvel de referência: [1-9][0-9]*' -Eq
begin TARIFF_COVERAGE priority-radius 'Recorte prioritário: 1.000 km de Lorena/SP'
assert_ui "$OUT/offline-result.xml" "$expected" -Fq
begin TARIFF_COVERAGE missing-coordinates 'Sem coordenadas na fonte:'
assert_ui "$OUT/offline-result.xml" "$expected" -Fq
begin CATALOG_BLOCKERS offline-reviewed-blockers 'nenhum bloqueio fora de suspensão estadual identificada'
assert_ui "$OUT/offline-result.xml" 'Bloqueios sem suspensão estadual: 0|Pendências bloqueantes: 0' -Eq
begin CATALOG_BLOCKERS priority-reviewed-blockers 'contagem de bloqueios no raio informada'
assert_ui "$OUT/offline-result.xml" 'Pendências bloqueantes dentro do recorte: [0-9]+' -Eq
begin CATALOG_BLOCKERS zero-duplicates 'Possíveis duplicidades: 0'
assert_ui "$OUT/offline-result.xml" "$expected" -Fq
begin OFFLINE_PERSISTENCE no-empty-catalog 'mensagem de ausência da base não existe'
assert_ui "$OUT/offline-result.xml" 'Nenhuma base local foi instalada ainda.' absent

# Preserve the bounded retry for transient ADB reconnection; never accept a partial pull.
pull_catalog_file() {
  local name="$1" temp="$OUT/$1.tmp" remote actual attempt reason
  begin OFFLINE_PERSISTENCE "$name" 'arquivo não vazio, SHA-256 do emulador igual ao arquivo coletado'
  for attempt in 1 2 3 4 5; do
    reason=''
    if ! remote="$(timeout 15 adb shell run-as "$PACKAGE" sha256sum "files/$name" 2>"$OUT/$name.err")"; then
      reason="não foi possível ler SHA-256 remoto: $(cat "$OUT/$name.err")"
    elif ! timeout 20 adb exec-out run-as "$PACKAGE" cat "files/$name" > "$temp" 2>"$OUT/$name.err"; then
      reason="leitura ADB falhou: $(cat "$OUT/$name.err")"
    elif [[ ! -s "$temp" ]]; then
      reason='arquivo coletado vazio'
    else
      actual="$(sha256sum "$temp")"
      if [[ "${actual%% *}" == "${remote%% *}" ]]; then
        mv "$temp" "$OUT/$name"
        pass "tentativa=$attempt; bytes=$(wc -c < "$OUT/$name"); sha256=${actual%% *}"
        return 0
      fi
      reason="checksum divergente: remoto=${remote%% *}; local=${actual%% *}"
    fi
    log "RETRY [$category/$step] tentativa=$attempt/5; motivo=$reason"
    if (( attempt < 5 )); then sleep 2; fi
  done
  fail "cinco tentativas sem arquivo verificável: $reason"
}
pull_catalog_file national-toll-catalog-v1.snapshot
pull_catalog_file national-toll-catalog-v1.manifest

begin CATALOG_BLOCKERS snapshot-audit 'snapshot persistido com zero bloqueios no raio de 1.000 km e zero bloqueios nacionais'
audit_classes="$OUT/audit-classes"
mkdir -p "$audit_classes"
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -d "$audit_classes" $(find core/src core/tool -type f -name '*.java' -print)
java -cp "$audit_classes" br.com.pontopedagio.core.NationalCatalogAuditCli \
  "$OUT/national-toll-catalog-v1.snapshot" "$(date -u +%F)" -22.7338 -45.1243 1000 \
  "$OUT/blockers.tsv" true false "$OUT/national-toll-catalog-v1.manifest" | tee "$OUT/catalog-audit.txt"
grep -Fqx 'manifest_matches=true' "$OUT/catalog-audit.txt" || fail "$(cat "$OUT/catalog-audit.txt")"
grep -Fqx 'blockers=0' "$OUT/catalog-audit.txt" || fail "$(cat "$OUT/catalog-audit.txt")"
grep -Fqx 'blockers_within_radius=0' "$OUT/catalog-audit.txt" || fail "$(cat "$OUT/catalog-audit.txt")"
grep -Fqx 'duplicate_candidates=0' "$OUT/catalog-audit.txt" || fail "$(cat "$OUT/catalog-audit.txt")"
pass "$(tr '\n' ' ' < "$OUT/catalog-audit.txt")"

begin TARIFF_COVERAGE national-coverage 'classificar cobertura 27/27 ou parcial, sem confundir com aprovação nacional'
coverage="$(ui_text "$OUT/offline-result.xml" | grep -oE 'UFs cobertas: [0-9]+/27' || true)"
if grep -Fq 'UFs cobertas: 27/27' "$OUT/offline-result.xml"; then
  printf 'full\n' > "$OUT/coverage-status.txt"
else
  printf 'partial\n' > "$OUT/coverage-status.txt"
  log "WARN [$category/$step] cobertura não integral: ${coverage:-não informada}"
fi
pass "status=$(cat "$OUT/coverage-status.txt"); ${coverage:-não informada}"
