#!/usr/bin/env bash
# Runs the client tests on one graphics backend: client.sh vulkan|opengl. Prints the pictures into the log as one small sheet.
set -uo pipefail
backend=$1
run=build/run/clientGameTest
mkdir -p "$run"
printf 'preferredGraphicsBackend:"%s"\n' "$backend" > "$run/options.txt"
export LIBGL_ALWAYS_SOFTWARE=1 MESA_LOADER_DRIVER_OVERRIDE=llvmpipe
if [ "$backend" = vulkan ]; then
  icd=$(ls /usr/share/vulkan/icd.d/lvp_icd*.json | head -1) && export VK_DRIVER_FILES=$icd VK_ICD_FILENAMES=$icd
  vulkaninfo --summary 2>/dev/null | grep -E 'deviceName|apiVersion|driverInfo' || true
fi
xvfb-run -a -s '-screen 0 1280x720x24 +extension GLX' ./gradlew runClientGameTest --console=plain --stacktrace 2>&1 | tee build/client.log | grep -vE '^\s*$|DEBUG'
result=${PIPESTATUS[0]}
echo "== summary"
grep -hE 'BACKEND|PHASE|WORLD|JUMP|AssertionError|Exception|ERROR' build/client.log | cut -c1-400 | head -80
grep -q "BACKEND.*$backend" <(tr 'A-Z' 'a-z' < build/client.log) || true
shots=$(ls -tr "$run"/screenshots/*.png 2>/dev/null)
if [ -n "$shots" ]; then
  montage -label '%t' $shots -geometry 427x240+2+2 -tile 4x -background '#202020' -fill white build/sheet.png && convert build/sheet.png -quality 62 build/sheet.jpg
  echo "== SHEET BEGIN"
  base64 -w 1000 build/sheet.jpg
  echo "== SHEET END"
fi
exit "$result"
