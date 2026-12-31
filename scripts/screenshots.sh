#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
# Redraws the README's screenshots from the real screens, on this computer, with the sample
# data in app/src/test/.../Screenshots.kt. No phone and no emulator: Paparazzi draws Compose
# with Android's own layout library on the JVM. Writes docs/screenshots/*.png.
set -euo pipefail
root=$(cd "$(dirname "$0")/.." && pwd)
cd "$root"
rm -f app/src/test/snapshots/images/*.png
./gradlew --no-daemon -q recordPaparazziDirectDebug
mkdir -p docs/screenshots
for f in app/src/test/snapshots/images/*.png; do
    name=${f##*_}                     # org.catetech..._Screenshots_chats_2-chats.png -> 2-chats.png
    case "$name" in x-*) continue ;; esac   # drawn only to be tested
    cp "$f" "docs/screenshots/$name"
done
ls -1 docs/screenshots
