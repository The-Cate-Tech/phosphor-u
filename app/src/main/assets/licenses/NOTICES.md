# Phosphor U: licences

Phosphor U is free software: GPL-3.0-or-later. Copyright (C) 2026 Dennis Godowsky.
You may use, study, share and change it under the terms of the GNU General Public License,
version 3 or any later version (COPYING.txt). It comes with no warranty.

The source of this app, exactly as built, is at
https://github.com/The-Cate-Tech/phosphor-u under the tag of its version.
llama.cpp is built from its own source at the commit pinned in
app/src/main/cpp/CMakeLists.txt; the voice and sherpa-onnx are fetched by
scripts/fetch-u-parts.sh, pinned by SHA-256. GitHub's build log for the tag shows how
this APK was made.

"Phosphor" and the CRT icon are names and marks of Cate-Tech (TRADEMARKS.md in the source).

## What's inside, and their licences

| Part | Licence | Text |
|---|---|---|
| llama.cpp and ggml, release b13019 (the ggml authors) | MIT | MIT-and-public-domain.txt |
| nlohmann/json (Niels Lohmann), inside llama.cpp | MIT | MIT-and-public-domain.txt |
| cpp-httplib (yhirose), inside llama.cpp | MIT | MIT-and-public-domain.txt |
| subprocess.h (sheredom), inside llama.cpp | public domain (Unlicense) | MIT-and-public-domain.txt |
| KleidiAI 1.32.0 (Arm Limited), inside llama.cpp | Apache-2.0 | Apache-2.0.txt |
| LiteRT-LM 0.16.1 for Android, with LiteRT (Google) | Apache-2.0, with its third-party notices | litert-lm/LICENSE, litert-lm/THIRD_PARTY_NOTICE.txt |
| sherpa-onnx 1.13.8 (Xiaomi Corporation and the k2-fsa authors) | Apache-2.0 | Apache-2.0.txt |
| ONNX Runtime 1.28 (Microsoft), inside sherpa-onnx | MIT, with its third-party notices | onnxruntime/LICENSE, onnxruntime/ThirdPartyNotices.txt |
| Moonshine Base English model (Useful Sensors), converted to ONNX by k2-fsa | MIT | MIT-and-public-domain.txt |
| Silero VAD model (the Silero Team) | MIT | MIT-and-public-domain.txt |
| Kokoro 82M v0.19 model (hexgrad), converted to ONNX by k2-fsa | Apache-2.0 | ../voice/kokoro/LICENSE |
| espeak-ng data (the espeak-ng authors), with Kokoro | GPL-3.0-or-later | COPYING.txt; source: https://github.com/espeak-ng/espeak-ng |
| ONNX Runtime's C header, 1.17.3 (Microsoft), to call the ONNX Runtime above | MIT | onnxruntime/LICENSE |
| PdfBox-Android 2.0.27.0 (Tom Roush), a port of Apache PDFBox and FontBox 2.0.27 (the Apache Software Foundation) | Apache-2.0, with its notices and the licences of the fonts and character maps in it | pdfbox/LICENSE, pdfbox/FONTBOX-LICENSE.txt, pdfbox/NOTICE.txt |
| Bouncy Castle 1.87 (the Legion of the Bouncy Castle), used by PdfBox-Android, and by the app to lock backups (Argon2id) | MIT | MIT-and-public-domain.txt |
| Inter 4.1, the typeface (The Inter Project Authors) | SIL Open Font License 1.1 | inter/OFL.txt |
| gson (Google), used by LiteRT-LM | Apache-2.0 | Apache-2.0.txt |
| AndroidX, Jetpack Compose with Material 3 (Google) | Apache-2.0 | Apache-2.0.txt |
| Kotlin standard library, kotlinx.coroutines, kotlinx.serialization (JetBrains) | Apache-2.0 | Apache-2.0.txt |

All of them allow being part of a GPL-3.0 app. The models you download or import are
yours to choose; each comes with its own licence on its Hugging Face page. Phosphor Pixel's
sprite model, mini-pixel-art (AnticPan), is one of them: MIT, in MIT-and-public-domain.txt.
