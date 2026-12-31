#!/usr/bin/env bash
# A virtual screen plus software drivers for both graphics backends (OpenGL and Vulkan). Package mirrors hang at times, so every try has a limit.
set -uo pipefail
opts=(-qq -o Acquire::Retries=2 -o Acquire::http::Timeout=20 -o DPkg::Lock::Timeout=60)
for try in 1 2 3; do
  sudo timeout -k 10 90 apt-get "${opts[@]}" update &&
  sudo timeout -k 10 200 apt-get -y "${opts[@]}" install --no-install-recommends \
    xvfb xauth libgl1-mesa-dri libglx-mesa0 libegl1 libegl-mesa0 libgles2 mesa-vulkan-drivers libvulkan1 vulkan-tools imagemagick fonts-dejavu-core >/dev/null && exit 0
  echo "Try $try failed"; sudo dpkg --configure -a || true
done
exit 1
