#!/usr/bin/env bash
# Runs the tests of core/ with nothing but a JDK 21 or newer.
set -euo pipefail
cd "$(dirname "$0")/.."
out=$(mktemp -d)
javac -Xlint:all -d "$out" $(find core/src -name '*.java')
java -cp "$out" dev.stellarindustries.core.CoreTests
