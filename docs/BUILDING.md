# Building Phosphor U

The source, the build, the pictures and the releases. Back to the [README](../README.md).

## What's where

| Path | What it is |
|---|---|
| `app/src/main/cpp/u_engine.cpp` | the llama.cpp engine: the model's own chat template, thought apart from the answer, earlier turns reused |
| `app/src/main/cpp/jni.cpp` | the bridge from Kotlin to the engine |
| `app/src/main/cpp/CMakeLists.txt` | builds llama.cpp from source at a pinned commit |
| `app/src/main/cpp/test/host-test.sh` | the engine run on a computer against a real model |
| `app/src/main/java/org/catetech/phosphor/u/engine/` | the two engines behind one interface: `LlamaEngine.kt`, `LiteRtEngine.kt`; `ThinkSplitter.kt` |
| `.../u/voice/` | `Voice.kt`: Moonshine and Silero VAD (listening, Talk) and Kokoro (speaking), through sherpa-onnx; `SpeechText.kt`: what of an answer is read out |
| `.../u/data/` | chats, personalities, characters and card import (`Characters.kt`), settings (JSON in the app's private storage), the download list (`Catalog.kt`), chats and stories as Markdown (`Handoff.kt`), the backup (`Backup.kt`) |
| `.../u/UViewModel.kt`, `.../u/ui/` | the app's state; its screens (`Home.kt`, `Screens.kt`, `More.kt`), its icons (`Icons.kt`, drawn by the app) and how answers are formatted (`Markdown.kt`) |
| `.../u/data/Instant.kt` | what the app answers itself: sums, units, dates, timers |
| `.../u/data/Memory.kt`, `Vault.kt` | About you; the locked backup's format, and the connection list |
| `.../u/AssistActivity.kt` | the assistant window |
| `app/src/direct/`, `app/src/play/` | what differs between the two editions: `Edition.kt` in each |
| `voice/` | the voice files as a module: inside the APK for the GitHub edition, an asset pack for Play |
| `docs/play/`, `play-edition/`, `scripts/make-play-repo.sh`, `scripts/play-graphics.sh` | everything for Google Play, and how the Play Edition's repository is made |
| `.../u/Tools.kt`, `.../u/ui/ToolScreens.kt` | actions on text, brain dumps and Phosphor Pixel: what they do, and their screens |
| `.../u/ActionActivity.kt`, `.../u/UApp.kt` | the window over other apps; the one state, and one model, that both windows share |
| `.../u/data/Actions.kt`, `Notes.kt`, `Docs.kt`, `PdfText.kt` | the instructions and the checks on what comes back; finding the right part of a file |
| `.../u/pixel/` | the sprite model's steps, painting, and the stick-figure drawing code |
| `app/src/main/cpp/u_sprite.cpp` | the sprite model on the ONNX Runtime the voice already brings |
| `.../u/CrashLog.kt` | keeps the last crash on the phone for the next start |
| `app/src/main/assets/licenses/` | the licence texts the app carries and shows |
| `app/src/test/` | unit tests and `Screenshots.kt` |
| `docs/screenshots/` | the README's pictures, from `scripts/screenshots.sh` |
| `scripts/fetch-u-parts.sh` | fetches sherpa-onnx, LiteRT-LM's notices, Moonshine, Silero VAD and Kokoro, each pinned by SHA-256 |
| `scripts/check-licences.py` | fails the build when a dependency has no licence in the app |
| `scripts/tag-release.sh`, `scripts/release_notes.py` | making a release (below) |
| `.github/workflows/build.yml` | tests every push; builds, signs and publishes a tagged release |

## Building

Builds on Linux, for the phone. Needs JDK 17 or 21 (Rocky and RHEL 10 have 21), the Android SDK (platform 35) and NDK 27.2.12479018 (Gradle installs it).

```bash
git clone https://github.com/The-Cate-Tech/phosphor-u.git
cd phosphor-u
scripts/fetch-u-parts.sh          # sherpa-onnx, Moonshine, Silero VAD and Kokoro, pinned by SHA-256
echo "sdk.dir=$HOME/Android/Sdk" > local.properties
./gradlew testDirectDebugUnitTest assembleDirectDebug
```

The Play Edition is the same with `Play` for `Direct`: `testPlayDebugUnitTest`,
`assemblePlayDebug` (an APK to try on a phone), `bundlePlayRelease` (the bundle for Play).

llama.cpp is fetched by CMake at the commit pinned in `app/src/main/cpp/CMakeLists.txt`
(set `LLAMA_SRC` to a checkout of it to build offline). The APK is about 540 MB, nearly
all of it the voice (Moonshine 274 MB, Kokoro 152 MB). `fetch-u-parts.sh` keeps what it
downloads in `~/.cache/phosphor-u`, so a second build fetches nothing.

The engine can be tested on a computer against a real model, without a phone:

```bash
app/src/main/cpp/test/host-test.sh ~/Phosphor/models/Qwen3-1.7B-Q4_K_M.gguf
```

## Screenshots

`scripts/screenshots.sh` redraws `docs/screenshots/` (and `scripts/play-graphics.sh` the
Play listing's pictures in `docs/play/graphics/`) from the real screens, on the
computer, with no phone and no emulator: [Paparazzi](https://github.com/cashapp/paparazzi)
runs Compose with Android's own layout library on the JVM. The sample data is in
`app/src/test/java/org/catetech/phosphor/u/Screenshots.kt`: made-up chats and model
files. `UViewModel` takes that state directly; no model is loaded and nothing on a phone
is read or written.

## Releases and signing

Android installs an update only when it's signed with the same key as the version already
installed. Phosphor U uses the same release key as Phosphor Link (its README has how to
make one), kept off GitHub except as encrypted secrets: `PHOSPHOR_KEYSTORE_B64`,
`PHOSPHOR_KEYSTORE_PASSWORD`, `PHOSPHOR_KEY_ALIAS` and `PHOSPHOR_KEY_PASSWORD`. Without
them a tag fails loudly rather than publishing an APK signed with a throwaway key.

**Making a release:** raise `versionCode` and `versionName` in `app/build.gradle.kts`,
add a `## X.Y.Z (date): ...` entry to CHANGELOG.md, commit and push, then:

```bash
scripts/tag-release.sh
```

It checks that the CHANGELOG has the entry, that nothing is uncommitted and that main is
pushed, then pushes the tag `vX.Y.Z`. GitHub fetches the pinned parts, runs the tests,
checks the tag matches `versionName`, builds and signs the APK, and publishes the release
with `Phosphor-U-X.Y.Z.apk`, `Phosphor-U.apk` and `SHA256SUMS`, its notes taken from the
CHANGELOG entry.

To sign on your own computer instead, write `keystore.properties` (in `.gitignore`;
never commit it) with `storeFile`, `storePassword`, `keyAlias` and `keyPassword`, then
`./gradlew assembleDirectRelease`. The Play Edition is signed with its own upload key:
[docs/play/release.md](play/release.md).
