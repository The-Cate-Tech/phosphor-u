#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Dennis Godowsky
#
# The parts of Phosphor U too big for git, at pinned versions, checked against SHA-256
# before they are unpacked:
#   sherpa-onnx 1.13.8 for Android (Apache-2.0): runs Moonshine, Silero VAD and Kokoro
#   Moonshine Base English, int8 (MIT, Useful Sensors; converted by k2-fsa): listens
#   Silero VAD (MIT, the Silero Team): hears where speech starts and stops (Talk mode)
#   Kokoro 82M v0.19, int8 (Apache-2.0, hexgrad; converted by k2-fsa): speaks
#   LiteRT-LM 0.16.1's licence and notices, for the APK's licences screen
# Run once before building (CI runs it too). Re-running skips what's there.
set -euo pipefail
root="$(cd "$(dirname "$0")/.." && pwd)"
app="$root/app"
cache="${PHOSPHOR_U_CACHE:-$HOME/.cache/phosphor-u}"
mkdir -p "$cache" "$app/libs" "$root/voice/src/main/assets/voice"

fetch() {  # url sha256 -> path in the cache
    local url="$1" sum="$2" out="$cache/$(basename "$1")"
    if [ ! -f "$out" ] || ! echo "$sum  $out" | sha256sum -c --quiet - 2>/dev/null; then
        echo "fetching $(basename "$url")" >&2
        curl -fL --retry 3 -o "$out.part" "$url"
        echo "$sum  $out.part" | sha256sum -c --quiet - || { rm -f "$out.part"; echo "checksum mismatch: $url" >&2; exit 1; }
        mv "$out.part" "$out"
    fi
    echo "$out"
}

gh=https://github.com/k2-fsa/sherpa-onnx/releases/download
aar=$(fetch "$gh/v1.13.8/sherpa-onnx-1.13.8.aar" 633c24321e06b1fe79feafa03ea16cbc0f8a286641e2da3559bac91bdb13bd96)
cp "$aar" "$app/libs/"

voice="$root/voice/src/main/assets/voice"
# Whisper tiny.en until 0.19.0: Moonshine Base makes a third fewer mistakes and is quicker
# on short sentences (docs/DECISIONS.md, Voice). The old folder goes so it can't ship.
rm -rf "$voice/whisper"
if [ ! -f "$voice/moonshine/encode.int8.onnx" ]; then
    m=$(fetch "$gh/asr-models/sherpa-onnx-moonshine-base-en-int8.tar.bz2" 21870cecaa2e44e4e2bf63e02d1072bed183ccd10284871353bd9d24dad14e5e)
    tmp=$(mktemp -d)
    d=sherpa-onnx-moonshine-base-en-int8
    tar xjf "$m" -C "$tmp" $d/preprocess.onnx $d/encode.int8.onnx $d/uncached_decode.int8.onnx \
        $d/cached_decode.int8.onnx $d/tokens.txt $d/LICENSE
    rm -rf "$voice/moonshine"
    mv "$tmp/$d" "$voice/moonshine"
    rm -rf "$tmp"
fi
if [ ! -f "$voice/vad/silero_vad.onnx" ]; then
    v=$(fetch "$gh/asr-models/silero_vad.onnx" 9e2449e1087496d8d4caba907f23e0bd3f78d91fa552479bb9c23ac09cbb1fd6)
    mkdir -p "$voice/vad"
    cp "$v" "$voice/vad/silero_vad.onnx"
fi
if [ ! -f "$voice/kokoro/model.int8.onnx" ]; then
    k=$(fetch "$gh/tts-models/kokoro-int8-en-v0_19.tar.bz2" c9f0dd393615805b0bab050c340834d5e684e732aec91c0e860cd30e982c08bd)
    tmp=$(mktemp -d)
    tar xjf "$k" -C "$tmp"
    rm -rf "$voice/kokoro"
    mv "$tmp/kokoro-int8-en-v0_19" "$voice/kokoro"
    rm -f "$voice/kokoro/README.md"
    rm -rf "$tmp"
fi
# LiteRT-LM's licence and third-party notices travel inside the APK (Apache-2.0 asks it);
# they come from the same pinned library Gradle builds with
lic="$app/src/main/assets/licenses/litert-lm"
if [ ! -f "$lic/THIRD_PARTY_NOTICE.txt" ]; then
    l=$(fetch https://dl.google.com/android/maven2/com/google/ai/edge/litertlm/litertlm-android/0.16.1/litertlm-android-0.16.1.aar e407719c1a29f2685fcb6aa3feea0b9f7155fe316c66dae053c1b5b2f54cda73)
    mkdir -p "$lic"
    unzip -o -q -j "$l" LICENSE THIRD_PARTY_NOTICE.txt -d "$lic"
fi
echo "Phosphor U's parts are in place:"
du -sh "$app/libs" "$voice/moonshine" "$voice/vad" "$voice/kokoro"
