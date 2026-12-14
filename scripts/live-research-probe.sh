#!/bin/sh
set -eu
cd "$(dirname "$0")/../core"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -d "$out" $(find src -name '*.java') test/br/com/pontopedagio/core/LiveResearchProbe.java
java -cp "$out" br.com.pontopedagio.core.LiveResearchProbe
