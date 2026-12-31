#!/usr/bin/env bash
# Stops a push that would publish something it must not: Galacticraft art, personal details or keys.
# Runs first in CI, and by hand before every push: tools/ci/guard.sh
set -euo pipefail
cd "$(git rev-parse --show-toplevel)"
bad=0
fail() { echo "::error::$1"; bad=1; }

# 1. Files whose content is one of Galacticraft 5's assets, wherever they are and whatever they are called.
while IFS= read -r -d '' f; do
  h=$(sha256sum "$f" | cut -c1-64)
  if grep -q "^$h$" tools/ci/galacticraft-assets.sha256; then fail "Galacticraft asset: $f"; fi
done < <(git ls-files -z -- '*.png' '*.ogg' '*.nbt' '*.bbmodel' '*.gltf' '*.obj' '*.ico' '*.icns' '*.wav' '*.mp3')

# 2. E-mail addresses other than no-reply ones.
if git grep -nIE '[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+\.[A-Za-z]{2,}' -- ':!gradlew*' ':!licenses' | grep -vE 'users\.noreply\.github\.com|noreply@|git@github\.com|actions/|gradle/actions'; then fail "E-mail address"; fi
if git log --format='%ae%n%ce' | sort -u | grep -vE '@users\.noreply\.github\.com$|^noreply@github\.com$'; then fail "A commit carries a real e-mail address"; fi

# 3. Things that look like keys.
if git grep -nIE 'gh[pousr]_[A-Za-z0-9]{20,}|github_pat_[A-Za-z0-9_]{20,}|AKIA[0-9A-Z]{16}|-----BEGIN [A-Z ]*PRIVATE KEY|xox[abp]-[0-9A-Za-z-]{10,}|sk-[A-Za-z0-9_-]{24,}' -- ':!tools/ci/guard.sh'; then fail "Looks like a key"; fi

# 4. Working notes stay out.
if git ls-files | grep -iE 'working-notes|\.task-notes|MEMORY\.md|\.env$|\.docx$'; then fail "Working notes"; fi
[ $bad = 0 ] && echo "Nothing here that must not be published."
exit $bad
