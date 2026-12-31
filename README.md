# Phosphor U

**Local AI on your phone itself.** [Phosphor](https://github.com/The-Cate-Tech/phosphor)
runs models on your computer, and [Phosphor Link](https://github.com/The-Cate-Tech/phosphor-link)
reaches them from your phone. Phosphor U runs them on the phone, with no computer and no
connection. U, as in you.

Chats, a voice you can talk with, an assistant you can call from any app, and tools for
the text, files and thoughts you already have: everything stays on the phone. The only
connection it ever makes is a model download you tap, and it shows you every one.

<p>
<img src="docs/screenshots/2-chats.png" width="32%" alt="Home: the loaded model, six tools (Talk, Brain dump, Ask a file, Pixel, Characters, Actions), a pinned chat, today's and yesterday's chats, and a box to ask anything">
<img src="docs/screenshots/3-chat.png" width="32%" alt="A chat with the Terminal coach: the folded thought and the answer, with Copy, Listen and Try again under it">
<img src="docs/screenshots/17-instant.png" width="32%" alt="Instant answers, each marked Worked out by the app, not a model: a tip, the days until Easter, miles in kilometres, a timer set">
</p>
<p>
<img src="docs/screenshots/18-assistant.png" width="32%" alt="The assistant window over another app: a question about naming a grey cat, the answer, Open in a chat and Listen">
<img src="docs/screenshots/7-talk.png" width="32%" alt="Talk: hands-free, the phone speaking its answer, a ring to tap to cut in, End Talk">
<img src="docs/screenshots/11-actions.png" width="32%" alt="A small window over another app: a message with typing mistakes, Fix mistakes chosen among the actions with Translate and Listen, the corrected text, Copy, Listen and Replace">
</p>
<p>
<img src="docs/screenshots/12-brain-dump.png" width="32%" alt="A brain dump: to-dos with boxes to tick, dates, notes, a date offered for the calendar, and what was said">
<img src="docs/screenshots/13-ask-a-file.png" width="32%" alt="Asking lease.pdf how much the rent is: the answer with passage numbers, and From the file under it">
<img src="docs/screenshots/14-pixel.png" width="32%" alt="Phosphor Pixel: four red potions just made, and your pictures: a cat, a skull, a robot, a house">
</p>
<p>
<img src="docs/screenshots/19-about-you.png" width="32%" alt="About you: five things the person has told it, each with a cross to forget it, a switch to use them in chats, and Forget everything">
<img src="docs/screenshots/20-privacy.png" width="32%" alt="Privacy and backup: App lock on, Offline lock, Back up and Restore, and the two downloads the app has ever made">
<img src="docs/screenshots/21-guide.png" width="32%" alt="What Phosphor U can do: Chat, Instant answers, Talk and The phone's assistant, each with something to try">
</p>
<p>
<img src="docs/screenshots/1-first-start.png" width="32%" alt="The first start: one tap downloads a model to begin with, and sums that work before any model">
<img src="docs/screenshots/4-models.png" width="32%" alt="Models: three on the phone, one loaded, and the download list">
<img src="docs/screenshots/5-personalities.png" width="32%" alt="Personalities: Assistant, Creative, Teacher, Terminal coach, Writer, Storyteller, Plain">
</p>
<p>
<img src="docs/screenshots/8-characters.png" width="32%" alt="Characters: Captain Mara Voss, Brother Anselm, Ruth Calloway; New character, Import a card">
<img src="docs/screenshots/9-scene.png" width="32%" alt="A scene with Brother Anselm: his opening line, a question, his answer in character">
<img src="docs/screenshots/15-drawing.png" width="32%" alt="A stick-figure drawing: the sun, a house, a man waving and saying Here, boy! to his dog">
</p>
<p>
<img src="docs/screenshots/16-new-chat.png" width="32%" alt="A new chat: four ways to begin, and four things the app answers itself">
<img src="docs/screenshots/6-settings.png" width="32%" alt="Settings: Models, Personalities, About you, Privacy and backup, the guide; Instant answers, context, CPU threads, LiteRT-LM on the GPU or CPU">
<img src="docs/screenshots/10-formatted.png" width="32%" alt="A formatted answer: bold, a code box, a list; Copy, Listen, Try again and Continue under it">
</p>

*The real screens, drawn from the app's code with sample data (see [Screenshots](#screenshots)).*

| | |
|---|---|
| **Download** | **[Phosphor-U.apk](https://github.com/The-Cate-Tech/phosphor-u/releases/latest/download/Phosphor-U.apk)**, always the newest (about 540 MB: the voice is inside). Every version: [releases](https://github.com/The-Cate-Tech/phosphor-u/releases) |
| **On Google Play** | not yet. The [Play Edition](#two-editions) is built and documented ([docs/play/](docs/play/README.md)), and waits for its listing |
| **Needs** | Android 12 or newer, 64-bit ARM. 8 GB of RAM for 4B models; more for bigger ones |
| **The other app** | [Phosphor Link](https://github.com/The-Cate-Tech/phosphor-link): the models on your own computer, from the phone |
| **Licence** | GPL-3.0-or-later. Copyright Dennis Godowsky. Everything inside the app and its licence: Settings → Licences and source, and [docs/LICENSING.md](docs/LICENSING.md) |
| **Why it's built this way** | [docs/DECISIONS.md](docs/DECISIONS.md) |
| **What changed** | [CHANGELOG.md](CHANGELOG.md) |

## Install

1. Open the download link above on the phone (Wi-Fi: it's about 540 MB).
2. Tap the file when it's done. Android asks once to allow your browser (or file manager)
   to install apps; allow it.
3. Open Phosphor U. The first start offers a model to begin with: **Download it**. It's
   checked when it arrives and loads itself. Then type in **Ask anything**. (Sums, dates
   and timers work before any model is there: try "15% of 84".)

Updates install over the old version, keeping your chats, personalities and models:
every release is signed with the same key. To check a download on a computer first:

```bash
curl -fsSLO https://github.com/The-Cate-Tech/phosphor-u/releases/latest/download/SHA256SUMS
sha256sum -c SHA256SUMS --ignore-missing
```

## What it does

**New in 0.22.0** is marked ●. What each thing is and how to try it is also in the app:
the **?** on the home screen.

### Ask

- **Chats with a model on the phone.** The answer streams in; a model that thinks shows
  its thinking folded away ("Thought, 214 words"), apart from the answer. Try again, edit
  your last message, copy an answer, have it read out, or have one that ran out of room go
  on. Answers are formatted, with code in its own box.
- ● **Instant answers.** Sums, percentages, tips, units, dates ("how many days until
  Easter", "what day is July 4 2031"), timers and alarms are worked out by the app's own
  code: exactly, at once, with no model loaded. Each says *Worked out by the app, not a
  model*, with **Ask the model instead** beside it. Timers and alarms are set in your
  clock app. A small model gets arithmetic and dates wrong; code doesn't.
- ● **The phone's assistant.** Choose Phosphor U under Android's Settings → Apps → Default
  apps → Digital assistant app, and holding the power or home button opens a small window
  over whatever you're doing. It listens, or you type; it answers out loud when you spoke.
  It's given nothing from the screen behind it.
- **Talk, hands-free.** Tap Talk and have a conversation: you speak, pause, and the answer
  is read back as it's written; then it listens again. Tap the ring to cut in. The
  microphone is off while it answers and speaks, and Talk ends when you leave the chat or
  a phone call comes in.
- ● **About you.** Tell it something once ("remember that I'm vegetarian", or Settings →
  About you) and it's given to the model, with today's date, in every chat. It's a list
  in your own words that you can read, change and delete; nothing is worked out about you
  behind your back. Not used in character stories or when asking about a file.

### Do things with what you have

- **In every app.** Select text anywhere, tap **Phosphor U** in the menu over it, and pick:
  Fix mistakes, Rewrite, Shorten, Work email, Reply, Explain, To-do list, ● **Translate**
  (six languages, or say another), ● **Listen** (read it out), one of your own, or just say
  what to do. Replace puts the answer where the text was. It sees only what you selected,
  and an answer that's cut short can't replace anything.
- **Brain dump.** Talk for as long as you like. The phone writes it down as you speak, and
  the model sorts it into to-dos you can tick, dates and notes. Your own words are always
  kept beside it, and a date you said that the model left out is put back. ● A line with a
  date in it ("January fourteenth, the recital") can go to your calendar with one tap.
- **Ask a file.** A PDF, Word (.docx) or text file, from the app or shared from another. A
  long one is searched and the model gets the parts that fit your question; each answer shows
  which parts those were, and how much of the file it hasn't seen. Scans don't work yet.
- **Phosphor Pixel.** Tiny pictures: 16×16 sprites from a few words (an 18 MB model, one more
  tap to download), with a pencil, fill and undo; and stick figures and step diagrams that
  the chat model plans and the app draws, saved as PNG or SVG.

### Make it yours

- **Personalities.** Assistant, Creative, Teacher, Terminal coach, Writer, Storyteller
  and Plain come with it (the same instructions as Phosphor on the computer). Make your
  own: a name, who they are and how they talk, temperature, how long an answer may be,
  how much to think, and which voice. Each chat keeps its own personality and thinking level.
- **Character mode.** Someone for the model to play, in a story with you: who they are,
  the scene, who you play, their first line, their own voice. Three original characters
  come with it; make your own, or import character cards from other apps (`.json`, or a
  `.png` with the card inside). Each scene keeps a story memory the character always
  holds to, however long the chat gets. Characters work in Talk too.
- ● **A home screen that's the whole app at a glance:** the six tools, your chats by day
  (search them, ● pin the ones you return to), and a box that starts a chat with whatever
  you type. ● Hold the app's icon for New chat, Talk, Brain dump and Pixel.

### Keep it private

- ● **App lock.** Your fingerprint, face or the phone's own PIN to open Phosphor U, and
  again after a minute away. Android's own prompt: the app never sees any of them. With
  it on, the app is kept out of screenshots and the recent-apps picture.
- ● **Offline lock.** One switch refuses every connection, downloads included.
- ● **Every connection, listed.** Settings → Privacy and backup shows each time the app
  has used the internet: when, which servers, for which file, how much.
- ● **Backups you can lock.** Back up everything you made to one file, locked with a
  passphrase (AES-256-GCM, the key made by Argon2id), or as a plain zip if you'd rather.
  Restoring adds to what's there and loses nothing.
- **A crash** is kept on the phone and shown at the next start, with a Copy button for a
  bug report. Nothing is sent anywhere.

### Models and voice

- **Two engines, picked by the file:**
  - **llama.cpp** for `.gguf`: any GGUF model, the same files Phosphor runs on the
    computer, on the phone's CPU (with ARM's KleidiAI kernels). The model's own chat
    template builds the prompt, so thinking switches work as the model intends: Qwen3's
    Off really is off; gpt-oss's Low, Medium and High set how much it thinks.
  - **LiteRT-LM** for `.litertlm`: Google's engine, on the GPU (falling back to the
    CPU). Faster on the GPU, but only for models Google converts (Gemma, Qwen2.5 and a
    few others).
- **Voice, on the phone.** Hold the microphone and talk; let go and Moonshine writes it
  down and sends it. The speaker button reads answers out loud with Kokoro (11 voices), a
  sentence at a time as they arrive; **Listen** under any answer reads just that one.
  Moonshine, Silero VAD and Kokoro are inside the APK, so they work offline from the first
  start.
- **A model to start with.** Gemma 4 E2B Heretic (3.4 GB, Apache-2.0): Google's
  phone-sized Gemma 4 with its refusals removed by Heretic. It answers what plainer
  models decline; that doesn't make it more accurate. One tap, checked by SHA-256, and it
  loads itself. (The Play Edition starts with Gemma 4 E2B as Google published it.)
- **Models.** Import a `.gguf` or `.litertlm` you already have, or download one from the
  short list (Qwen3 1.7B and 4B, Gemma 3 4B, Qwen2.5 1.5B for LiteRT). A download goes on
  by itself after a dropped connection, and each one is checked by SHA-256 before it's
  used. Keep the app on the screen while one downloads: Android pauses apps that aren't.
- ● **A hot phone is looked after.** When Android reports the phone is getting hot the app
  says so, and at the critical level it stops the answer.

### What it's built around

Other on-device apps are good at other things: a marketplace of personas, benchmarks,
pictures as input, agent skills that reach the web. Phosphor U is built around these:

- **Code where code is right.** Sums, units and dates are answered by the app, not by a
  model asked to call a calculator, so they are exact and need no model at all.
- **It comes to where you are:** the selection menu of every app, the phone's assistant
  gesture, Android's Share, the app icon's shortcuts.
- **Speech into something kept:** a spoken brain dump becomes to-dos you tick and dates
  you can put in your calendar, with your own words beside them.
- **What it knows about you is only what you wrote,** in a list you can read and edit.
- **Nothing to trust blindly:** every connection it has made is listed, one switch
  refuses them all, and there is no account, no paid tier, no marketplace and no optional
  telemetry to turn off. One free GPL app.

What it deliberately doesn't do is in [docs/ROADMAP.md](docs/ROADMAP.md): no web search,
and nothing that controls the phone.

## Two editions

One source, two apps (`direct` and `play` in `app/build.gradle.kts`):

| | Phosphor U (this repository's releases) | Phosphor U Play Edition |
|---|---|---|
| Where it comes from | an APK you download | Google Play, once listed |
| App ID | `org.catetech.phosphor.u` | `org.catetech.phosphor.u.play` |
| Needs Google Play | no: works on GrapheneOS with no Google apps | to install and update |
| Google libraries inside | none | none |
| Starter model | Gemma 4 E2B Heretic | Gemma 4 E2B, as published |
| Added to your prompts | nothing | one line: no sexual content involving minors, no help harming children or deceiving people |
| Report on answers | no | yes, kept on the phone; sent only if you send it |
| The voice | inside the APK | an install-time asset pack |

Both can be on one phone; a backup from one restores in the other. The Play Edition has its
own repository, [phosphor-u-play](https://github.com/The-Cate-Tech/phosphor-u-play), which
`scripts/make-play-repo.sh` writes from this one, so there is one place to change things.
What Google Play needs (the listing, the data-safety and rating answers, the privacy
policy, the reviewer's notes and the release steps) is in [docs/play/](docs/play/README.md).
Why it's built this way: [docs/DECISIONS.md](docs/DECISIONS.md#two-editions-0220).

## With the rest of the Phosphor suite

Phosphor U stands alone: it needs no computer and never connects to one. What it shares
with the other apps are files you move yourself.

| App | What connects, and why |
|---|---|
| [Phosphor](https://github.com/The-Cate-Tech/phosphor) (computer) | **Stories and characters**, as one Markdown format. Save a scene here (the three dots → Save as a file), load it in Phosphor's character box, and go on with a bigger model; or import Phosphor's `.md` under Characters. The personalities have the same instructions on both. `.gguf` models are the same files |
| [Phosphor Link](https://github.com/The-Cate-Tech/phosphor-link) (phone) | **Nothing, on purpose.** Link is a window onto the models on your computer; U is the models on the phone. They install side by side |
| Any app | **Text**, through Android's own Share, in both directions |

## The TPU

Not yet, and not by choice. The Tensor chip's TPU is reached through Google's Tensor SDK,
which is a sign-up beta, and the phone only lets in apps on Google's list (by package
name and signing key). A GPL app anyone can build can't be on that list. When Google
opens it, LiteRT-LM is the way in, and Phosphor U already uses LiteRT-LM.

## Privacy

Nothing you say or type leaves the phone. The app makes one kind of connection: a
download you tap, from Hugging Face, and each one is listed in the app (Settings → Privacy
and backup); the Offline lock there refuses them all. No analytics, no crash reporting, no
account, no Google Play services (it works on GrapheneOS). Android's backup is off for it.
What leaves the app is only what you send out yourself: a chat, note or picture you save or
share, an answer you put back into another app, a timer, alarm or calendar entry you ask
for (handed to your clock or calendar app), and a backup you make, which is encrypted when
you give it a passphrase and **not encrypted** when you choose not to. Text shared to it
from another app becomes a draft and nothing more. A file you ask about isn't copied: its
text is kept with the chat, and deleted with it. Gated models (Gemma's licence) open their
page in your browser instead: Phosphor U never signs in for you and keeps no tokens.

The app lock keeps other people out of the app on an unlocked phone; it doesn't encrypt the
app's files, which Android already keeps from other apps and encrypts with the phone's own
lock. The assistant window and the window over selected text open without the lock, since
they show none of your chats; with the lock on, the assistant isn't told what's in About you.

## Phones and memory

A Pixel 10 Pro Fold (16 GB) runs 4B models comfortably and 8B ones at 4-bit; 8 GB phones
should stay at 4B or below. The context setting (Settings) is the other half of the
memory: 4K is the default; 8K or 16K need more RAM, and the model reloads to use it.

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
[docs/play/release.md](docs/play/release.md).

## Docs

[Decisions](docs/DECISIONS.md) · [Licensing](docs/LICENSING.md) · [Testing](docs/TESTING.md) ·
[Roadmap](docs/ROADMAP.md) · [Changelog](CHANGELOG.md) · [For Google Play](docs/play/README.md) ·
[Contributing](CONTRIBUTING.md) · [Security](SECURITY.md)

## AI assistance

Phosphor U is written with an AI programming assistant (Claude, by Anthropic), directed and
released by Dennis Godowsky. Each commit says so with an `Assisted-by:` line; no AI is
listed as an author. What was tested, and by whom, is in [docs/TESTING.md](docs/TESTING.md):
a check nobody ran is written down as not run. The suite's AI policy will be added here as
`AI-POLICY.md` when it is published.

## History

Until 0.18.5 the app lived in Phosphor's repository, as `android-u/`. It moved here with
its whole history; the reasons are in
[docs/DECISIONS.md](docs/DECISIONS.md#its-own-repository-0186).

## Third-party code

llama.cpp (MIT), LiteRT-LM (Apache-2.0), sherpa-onnx (Apache-2.0) and ONNX Runtime
(MIT), Moonshine (MIT), Silero VAD (MIT), Kokoro (Apache-2.0) with espeak-ng's data (GPL-3.0), AndroidX,
Jetpack Compose, Kotlin, kotlinx (Apache-2.0), PdfBox-Android (Apache-2.0), Bouncy Castle (MIT), the Inter typeface (OFL-1.1). The full list, with what each is for and
what the APK carries for each, is in [docs/LICENSING.md](docs/LICENSING.md).
