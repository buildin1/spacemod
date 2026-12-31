#!/usr/bin/env bash
# Runs the client tests on one graphics backend: client.sh vulkan|opengl. Prints the pictures into the log as one small sheet.
set -uo pipefail
backend=$1
run=build/run/clientGameTest
mkdir -p "$run"
./gradlew testClasses --console=plain -q # brings the game's jar, which knows the number of its options format
jar=$(find ~/.gradle .gradle -name 'minecraft*.jar' ! -name '*sources*' 2>/dev/null | while read -r j; do unzip -l "$j" version.json >/dev/null 2>&1 && echo "$j" && break; done)
version=$(unzip -p "$jar" version.json | python3 -c 'import json,sys; print(json.load(sys.stdin)["world_version"])')
printf 'version:%s\npreferredGraphicsBackend:"%s"\nrenderDistance:8\nsimulationDistance:5\n' "$version" "$backend" > "$run/options.txt"
cat "$run/options.txt"
export LIBGL_ALWAYS_SOFTWARE=1 SDL_VIDEO_FORCE_EGL=1
if [ "$backend" = vulkan ]; then
  icd=$(ls /usr/share/vulkan/icd.d/lvp_icd*.json | head -1) && export VK_DRIVER_FILES=$icd VK_ICD_FILENAMES=$icd
  vulkaninfo --summary 2>/dev/null | grep -E 'deviceName|apiVersion|driverInfo' || true
fi
xvfb-run -a -s '-screen 0 1280x720x24 +extension GLX' ./gradlew runClientGameTest --console=plain --stacktrace 2>&1 | tee build/client.log | grep -vE '^\s*$|DEBUG'
result=${PIPESTATUS[0]}
echo "== summary"
grep -hE 'BACKEND|PHASE|WORLD|SLOW|JUMP|MACHINE|CLIENT |SERVER |AssertionError|Exception|ERROR' build/client.log | grep -vE 'narrator|Narrator|flite|Realms|OpenAL|SoundSystem' | cut -c1-600 | head -80
grep -q "BACKEND.*$backend" <(tr 'A-Z' 'a-z' < build/client.log) || true
font=$(ls /usr/share/fonts/truetype/dejavu/DejaVuSans.ttf 2>/dev/null)
shots=$(ls -tr "$run"/screenshots/*.png 2>/dev/null)
if [ -n "$shots" ]; then
  for f in "$run"/screenshots/*window_*.png; do [ -f "$f" ] && mogrify -gravity center -crop 62%x92%+0+0 +repage "$f"; done # the window fills the picture
  montage -font "$font" -label '%t' $shots -geometry 427x240+2+2 -tile 4x -background '#202020' -fill white build/sheet.png && convert build/sheet.png -quality 62 build/sheet.jpg
  echo "== SHEET BEGIN"
  base64 -w 1000 build/sheet.jpg
  echo "== SHEET END"
fi
if grep -q "Could not read the model" build/client.log; then # the game goes on without it, we do not
  exit 1
fi
exit "$result"
