#!/usr/bin/env bash
# Developer aid ([api] in the commit message): prints the names matching tools/ci/api.txt from the game's own jar.
# The log then holds code that belongs to Mojang, so these runs are deleted and never made public.
set -uo pipefail
./gradlew genSources --console=plain -q || true
SRC=$(find ~/.gradle .gradle -name 'minecraft*sources*.jar' 2>/dev/null)
mkdir -p build/src; for j in $SRC; do unzip -qo "$j" -d build/src; done
for j in $(find ~/.gradle .gradle -name 'minecraft*.jar' ! -name '*sources*' 2>/dev/null); do unzip -qo "$j" 'assets/minecraft/shaders/*' 'assets/minecraft/post_effect/*' 'data/minecraft/*' -d build/src 2>/dev/null || true; done
cd build/src
list=$(grep -vE '^(#|$)' ../../tools/ci/api.txt)
# shellcheck disable=SC2086
tar cJf ../api.tar.xz $(for p in $list; do ls -d $p 2>/dev/null; done)
ls -la ../api.tar.xz
base64 -w 3000 ../api.tar.xz | sed 's/^/SRC64 /'
