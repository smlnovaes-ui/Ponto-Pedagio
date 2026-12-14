#!/bin/sh
set -eu
cd "$(dirname "$0")"
OUT=$(mktemp -d)
trap 'rm -rf "$OUT"' EXIT
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -d "$OUT" $(find src test -name '*.java')
for source in $(find test -name '*Test.java' | sort); do
 if grep -q 'public static void main(' "$source"; then
  cls=$(basename "$source" .java)
  java -cp "$OUT" "br.com.pontopedagio.core.$cls"
 fi
done
