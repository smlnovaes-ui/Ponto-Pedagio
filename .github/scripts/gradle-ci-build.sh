#!/usr/bin/env bash
# Retries only temporary HTTP failures while resolving Gradle dependencies.
set -euo pipefail
out="${1:?diretório de evidências}"
shift
mkdir -p "$out"
report="$out/build-status.log"
: > "$report"
log() { printf '%s\n' "$*" | tee -a "$report"; }
for attempt in 1 2 3; do
  file="$out/gradle-attempt-$attempt.log"
  log "CHECK [BUILD/assembleDebug] esperado: Gradle exit 0; tentativa=$attempt/3"
  set +e
  gradle "$@" 2>&1 | tee "$file"
  codes=("${PIPESTATUS[@]}")
  set -e
  rc="${codes[0]}"
  if [[ "${codes[1]}" != 0 ]]; then
    log "FAIL [INFRASTRUCTURE/build-log] encontrado: tee exit=${codes[1]}"
    exit "${codes[1]}"
  fi
  if [[ "$rc" == 0 ]]; then
    log "PASS [BUILD/assembleDebug] encontrado: exit=0; tentativa=$attempt"
    exit 0
  fi
  # Require evidence of a dependency resolution failure AND a transient HTTP status.
  if grep -Eqi 'Could not resolve|Could not get resource' "$file" &&
     grep -Eqi 'Could not (GET|HEAD).*Received status code (429|502|503|504)([^0-9]|$)' "$file"; then
    log "FAIL [INFRASTRUCTURE/dependencies] encontrado: Gradle exit=$rc; $(grep -Ei 'Received status code (429|502|503|504)([^0-9]|$)' "$file" | head -n 1 || true)"
    if (( attempt < 3 )); then
      delay=$((attempt * 30))
      log "RETRY [INFRASTRUCTURE/dependencies] aguardando ${delay}s"
      sleep "$delay"
      continue
    fi
  else
    log "FAIL [BUILD/assembleDebug] encontrado: exit=$rc; sem evidência de HTTP transitório na resolução; sem retry"
  fi
  exit "$rc"
done
