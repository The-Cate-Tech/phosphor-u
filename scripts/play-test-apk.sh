#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2027 Dennis Godowsky
#
# Makes one APK out of the Play Edition's bundle, to try on a phone before anything goes to
# Google Play: the same shrunk code and the same voice pack that Play would deliver, in one
# file Android can install. Google's bundletool does it ("universal" mode), at a pinned
# version checked by SHA-256.
#
#   scripts/play-test-apk.sh [BUNDLE.aab] [OUT.apk]
#
# The APK is signed with a key made on the spot and thrown away. That is fine for a test
# and useless for anything else: it can't update, or be updated by, the app from Play, so
# uninstall it before installing the Play Edition from Play. It is not a release: don't
# hand it out as one.
# Needs java and curl.
set -euo pipefail
root=$(cd "$(dirname "$0")/.." && pwd)
bundle=${1:-$root/app/build/outputs/bundle/playRelease/app-play-release.aab}
out=${2:-$root/dist/Phosphor-U-Play-test.apk}
[ -f "$bundle" ] || { echo "no bundle at $bundle: ./gradlew bundlePlayRelease first" >&2; exit 1; }

cache="${PHOSPHOR_U_CACHE:-$HOME/.cache/phosphor-u}"
mkdir -p "$cache" "$(dirname "$out")"
tool="$cache/bundletool-all-1.18.1.jar"
sum=675786493983787ffa11550bdb7c0715679a44e1643f3ff980a529e9c822595c
if [ ! -f "$tool" ] || ! echo "$sum  $tool" | sha256sum -c --quiet - 2>/dev/null; then
    echo "fetching bundletool 1.18.1" >&2
    curl -fL --retry 3 -o "$tool.part" https://github.com/google/bundletool/releases/download/1.18.1/bundletool-all-1.18.1.jar
    echo "$sum  $tool.part" | sha256sum -c --quiet - || { rm -f "$tool.part"; echo "checksum mismatch: bundletool" >&2; exit 1; }
    mv "$tool.part" "$tool"
fi

work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
pass=$(head -c 24 /dev/urandom | base64 | tr -dc 'A-Za-z0-9')
keytool -genkeypair -keystore "$work/test.jks" -alias test -keyalg RSA -keysize 2048 -validity 30 \
    -storepass "$pass" -keypass "$pass" -dname "CN=Phosphor U Play Edition test build, O=Not for release" >/dev/null 2>&1
java -jar "$tool" build-apks --bundle="$bundle" --output="$work/test.apks" --mode=universal \
    --ks="$work/test.jks" --ks-key-alias=test --ks-pass="pass:$pass" --key-pass="pass:$pass" >/dev/null
unzip -q -o "$work/test.apks" universal.apk -d "$work"
mv "$work/universal.apk" "$out"
chmod 644 "$out"
touch "$out"
echo "Wrote $out ($(du -h "$out" | cut -f1)): the Play Edition as Play would deliver it, signed with a throwaway key."
echo "Install it on a phone to test; uninstall it before installing from Play."
