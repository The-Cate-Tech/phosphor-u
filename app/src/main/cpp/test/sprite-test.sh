#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
# Phosphor Pixel's native side, run on this computer against the real sprite model:
#   app/src/main/cpp/test/sprite-test.sh MODEL.onnx
# Needs a C++ compiler and Python with onnxruntime and numpy.
set -euo pipefail
here="$(cd "$(dirname "$0")/.." && pwd)"
model="${1:?usage: sprite-test.sh MODEL.onnx}"
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
lib=$(python3 - "$model" "$tmp/case.bin" <<'PY'
import glob, os, sys
import numpy as np, onnxruntime as ort
rng = np.random.default_rng(7)
z = rng.standard_normal((2, 4, 16, 16), dtype=np.float32)
ids = np.zeros((2, 12), np.int64); ids[0, :3] = [13, 40, 41]; ids[1, 0] = 2
t = np.float32(0.6)
x = ort.InferenceSession(sys.argv[1], providers=["CPUExecutionProvider"]).run(None, {"z": z, "t": np.full(2, t), "cap_ids": ids})[0]
with open(sys.argv[2], "wb") as f:
    f.write(z.tobytes() + t.tobytes() + ids.tobytes() + x.astype(np.float32).tobytes())
print(glob.glob(os.path.join(os.path.dirname(ort.__file__), "capi", "libonnxruntime.so*"))[0])
PY
)
c++ -std=c++17 -Wall -O1 -fsanitize=address,undefined "$here/u_sprite.cpp" "$here/test/sprite_test.cpp" -o "$tmp/t" -ldl
ASAN_OPTIONS=detect_leaks=0 "$tmp/t" "$model" "$lib" "$tmp/case.bin"
