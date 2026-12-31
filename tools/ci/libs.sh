#!/usr/bin/env bash
# Developer aid ([libs] in the commit message): prints the classes of the open source libraries that the game is compiled against,
# so that code can be checked quickly on a machine that cannot reach their servers. Nothing of the game itself is in it.
set -uo pipefail
./gradlew compileClientJava --console=plain -q || true
mkdir -p build/libs-print && cd build/libs-print
for name in datafixerupper brigadier joml jspecify gson guava slf4j-api sponge-mixin mixinextras-fabric fabric-loader netty-buffer netty-common netty-codec-base netty-transport commons-lang3 commons-io fastutil; do
  j=$(find ~/.gradle ../../.gradle -name "$name-[0-9]*.jar" ! -name '*sources*' ! -name '*javadoc*' 2>/dev/null | sort -V | tail -1)
  echo "$name: $j"
  [ -n "$j" ] && unzip -qo "$j" '*.class' -d . 2>/dev/null
done
rm -rf META-INF it/unimi/dsi/fastutil/{io,shorts}
tar cJf ../libs.tar.xz .
ls -la ../libs.tar.xz
base64 -w 3000 ../libs.tar.xz | sed 's/^/LIB64 /'
