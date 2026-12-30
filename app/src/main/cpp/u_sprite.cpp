// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
#include "u_sprite.h"

#include <dlfcn.h>

#include "third_party/onnxruntime/onnxruntime_c_api.h"

namespace phosphor_u {

namespace {
constexpr size_t PX = 4 * 16 * 16;
constexpr size_t WORDS = 12;
}  // namespace

std::string Sprites::why(void * status) {
    if (!status) return "";
    auto * s = static_cast<OrtStatus *>(status);
    std::string m = api_->GetErrorMessage(s);
    api_->ReleaseStatus(s);
    return m.empty() ? "ONNX Runtime failed" : m;
}

std::string Sprites::load(const std::string & model, const std::string & library, int threads) {
    void * lib = dlopen(library.c_str(), RTLD_NOW | RTLD_LOCAL);
    if (!lib) return "ONNX Runtime isn't there";
    auto base = reinterpret_cast<const OrtApiBase * (*) ()>(dlsym(lib, "OrtGetApiBase"));
    // version 17 of the interface: later runtimes keep every older one
    api_ = base ? base()->GetApi(17) : nullptr;
    if (!api_) return "this ONNX Runtime is too old";
    std::string e = why(api_->CreateEnv(ORT_LOGGING_LEVEL_ERROR, "phosphor-pixel", &env_));
    if (!e.empty()) return e;
    why(api_->DisableTelemetryEvents(env_));
    OrtSessionOptions * o = nullptr;
    e = why(api_->CreateSessionOptions(&o));
    if (!e.empty()) return e;
    e = why(api_->SetIntraOpNumThreads(o, threads));
    if (e.empty()) e = why(api_->CreateSession(env_, model.c_str(), o, &session_));
    api_->ReleaseSessionOptions(o);
    if (e.empty()) e = why(api_->CreateCpuMemoryInfo(OrtArenaAllocator, OrtMemTypeDefault, &memory_));
    return e;
}

std::string Sprites::run(const std::vector<float> & z, float t, const std::vector<int64_t> & ids,
                         std::vector<float> & out) {
    if (!session_ || !memory_) return "the sprite model isn't loaded";
    const size_t n = z.size() / PX;
    if (n == 0 || z.size() != n * PX || ids.size() != n * WORDS) return "wrong sizes";
    std::vector<float> ts(n, t);
    const int64_t zs[] = {(int64_t) n, 4, 16, 16}, tn[] = {(int64_t) n}, is[] = {(int64_t) n, (int64_t) WORDS};
    OrtValue * in[3] = {nullptr, nullptr, nullptr};
    OrtValue * res = nullptr;
    std::string e = why(api_->CreateTensorWithDataAsOrtValue(memory_, const_cast<float *>(z.data()), z.size() * sizeof(float),
                                                             zs, 4, ONNX_TENSOR_ELEMENT_DATA_TYPE_FLOAT, &in[0]));
    if (e.empty()) e = why(api_->CreateTensorWithDataAsOrtValue(memory_, ts.data(), ts.size() * sizeof(float), tn, 1,
                                                                ONNX_TENSOR_ELEMENT_DATA_TYPE_FLOAT, &in[1]));
    if (e.empty()) e = why(api_->CreateTensorWithDataAsOrtValue(memory_, const_cast<int64_t *>(ids.data()), ids.size() * sizeof(int64_t),
                                                                is, 2, ONNX_TENSOR_ELEMENT_DATA_TYPE_INT64, &in[2]));
    const char * names[] = {"z", "t", "cap_ids"};
    const char * outs[] = {"x"};
    if (e.empty()) e = why(api_->Run(session_, nullptr, names, in, 3, outs, 1, &res));
    if (e.empty()) {
        // the size is asked, not assumed: a different model must not be read past its end
        OrtTensorTypeAndShapeInfo * info = nullptr;
        size_t count = 0;
        ONNXTensorElementDataType type = ONNX_TENSOR_ELEMENT_DATA_TYPE_UNDEFINED;
        e = why(api_->GetTensorTypeAndShape(res, &info));
        if (e.empty()) e = why(api_->GetTensorShapeElementCount(info, &count));
        if (e.empty()) e = why(api_->GetTensorElementType(info, &type));
        if (info) api_->ReleaseTensorTypeAndShapeInfo(info);
        if (e.empty() && (count != z.size() || type != ONNX_TENSOR_ELEMENT_DATA_TYPE_FLOAT)) e = "that isn't the sprite model";
        float * d = nullptr;
        if (e.empty()) e = why(api_->GetTensorMutableData(res, (void **) &d));
        if (e.empty()) out.assign(d, d + count);
    }
    if (res) api_->ReleaseValue(res);
    for (auto * v : in) if (v) api_->ReleaseValue(v);
    return e;
}

Sprites::~Sprites() {
    if (!api_) return;
    if (memory_) api_->ReleaseMemoryInfo(memory_);
    if (session_) api_->ReleaseSession(session_);
    if (env_) api_->ReleaseEnv(env_);
}

}  // namespace phosphor_u
