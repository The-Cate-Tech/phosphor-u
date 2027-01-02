# Phosphor U Play Edition

**Local AI on your phone itself, packaged for Google Play.** This is
[Phosphor U](https://github.com/The-Cate-Tech/phosphor-u) built as its *Play Edition*: the
same app from the same source, with what Google Play's rules ask for. Nothing you say or
type leaves the phone. No account, no ads, no analytics.

<p>
<img src="docs/play/graphics/phone-1.png" width="24%" alt="Home: the tools, pinned and recent chats, and a box to ask anything">
<img src="docs/play/graphics/phone-3.png" width="24%" alt="Instant answers worked out by the app: a tip, days until Easter, miles to kilometres, a timer">
<img src="docs/play/graphics/phone-4.png" width="24%" alt="The assistant window over another app, answering a question">
<img src="docs/play/graphics/phone-8.png" width="24%" alt="Privacy and backup: app lock, offline lock, backup, and the list of connections made">
</p>

*The real screens, drawn from the app's code with sample data.*

| | |
|---|---|
| **On Google Play** | not published yet. Until it is, the app is the APK from [Phosphor U's releases](https://github.com/The-Cate-Tech/phosphor-u/releases) |
| **Needs** | Android 12 or newer, 64-bit ARM. 8 GB of RAM for 4B models |
| **Licence** | GPL-3.0-or-later. Copyright Dennis Godowsky |
| **For Google Play** | [docs/play/](docs/play/README.md): the listing, the forms, the policy notes and the release steps |
| **Privacy policy** | [PRIVACY.md](PRIVACY.md): the page given to Google Play, and the same words the app carries |
| **What changed** | [CHANGELOG.md](CHANGELOG.md) |

## Which one do I want?

| | Phosphor U (GitHub) | Phosphor U Play Edition |
|---|---|---|
| Where it comes from | an APK you download and install | Google Play |
| App ID | `org.catetech.phosphor.u` | `org.catetech.phosphor.u.play` |
| Updates | you download the next APK | Play updates it |
| Needs Google Play | no (works on GrapheneOS with no Google apps) | yes, to install and update |
| Google Play libraries inside | none | none |
| Starter model | Gemma 4 E2B Heretic (refusals removed) | Gemma 4 E2B as Google published it |
| Added to every prompt | nothing | a few sentences: no sexual content involving minors, no help harming children, nothing written to trick or defraud people |
| Report on answers | no | yes: hides the answer, keeps a report you can email to the developer |
| The voice | inside the APK | an install-time asset pack |
| The code | as written | shrunk by R8, which Play asks for |

They can both be on one phone. They don't share chats: each keeps its own, and a backup made
in one restores in the other.

## This repository

It is a copy of [phosphor-u](https://github.com/The-Cate-Tech/phosphor-u), made by
`scripts/make-play-repo.sh` there, with this README, the Play build workflow and
[docs/play/](docs/play/README.md) in front. The file `SOURCE` says which commit it was made
from. **Changes are made in phosphor-u** and carried here by running that script again, so
the two can't drift apart. Issues about the app itself belong in
[phosphor-u's issues](https://github.com/The-Cate-Tech/phosphor-u/issues); issues about the
Play listing or the Play build belong here.

## Building

Needs JDK 17 or 21, the Android SDK (platform 35) and NDK 27.2.12479018 (Gradle installs it).

```bash
git clone https://github.com/The-Cate-Tech/phosphor-u-play.git
cd phosphor-u-play
scripts/fetch-u-parts.sh
echo "sdk.dir=$HOME/Android/Sdk" > local.properties
./gradlew testPlayDebugUnitTest bundlePlayRelease
```

The bundle is `app/build/outputs/bundle/playRelease/app-play-release.aab`. Two checks hold
it and the listing to what Google's pages ask for:

```bash
python3 scripts/check-play-listing.py
python3 scripts/check-play-bundle.py app/build/outputs/bundle/playRelease/app-play-release.aab
```

To try the Play Edition on a phone without Play, `scripts/play-test-apk.sh` makes one APK
from the bundle, with the same shrunk code and the voice inside. Signing and uploading:
[docs/play/release.md](docs/play/release.md).

## Docs

[For Google Play](docs/play/README.md) · [Privacy policy](PRIVACY.md) ·
[Decisions](docs/DECISIONS.md) · [Licensing](docs/LICENSING.md) · [Testing](docs/TESTING.md) ·
[Roadmap](docs/ROADMAP.md) · [Changelog](CHANGELOG.md) · [Security](SECURITY.md) ·
[Phosphor U's own README](README-PHOSPHOR-U.md)

## AI assistance

Phosphor U is written with an AI programming assistant (Claude, by Anthropic), directed and
released by Dennis Godowsky, and says so in each commit with an `Assisted-by:` line; no AI
is listed as an author. What was tested, and by whom, is in [docs/TESTING.md](docs/TESTING.md).
The policy for the whole suite: [AI-POLICY.md](AI-POLICY.md).
