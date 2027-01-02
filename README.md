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

*The real screens, with sample data. More: [docs/screenshots](docs/screenshots).*

| | |
|---|---|
| **Download** | **[Phosphor-U.apk](https://github.com/The-Cate-Tech/phosphor-u/releases/latest/download/Phosphor-U.apk)**, always the newest (about 540 MB: the voice is inside). Every version: [releases](https://github.com/The-Cate-Tech/phosphor-u/releases) |
| **On Google Play** | not yet. The [Play Edition](docs/EDITIONS.md) is built and documented ([docs/play/](docs/play/README.md)), and waits for its listing |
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

- **Chat with a model on the phone**, with its thinking folded away from the answer.
- **Instant answers:** sums, units, dates and timers are worked out by the app itself, exactly, with no model.
- **Talk, hands-free:** you speak, it answers out loud, then listens again.
- **In every app:** select text anywhere and fix, rewrite, shorten, translate or hear it.
- **Brain dump:** talk, and get to-dos, dates and notes, with your own words kept beside them.
- **Ask a file:** a PDF, Word or text file, with the passages each answer came from.
- **The phone's assistant:** hold the power or home button, and ask.
- **Characters and stories, tiny pictures, and personalities** you can make yourself.
- **App lock, offline lock and encrypted backups.**

Every feature, and how to try it: [docs/FEATURES.md](docs/FEATURES.md). It's also in the app, under the **?** on the home screen.

**Which models fit?** A phone with 8 GB of RAM should stay at 4B models or below; 16 GB runs 8B ones at 4-bit. [More](docs/FEATURES.md#phones-and-memory)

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

The whole of it, as a policy: [PRIVACY.md](PRIVACY.md). The app carries the same text
(Settings → Privacy and backup).

## More

| | |
|---|---|
| [Every feature](docs/FEATURES.md) | what each does and how to try it |
| [Editions](docs/EDITIONS.md) | the GitHub and Google Play versions, and the other Phosphor apps |
| [Building](docs/BUILDING.md) | the source, the build, signing |
| [Testing](docs/TESTING.md) | what was tested, and what wasn't |
| [Decisions](docs/DECISIONS.md) · [Roadmap](docs/ROADMAP.md) · [Changelog](CHANGELOG.md) | why, what's next, what changed |
| [Licensing](docs/LICENSING.md) · [Security](SECURITY.md) · [Privacy policy](PRIVACY.md) · [Contributing](CONTRIBUTING.md) | |

## AI assistance

Phosphor U is written with an AI programming assistant (Claude, by Anthropic), directed and
released by Dennis Godowsky. Each commit says so with an `Assisted-by:` line; no AI is
listed as an author. What was tested, and by whom, is in [docs/TESTING.md](docs/TESTING.md):
a check nobody ran is written down as not run.
The policy for the whole suite: [AI-POLICY.md](AI-POLICY.md).

## History

Until 0.18.5 the app lived in Phosphor's repository, as `android-u/`. It moved here with
its whole history; the reasons are in
[docs/DECISIONS.md](docs/DECISIONS.md#its-own-repository-0186).

## Third-party code

llama.cpp (MIT), LiteRT-LM (Apache-2.0), sherpa-onnx (Apache-2.0) and ONNX Runtime
(MIT), Moonshine (MIT), Silero VAD (MIT), Kokoro (Apache-2.0) with espeak-ng's data (GPL-3.0), AndroidX,
Jetpack Compose, Kotlin, kotlinx (Apache-2.0), PdfBox-Android (Apache-2.0), Bouncy Castle (MIT), the Inter typeface (OFL-1.1). The full list, with what each is for and
what the APK carries for each, is in [docs/LICENSING.md](docs/LICENSING.md).
