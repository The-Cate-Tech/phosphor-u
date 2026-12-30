// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
//
// Phosphor Pixel's sprite model, run by the ONNX Runtime the voice already brings
// (libonnxruntime.so, inside sherpa-onnx): opened by name while running, so the app
// carries one copy of it and is linked to none. Plain C++, tested on a computer too
// (test/sprite_test.cpp).
#pragma once

#include <cstdint>
#include <string>
#include <vector>

struct OrtApi;
struct OrtEnv;
struct OrtSession;
struct OrtMemoryInfo;

namespace phosphor_u {

class Sprites {
  public:
    ~Sprites();
    // empty when loaded, else why not. library: libonnxruntime.so, by name or by path
    std::string load(const std::string & model, const std::string & library, int threads);
    // one step: n pictures of 4x16x16 (z) at time t, n captions of 12 word numbers (ids),
    // gives n pictures into out. Empty, or why not.
    std::string run(const std::vector<float> & z, float t, const std::vector<int64_t> & ids,
                    std::vector<float> & out);

  private:
    std::string why(void * status);
    const OrtApi * api_ = nullptr;
    OrtEnv * env_ = nullptr;
    OrtSession * session_ = nullptr;
    OrtMemoryInfo * memory_ = nullptr;
};

}  // namespace phosphor_u
