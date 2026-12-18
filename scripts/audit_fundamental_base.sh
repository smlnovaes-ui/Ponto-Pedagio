#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
DAY=${1:-$(TZ=America/Sao_Paulo date +%F)}
OUTPUT=${2:-docs/auditoria-base-fundamental-$DAY}
CLASSES=$(mktemp -d)
trap 'rm -rf "$CLASSES"' EXIT
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -d "$CLASSES" $(find core/src core/tool -name '*.java' -print)
java -cp "$CLASSES" br.com.pontopedagio.core.FundamentalBaseCli app/src/main/assets "$DAY" "$OUTPUT"
