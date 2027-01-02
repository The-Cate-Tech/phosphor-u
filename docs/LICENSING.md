# Licensing

Phosphor U is free software: **GPL-3.0-or-later**, copyright Dennis Godowsky. The full
text is [LICENSE](../LICENSE). "Phosphor" and "Cate-Tech" as names are covered by
[TRADEMARKS.md](../TRADEMARKS.md): the code is yours to use under the GPL; the names say
who made a build.

## What's inside the APK, and under what

Every part is under a licence that allows it inside a GPL-3.0 app: Apache-2.0, MIT and
public domain flow into GPL-3.0, espeak-ng's data is GPL-3.0 itself, and a font under the
SIL Open Font License may be bundled with software under any licence.

| Part | Licence | Used for |
|---|---|---|
| [llama.cpp](https://github.com/ggml-org/llama.cpp) b13019 (with ggml, its common library, minja/Jinja, nlohmann/json, cpp-httplib) | MIT | running GGUF models on the phone's CPU |
| ARM KleidiAI (through ggml) | Apache-2.0 | fast quantized maths on ARM |
| [LiteRT-LM](https://github.com/google-ai-edge/LiteRT-LM) 0.16.1 for Android, with LiteRT | Apache-2.0 | running `.litertlm` models on the GPU or CPU |
| [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) 1.13.8 for Android | Apache-2.0 | running Moonshine, Silero VAD and Kokoro |
| ONNX Runtime (inside sherpa-onnx) | MIT | the neural-network runtime under sherpa-onnx |
| Moonshine Base English (Useful Sensors; ONNX int8 conversion by k2-fsa) | MIT | listening (Whisper tiny.en until 0.19.0) |
| Silero VAD (the Silero Team) | MIT | hearing where speech starts and stops |
| Kokoro 82M v0.19 (hexgrad; ONNX int8 conversion by k2-fsa) | Apache-2.0 | speaking |
| espeak-ng data (inside the Kokoro package) | GPL-3.0-or-later | turning words into sounds for Kokoro; source: https://github.com/espeak-ng/espeak-ng |
| ONNX Runtime's C header 1.17.3 (`app/src/main/cpp/third_party/onnxruntime/`) | MIT | calling the ONNX Runtime above for Phosphor Pixel |
| [PdfBox-Android](https://github.com/TomRoush/PdfBox-Android) 2.0.27.0 (Apache PDFBox and FontBox) | Apache-2.0 | the text of a PDF, for asking a file |
| [Bouncy Castle](https://www.bouncycastle.org) 1.87 | MIT | used by PdfBox-Android for locked PDFs, and by the app for Argon2id when a backup is locked (0.22.0). PdfBox asks for 1.72; the app builds with a current one |
| [Inter](https://rsms.me/inter/) 4.1 (four weights, `app/src/main/res/font/`) | SIL Open Font License 1.1 | the app's typeface (0.22.0). The OFL allows bundling in any software, GPL included; the fonts are unmodified and the licence travels with them |
| gson | Apache-2.0 | used by LiteRT-LM |
| AndroidX, Jetpack Compose with Material 3, Kotlin, kotlinx.coroutines, kotlinx.serialization | Apache-2.0 | the app itself |

The large parts are fetched at build time by `scripts/fetch-u-parts.sh`, each pinned by
SHA-256; llama.cpp by CMake at a pinned commit (`app/src/main/cpp/CMakeLists.txt`).

Paparazzi (Apache-2.0) is used only to draw the README's screenshots on a computer, and
Robolectric (MIT), AndroidX Test (Apache-2.0) and ONNX Runtime for Java (MIT) only to run tests there. They are test
tools, and nothing of them is in the APK. How answers are formatted, the backup and the
story format are this app's own code: 0.20.0 added no library to it.

The Play Edition's release is shrunk by R8, which is part of Android's build tools, and
`scripts/play-test-apk.sh` fetches Google's bundletool (Apache-2.0), pinned by SHA-256, to
make a test APK from a bundle. Both work on the app from outside: neither is in it, and
0.22.1 added no library either.

**Models you download** are not part of the app. Each carries its own licence on its
Hugging Face page; the app's download list names it (the starter, Gemma 4 E2B Heretic,
is Apache-2.0; the Play Edition's starter, Gemma 4 E2B in unsloth's GGUF conversion, is
Apache-2.0 too).

**The sprite model isn't in the app either.** Phosphor Pixel downloads
[mini-pixel-art](https://huggingface.co/AnticPan/mini-pixel-art) when you ask for it. Its
code and weights are MIT. Its only training data was
[Pixel Art Atlas 1.4M](https://huggingface.co/datasets/Angais/pixel-art-atlas-1.4m), released as CC0,
whose pictures were made with the Krea 2 image model; the data's author says CC0 doesn't override
[Krea's own licence](https://www.krea.ai/krea-2-licensing). That licence says who made a picture owns it,
and limits commercial use to companies under $1,000,000 a year. Whether any of it reaches a
model trained on such pictures is not settled, so the app says where the model comes from
before you download it, and doesn't ship it. `app/src/test/resources/sprites.txt` and one
README picture hold sprites it made. This is a plain reading, not legal advice.

Stick figures and step diagrams use no image model: the app's own code draws them.

## What the APK carries, and why

An APK is a distribution of its own, so it carries everything the licences of its parts
ask for, inside it (`app/src/main/assets/licenses/`), shown on its **Licences** screen
(Settings → Licences and source):

| Obligation | How |
|---|---|
| The GPL text goes with the app | `COPYING.txt`, the same text as `LICENSE` |
| Where the source is | `NOTICES.md` names this repository and the version's tag; GitHub's build log shows the APK made from it. The native code is built from llama.cpp's source at a pinned commit; the fetched parts are pinned by SHA-256 |
| Apache-2.0: the licence, and any NOTICE file | `Apache-2.0.txt`; LiteRT-LM's `LICENSE` and its 2 MB `THIRD_PARTY_NOTICE.txt` (`litert-lm/`, taken from the pinned library itself) |
| MIT: each copyright line with the permission notice | `MIT-and-public-domain.txt`: llama.cpp/ggml, nlohmann/json, cpp-httplib, Moonshine, Silero VAD, and subprocess.h's public-domain dedication, copied from their own files |
| ONNX Runtime's own third-party notices (protobuf, abseil and more, inside sherpa-onnx) | `onnxruntime/LICENSE` and `onnxruntime/ThirdPartyNotices.txt`, from ONNX Runtime 1.28.0's release (the library inside sherpa-onnx 1.13.8 is 1.28.2, whose notices weren't published apart from it) |
| GPL data inside the app: espeak-ng's dictionaries | covered by `COPYING.txt`; `NOTICES.md` names espeak-ng's source |
| The voice models | Kokoro's licence is `voice/kokoro/LICENSE` in the APK; Moonshine's is `voice/moonshine/LICENSE` and, with Silero VAD's, in the MIT file |

## Keeping it true

`scripts/check-licences.py` runs before every build on GitHub and fails when:

- a library is added to `app/build.gradle.kts` without a line in `NOTICES.md`
- a file `NOTICES.md` names isn't in the app (after `scripts/fetch-u-parts.sh`)
- `COPYING.txt` differs from `LICENSE`

So a new dependency can't arrive without its licence travelling with it.

## How it's written

Phosphor U is written by Dennis Godowsky with Claude, Anthropic's AI model, as a
programming assistant. Commits made that way say so in an `Assisted-by` line (a
`Co-Authored-By` line until 0.20.0). Dennis
directs the design, decides, tests on his own phone and owns the result.
