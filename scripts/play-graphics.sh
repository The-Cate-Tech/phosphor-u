#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Dennis Godowsky
#
# Draws what Google Play's listing needs into docs/play/graphics/, from the app's own screens
# and icon, on this computer (no phone, no emulator):
#   icon-512.png          the store icon (512 x 512)
#   feature-1024x500.png  the feature graphic
#   phone-1..8.png        phone screenshots, 1080 x 1920 (9:16), of the Play Edition
# Needs rsvg-convert (librsvg2-tools on Rocky and Fedora) for the icon.
set -euo pipefail
root=$(cd "$(dirname "$0")/.." && pwd)
cd "$root"
out=docs/play/graphics
mkdir -p "$out"
rm -f app/src/test/snapshots/images/*.png
./gradlew --no-daemon -q recordPaparazziPlayDebug -Pphosphor.store=1
n=0
for shot in 2-chats 3-chat 17-instant 18-assistant 12-brain-dump 13-ask-a-file 14-pixel 20-privacy; do
    n=$((n + 1))
    cp app/src/test/snapshots/images/*_"$shot".png "$out/phone-$n.png"
done
cp app/src/test/snapshots/images/*_x-feature.png "$out/feature-1024x500.png"
rm -f app/src/test/snapshots/images/*.png     # the README's own are drawn by scripts/screenshots.sh, at their own size
# Play rounds the icon's corners itself, so the square is filled to its edges with the icon's own dark
rsvg-convert -w 512 -h 512 -b '#15130f' docs/icon.svg -o "$out/icon-512.png"
ls -1 "$out"
