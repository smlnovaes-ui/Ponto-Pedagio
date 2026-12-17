#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
DAY=${1:-$(TZ=America/Sao_Paulo date +%F)}
OUTPUT=${2:-docs/auditoria-nacional-$DAY}
CLASSES=$(mktemp -d)
trap 'rm -rf "$CLASSES"' EXIT
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -d "$CLASSES" \
  $(find core/src core/tool -type f -name '*.java' -print)
java -cp "$CLASSES" br.com.pontopedagio.core.NationalCoverageAuditCli \
  app/src/main/assets/national-toll-catalog-v1.snapshot "$DAY" "$OUTPUT"
java -cp "$CLASSES" br.com.pontopedagio.core.NationalInventoryComparisonCli \
  app/src/main/assets/national-toll-catalog-v1.snapshot \
  core/test/fixtures/antt-pracas-2026-12-17.csv "$OUTPUT/antt-sem-correspondencia.tsv"
