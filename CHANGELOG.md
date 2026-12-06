# Changelog

Phosphor U's own changes. Until 0.18.5 the app was released with Phosphor, from
Phosphor's repository; those entries are the app's parts of Phosphor's changelog.

## 0.18.6 (2026-12-06): its own repository

- **Phosphor U has its own repository**, moved from Phosphor's `android-u/` with its
  whole history. Releases are published here now:
  [Phosphor-U.apk](https://github.com/The-Cate-Tech/phosphor-u/releases/latest/download/Phosphor-U.apk)
  is always the newest. Same package and signing key, so it updates over 0.18.5 and keeps
  your chats and models. Why: [docs/DECISIONS.md](https://github.com/The-Cate-Tech/phosphor-u/blob/main/docs/DECISIONS.md#its-own-repository-0186).
- **Screenshots in the README**, drawn from the real screens with sample data
  (Paparazzi, no phone or emulator); `scripts/screenshots.sh` redraws them.
- **Its own build and release**: every push fetches the pinned parts and runs the tests,
  the licence check and a debug build; `scripts/tag-release.sh` tags a release, and
  GitHub builds, signs and publishes it with `SHA256SUMS`, its notes taken from this file.
- Downloads identify themselves as `PhosphorU/0.18` with this repository's address, and
  the app's notices point here for its source.

## 0.18.5 (2026-12-05): the Models crash fixed; a model to start with

- **Phosphor U closed when you opened Models**, every time, once a model was downloaded:
  the downloaded file and its entry in the download list used the same key in one list,
  and Compose stops the app on a repeated key. They're kept apart now.
- **A crash report** is kept on the phone and shown at the next start, with Copy.
- **A model to start with.** The first start offers Gemma 4 E2B Heretic (Google's
  phone-sized Gemma 4 with its refusals removed, Apache-2.0, 3.4 GB) as one tap; it loads
  itself when the download is done. Too big to ship inside the APK, and no Heretic model
  exists for LiteRT, so it's a GGUF on llama.cpp.
- **Downloads are checked.** A model with a known SHA-256 is checked before it becomes a
  model; a broken or swapped download is deleted and said so.

## 0.18.3 (2026-12-05): Phosphor U

The first release: models on your phone itself, offline.

- **Two engines.** llama.cpp (b13019, built from source with the NDK, ARM's KleidiAI
  kernels) runs any GGUF on the CPU. Google's LiteRT-LM runs `.litertlm` models (Gemma
  and the others Google converts) on the GPU, falling back to the CPU. The Tensor TPU
  isn't usable: Google's Tensor SDK is a sign-up beta that only lets in apps on its
  allowlist.
- **The model's own chat template** (Jinja, through llama.cpp's common library) builds
  the prompt, with its thinking switch: Qwen3's Off really is off, and gpt-oss's Low,
  Medium and High reach it as `reasoning_effort`. The thought streams apart from the
  answer, and the conversation the model already read is kept between turns, so only the
  new message is read.
- **Personalities**: Assistant, Creative, Teacher, Terminal coach, Writer, Storyteller
  and Plain, the same instructions as Phosphor on the computer, and your own (name,
  instructions, temperature, length, thinking, voice). Each chat keeps its own.
- **Voice, built in**: Whisper tiny.en listens (hold the mic), Kokoro reads answers out
  loud a sentence at a time as they stream (11 voices). Both through sherpa-onnx, in the
  APK, so voice works offline from the first start.
- **Models**: import a `.gguf` or `.litertlm` from the phone, or download one of a short
  list from Hugging Face, only when you tap Download (a cut-off download resumes). Gated
  ones (Gemma's licence) open their page instead: Phosphor U never signs in for you.
- Its own icon: the CRT with a **U**.
- **It carries its licences**: the GPL text, where its source is, and every licence and
  notice its parts ask for, on a Licences screen (Settings → Licences and source).
- The engine is tested on a computer against a real model
  (`app/src/main/cpp/test/host-test.sh`): thought and answer apart, no template tags in
  the answer, earlier turns reused, stop works.
