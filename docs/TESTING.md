# Testing

## Run the tests

```sh
scripts/fetch-u-parts.sh            # the voice parts, pinned by SHA-256
./gradlew testDebugUnitTest assembleDebug
```

The engine can also be tested on a computer against a real model, with no
phone:

```sh
app/src/main/cpp/test/host-test.sh ~/Phosphor/models/Qwen3-1.7B-Q4_K_M.gguf
```

## On every push (GitHub, `.github/workflows/build.yml`, Ubuntu 24.04)

1. Fetch sherpa-onnx, Moonshine, Silero VAD and Kokoro, each checked by SHA-256.
2. `scripts/check-licences.py`: every component's licence is on the list.
3. Unit tests and a debug build.
4. On a tag only: a signed release APK and the release page. The build stops
   if the release key isn't in the repository's secrets.

## The unit tests

| File | What it checks |
|---|---|
| `LogicTest.kt` (12) | think tags split even when cut across pieces; the newest messages that fit are kept; the engine says how it ended; model files are known by their ending; built in personalities have unique ids; titles are cut at a word; the starter is pinned and first; catalog files are unique; sha256 of a file; near silence is not words; character cards are read; the character prompt holds the story |
| `Screenshots.kt` (9) | first start; chats; a chat; models; personalities; settings; characters; a scene; talk |

`Screenshots.kt` draws the README screenshots from made-up chats, so the
pictures always match the current app and contain nothing personal.

## By hand, before a release (on the Pixel 10 Pro Fold)

1. Install over the previous version: chats, personalities and models are kept.
2. Load the starter model; chat; the thinking part folds away.
3. Voice: talk, it transcribes on the phone; replies are spoken.
4. Airplane mode on: everything except a model download still works.
5. Download a model with a known checksum; cut the connection midway; it
   resumes and is checked before use.
6. Force a crash (developer option): the report shows at the next start with
   Copy, and nothing is sent.
