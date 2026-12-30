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

The sprite model's native side is run on a computer against Microsoft's own Python runtime,
under the address and undefined-behaviour sanitizers; and the app's own steps on the real model
with the unit tests, when `PIXEL_DIR` names a folder with `model.onnx`, `vocab.json` and
`palette.bin` (skipped without it, so on GitHub too):

```sh
app/src/main/cpp/test/sprite-test.sh model.onnx
PIXEL_DIR=~/pixel ./gradlew testDebugUnitTest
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
| `RepairsTest.kt` (17) | one for each thing 0.20.0 repaired or added: joined messages, trimming in blocks, room for the chat, why an answer ended; downloads that drop, are wrong or are too long, against a small local server; every model pinned; a web page isn't a model; a damaged list is set aside; half-finished files; the backup, there and back, and one that tries to write outside the app; stories to and from Phosphor; what's read out; formatting |
| `ViewModelTest.kt` (9) | the app's own logic, whole, with a stand-in for the model: what you change while it answers is kept; stop before a word, then ask again; try again keeps the old answer until there's a new one; running out of room; editing; a model that ended the app isn't loaded again by itself; shared text is only a draft; nothing is asked without a model |
| `ChatScreenTest.kt` (4) | the chat screen, touched and scrolled: it opens at the end; it follows an answer being written, lets you look away, and follows again; what you type is kept per chat; the menu opens |
| `ToolsLogicTest.kt` (19) | actions, brain dumps and files without a phone: what models wrap around an answer; texts too long; messy lists; repeats, made-up tasks and lost dates; finding the right page; Word and text files; the backup; a chat from 0.20.0 |
| `ToolsTest.kt` (14) | the same inside the app, with a stand-in for the model: the window over other apps, to Replace; half an answer; closing it midway; sorting; real PDFs, locked, empty and 60 damaged ones; a question about a file, start to finish; drawings |
| `WindowsTest.kt` (1) | the app and the small window share one state, and let it go |
| `PixelTest.kt` (9) | painting; the model's list, and what it forgot; every thing and pose drawn inside its picture and as valid SVG; the sprite model's steps |
| `Screenshots.kt` (19) | first start; chats; a chat; models; personalities; settings; characters; a scene; talk; a formatted answer; a long chat; the window over another app; actions; brain dumps; asking a file; Pixel |

`ViewModelTest.kt` and `ChatScreenTest.kt` run on Robolectric (MIT), a test tool: nothing of it
is in the app.

`Screenshots.kt` draws the README screenshots from made-up chats, so the
pictures always match the current app and contain nothing personal.

A story written by the app's code is left in `app/build/handoff-sample.md` by the tests.
To check it with Phosphor's own parser, from a checkout of Phosphor:

```sh
python3 -c "from phosphor import story; print(story.parse(open('../phosphor-u/app/build/handoff-sample.md').read()))"
```

## On other Linux systems

The app runs on Android, but it's built and tested on a computer. For 0.20.0 (23 December
2026) the engine test on Qwen3 0.6B, the licence check and all 53 tests passed in clean
containers of **Rocky Linux 10.3, RHEL 10.3 (UBI), Debian 13 and Arch**. These were
containers, not virtual machines. The Android libraries themselves were built only on
Ubuntu, here and on GitHub.

## For 0.21.0 (29 December 2026)

By Claude, on Ubuntu 24.04 in the cloud: all 104 tests, the licence check, the debug build, the
engine test on Qwen3 1.7B, and the sprite tests above. The instructions for actions, brain dumps, files and
drawings were tried on Qwen3 1.7B and Gemma 4 E2B Heretic (the starter) through the app's own engine;
what went wrong became tests.

**Not tested:** any phone. So not the menu in other apps, the microphone during a long brain
dump, the sprite model on ARM, how fast any of it is, or memory with the chat model and the
sprite model both loaded. LiteRT-LM with the new tools: not tried. Rocky, RHEL, Debian and Arch:
not run again for this version.

## By hand, before a release (on the Pixel 10 Pro Fold)

What a computer can't check: the real microphone and speaker, the phone's memory, the GPU,
and Android's own behaviour.

1. Install over the previous version: chats, personalities and models are kept.
2. Load the starter model; chat; the thinking part folds away.
3. With a Gemma 3 model: send, stop at once, send again. It answers.
4. While an answer is written: scroll up (it stays put), back down (it follows again).
5. Type half a message, fold and unfold: it's still there.
6. Tap 🎙 as briefly as you can: Android's green microphone dot goes out at once.
7. Talk: speak for half a minute without a real pause; it waits. Tap to cut in. Play music
   first: it pauses, and comes back after End Talk.
8. Airplane mode on: everything except a model download still works.
9. Download a model; cut the connection midway; it goes on by itself, and is checked.
10. Back up, delete a chat, restore: it's back.
11. Save a scene as a file and load it in Phosphor's character box on the computer.
12. In another app, select text you're writing, tap Phosphor U in the menu, Fix mistakes, Replace.
    Do it with Phosphor U closed, and again with it open: the model loads once.
13. Brain dump for five minutes with long pauses; lock the phone midway: what you said is kept.
    Sort it, tick a box, leave and come back.
14. Ask a long PDF something on a page you know; open From the file and find it.
15. Pixel: download the model, make sprites, paint, undo, share one to another app; a drawing as SVG.
16. Force a crash (developer option): the report shows at the next start with
    Copy, and nothing is sent.
