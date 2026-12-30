// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
//
// The sprite model's native side on a computer. test/sprite-test.sh writes the input and
// the answer it should give with Microsoft's own Python runtime, then runs this.
//   sprite_test MODEL.onnx LIBONNXRUNTIME.so CASE.bin   (z, t, ids, x for 2 pictures)
#include <cmath>
#include <cstdio>
#include <vector>

#include "../u_sprite.h"

int main(int argc, char ** argv) {
    if (argc < 4) return 2;
    phosphor_u::Sprites s;
    std::vector<float> none;
    if (s.run(std::vector<float>(1024), 1, std::vector<int64_t>(12), none).empty()) { std::puts("FAIL: ran without a model"); return 1; }
    if (phosphor_u::Sprites().load("/nonexistent.onnx", argv[2], 2).empty()) { std::puts("FAIL: a missing model loaded"); return 1; }
    if (phosphor_u::Sprites().load(argv[1], "/nonexistent.so", 2).empty()) { std::puts("FAIL: a missing runtime loaded"); return 1; }
    std::string e = s.load(argv[1], argv[2], 2);
    if (!e.empty()) { std::printf("FAIL: %s\n", e.c_str()); return 1; }
    std::vector<float> z(2048), want(2048), got;
    std::vector<int64_t> ids(24);
    float t = 0;
    FILE * f = std::fopen(argv[3], "rb");
    if (!f) return 2;
    size_t n = std::fread(z.data(), 4, 2048, f) + std::fread(&t, 4, 1, f) + std::fread(ids.data(), 8, 24, f) + std::fread(want.data(), 4, 2048, f);
    std::fclose(f);
    if (n != 2048 + 1 + 24 + 2048) { std::puts("FAIL: a short case file"); return 1; }
    e = s.run(z, t, ids, got);
    if (!e.empty()) { std::printf("FAIL: %s\n", e.c_str()); return 1; }
    float worst = 0;
    for (size_t i = 0; i < want.size(); i++) worst = std::fmax(worst, std::fabs(want[i] - got[i]));
    std::printf("furthest from Microsoft's Python runtime: %g\n", worst);
    if (!(worst < 1e-3f)) { std::puts("FAIL"); return 1; }
    if (s.run(std::vector<float>(100), t, ids, got).empty()) { std::puts("FAIL: took a wrong size"); return 1; }
    std::puts("sprite model: all passed");
    return 0;
}
