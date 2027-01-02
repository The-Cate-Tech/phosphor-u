# Releasing the Play Edition, start to finish

What only a person with the Play Console account can do is marked **(you)**. Everything else
is in the repository already. Google's rules here were read on its own pages on 1 January
2027; each is linked, because they change.

## 0. Once: the account

- **(you)** A Google Play developer account (a one-time fee). There are two kinds, and they
  differ in what Play shows the public about you
  ([Google's page](https://support.google.com/googleplay/android-developer/answer/13628312)):
  - *Personal:* Play shows your legal name, your country and a developer email address.
    Your full address is shown only if you sell things on Play, and Phosphor U is free. A
    new personal account must run a closed test first (step 6).
  - *Organization* (I Digress Technologies LLC could be one): it needs a D-U-N-S number,
    with the same name and address as the account. Play shows the organization's legal
    name, its **address**, a developer email address and a **phone number**. Look at which
    address and number those would be before choosing this kind.
- **(you)** Verify your identity and the contact details Play asks for.

## 1. Once: decide the three things that can't be changed later

1. **The app ID:** `org.catetech.phosphor.u.play` (`applicationIdSuffix` in
   `app/build.gradle.kts`). It is permanent after the first upload.
2. **The upload key.** Play signs the app people install with a key it holds (Play App
   Signing); you sign what you upload with an *upload key*. Make a new one for this, and
   don't reuse the GitHub release key: if an upload key is lost, Google can replace it, and
   the GitHub edition's key is never put at risk.
3. **The support email,** public on the listing, and where reports from the app are sent.

Making the upload key (it asks for a password, which you choose and keep):

```bash
keytool -genkeypair -v -keystore ~/phosphor-u-play-upload.jks -alias upload -keyalg RSA -keysize 4096 -validity 10000
```

Keep that file and its password somewhere safe and out of every repository.

## 2. Build the bundle

**GitHub builds it** (the usual way). Once, in the Play Edition's repository, under
Settings → Secrets and variables → Actions, add:

| Secret | What |
|---|---|
| `PLAY_UPLOAD_KEYSTORE_B64` | the `.jks` file through `base64 -w0` |
| `PLAY_UPLOAD_KEYSTORE_PASSWORD` | the keystore's password |
| `PLAY_UPLOAD_KEY_ALIAS` | `upload` |
| `PLAY_UPLOAD_KEY_PASSWORD` | the key's password |
| `PLAY_REPORT_EMAIL` | the support address: Report in the app sends to it |

Then a tag `vX.Y.Z` on the Play Edition's `main` builds the signed bundle and attaches it to
a GitHub release, with the map of its shortened names and `SHA256SUMS`. Make the tag with
`scripts/tag-release.sh` in a checkout of phosphor-u-play, or by publishing a release with a
new tag on GitHub's website. The build stops, and says why, when the upload key or the
report address is missing, or when the tag isn't the version in `app/build.gradle.kts`.
You then upload the `.aab` to Play by hand. Nothing uploads to Play by itself: that would
need a Google service-account key in GitHub, which is a decision of its own.

**Or on the computer,** in the repository:

```bash
scripts/fetch-u-parts.sh
```

Write `keystore.properties` in the repository's folder (it is in `.gitignore`; never commit
it) with four lines: `storeFile=` the full path of the `.jks` file, `storePassword=`,
`keyAlias=upload`, `keyPassword=`. And once, in `~/.gradle/gradle.properties`, the line
`phosphor.reportEmail=` followed by your support address. Then:

```bash
./gradlew testPlayDebugUnitTest bundlePlayRelease
python3 scripts/check-play-listing.py
python3 scripts/check-play-bundle.py app/build/outputs/bundle/playRelease/app-play-release.aab
```

The bundle is `app/build/outputs/bundle/playRelease/app-play-release.aab` (about 400 MB).
The two checks hold the listing and the bundle to what Google's pages ask for; GitHub runs
them on every push too. What Play Console itself says comes with the first upload.

## 3. Try it on a phone before Play

The Play Edition's release is the only build whose code is shrunk (R8), and the only one
with the voice in a pack, so it is worth an hour on a phone before Google sees it.
`scripts/play-test-apk.sh` makes one APK out of the bundle, with the same shrunk code and
the voice inside, signed with a throwaway key:

- **From GitHub:** in the Play Edition's repository, Actions → build → Run workflow, tick
  **test APK**. When it finishes (about ten minutes), the run's page has
  `Phosphor-U-Play-test.apk` under Artifacts (about 500 MB): the APK itself, not a zip, so a
  phone can download it and install it. GitHub gives it only to someone signed in, and
  keeps it for a week.
- **Or on the computer:** `scripts/play-test-apk.sh` after building the bundle; the APK is
  `dist/Phosphor-U-Play-test.apk`.

Install it (it can sit beside the GitHub edition), and go through "By hand, before a
release" in [../TESTING.md](../TESTING.md). What shrinking could break, and a computer can't
see, is anything found by name while the app runs. So above all:

1. **Talk** and the microphone: the voice is sherpa-onnx, reached by name from native code.
2. A chat with the starter model (llama.cpp), and one with a `.litertlm` model (LiteRT-LM).
3. Close the app and open it again: chats, settings and About you are still there (they are
   saved as JSON by name).
4. Ask a PDF something; lock a backup with a passphrase and restore it.
5. Report an answer, then Settings → Reports → Send to the developer: your email app opens
   with your support address filled in.
6. Settings → Privacy and backup → Read the privacy policy.

**Uninstall the test APK before installing from Play:** its key isn't Play's, so Android
would refuse the Play one over it. It is for testing, not a release: don't hand it out as
one.

If something breaks only in this build, the fix is a rule in `app/proguard-play.pro`; the
crash note the app shows at its next start names the place, and the release's
`mapping.txt` turns its shortened names back into real ones.

## 4. Create the app in Play Console **(you)**

- Create app → name *Phosphor U: Offline AI*, default language English (United States),
  **App**, **Free**. Accept the declarations.
- Release → Setup → App signing: keep **Play App Signing** on (the default).

## 5. Fill in the forms **(you)**, from these files

| Play Console page | File |
|---|---|
| Main store listing, the graphics and their alt text | [store-listing.md](store-listing.md), [graphics/](graphics/) |
| App content → Privacy policy | the address in [privacy-policy.md](privacy-policy.md) |
| App content → App access | [review-notes.md](review-notes.md) |
| App content → Ads, Content rating, Target audience, the rest | [content-rating.md](content-rating.md) |
| App content → Data safety | [data-safety.md](data-safety.md) |

## 6. Test tracks

1. **Internal testing** first: Testing → Internal testing → Create new release → upload the
   `.aab` → add yourself as a tester → open the opt-in link on the phone and install from
   Play. This is the first time Play's own signing and its delivery of the voice pack are
   tried: go through step 3's list again, and above all check that **Talk and the
   microphone work**. On GrapheneOS this needs sandboxed Google Play.
   Then look at the bundle in Play Console's **App bundle explorer**: its download sizes,
   that it says the bundle supports 16 KB pages, and what it shows for shrinking,
   optimisation and renaming.
2. **Closed testing**, if the account is a personal one created after 13 November 2023:
   Google requires a closed test with at least 12 testers opted in for 14 days running
   before you can apply for production
   ([Google's page](https://support.google.com/googleplay/android-developer/answer/14151465)).
   A tester who opts out and back in starts their 14 days again. Google's page on it
   doesn't name organization accounts.
3. **Apply for production** when Play Console offers it. It asks about the test (how you
   found the testers, how they used the app, what they told you), about the app (who it is
   for, what it gives them, how many installs you expect in a year) and what you changed
   because of the test.

## 7. Production

- Production → Create new release → the same `.aab` (or a newer one with a higher
  `versionCode`) → release notes from [../../CHANGELOG.md](../../CHANGELOG.md), in Play's
  500 characters → countries → **Send for review**.
- Review of a new app can take days. A rejection names a policy: fix that one thing, raise
  `versionCode`, upload again.

## Every later release

1. In phosphor-u: raise `versionCode` and `versionName` in `app/build.gradle.kts`; CHANGELOG
   entry; push. Write the Play Edition's repository again (`scripts/make-play-repo.sh`),
   commit and push it, and tag it there.
2. Check Google's current target API rule
   ([target API level requirements](https://support.google.com/googleplay/android-developer/answer/11926878)):
   since 31 August 2026 new apps and updates must target Android 16 (API 36), which 0.22.1
   does. It rises about once a year.
3. Build the bundle, try the test APK, upload to internal testing, try it, promote it.
4. If anything changed about what leaves the phone, update Data safety and PRIVACY.md
   **before** the release, not after.
5. Look at [Google's policy deadlines](https://support.google.com/googleplay/android-developer/table/12921780).
   Those that follow 1 January 2027 are about contacts, location, call logs, subscriptions
   and other things this app doesn't have; the one that touches it is the next section.

## What Play measures from 15 February 2027

Two new requirements ([Google's page](https://support.google.com/googleplay/android-developer/answer/18852573)).

**Code.** An app with more than 10 MB of compiled code (DEX) must have a quarter or more
of it shrunk, optimised and renamed. Play shows the figures for each uploaded bundle in the
App bundle explorer. Unshrunk, the Play Edition has 29.5 MB of code, nearly all of it
libraries it barely uses. So from 0.22.1 its release goes through R8
(`app/build.gradle.kts`; what has to keep its name is in `app/proguard-play.pro`): 4.2 MB is
left, which is also under the 10 MB where the rule starts.

**Memory.** Play's Android vitals will measure each app's own memory (the Java heap and
native allocations, with compressed swap; not files mapped from storage) on phones with
Android 16 and later. It takes each day's 90th percentile over a week, which comes to: nine
times in ten, stay under these. For apps:

| The phone's RAM | On screen | In the background |
|---|---|---|
| 6 GB | 2.25 GB | 1.25 GB |
| 8 GB | 2.25 GB | 1.5 GB |
| 12 GB | 3.25 GB | 1.75 GB |
| 16 GB | 4.25 GB | 2 GB |
| more than about 18 GB | no limit given | no limit given |

Going over "may affect your app's visibility and publishing capabilities", in Google's
words. **Where Phosphor U stands is not measured.** What is known from how it is built:
llama.cpp maps a model file from storage rather than copying it into memory, which is the
kind Play doesn't count; what it does count is the conversation's working memory (it grows
with the Context setting), the voice models while they are loaded, and whatever LiteRT-LM
allocates for a `.litertlm` model, which nobody has measured. After the first testers have
used it for a week, look at Play Console → Android vitals → Memory. If it is over: a smaller
default context, and letting go of the voice when Talk ends, are the first things to try.

## Play's size limits, and where 0.22.1 stands

From [Google's page on size limits](https://support.google.com/googleplay/android-developer/answer/9859372),
compressed download sizes:

| Part | Limit | 0.22.1, by bundletool 1.18.1 |
|---|---|---|
| Base module | 500 MB | 32 MB |
| One asset pack | 1.5 GB | 345 MB (the voice) |
| Everything installed at once | 4 GB | 377 MB |

Over 200 MB, Play asks a person on mobile data before it downloads; it doesn't refuse.
Play Console works the sizes out itself when the bundle is uploaded, and its figures can
differ a little from bundletool's. Models are not in the bundle: the person downloads them
in the app, or imports their own.

(The base module's limit was 200 MB when the voice was made a pack of its own. At 500 MB
the voice would fit in the base. It stays a pack: that is what is built and checked, and
moving it would change nothing a person notices.)

## Android 16 and 16 KB pages

The native libraries are built for 16 KB memory pages (NDK r27), which Play requires of apps
targeting Android 15 and later since 1 November 2025
([Google's announcement](https://android-developers.googleblog.com/2025/05/prepare-play-apps-for-devices-with-16kb-page-size.html)).
`scripts/check-play-bundle.py` reads every library in the bundle and stops the build when
one isn't; for 0.22.1 all eight are, and `zipalign -c -P 16 4` passes on the three parts
Play would install (`base-master`, `base-arm64_v8a` and the voice pack).

## While you are in Play Console: the GitHub APK

Android is starting to require that every app installed on a certified Android phone comes
from a developer who has verified who they are, also apps installed from outside Play:
since 30 September 2026 in Brazil, Indonesia, Singapore and Thailand, and everywhere "in
2027 and beyond" ([Android developer verification](https://developer.android.com/developer-verification/guides)).
Apps on Play are registered through Play Console. Apps given out elsewhere can be registered
there as well, by showing an APK signed with their key. That means
`org.catetech.phosphor.u` (and Phosphor Link), or people's phones will begin to refuse the
APK from GitHub. (A phone running GrapheneOS isn't a certified one, so it won't show this.)

## Outside Play's own rules: age laws in some US states

Some US states, Texas first, have laws that make an app store tell apps a person's age
range and put duties on developers
([Google's page on them](https://support.google.com/googleplay/android-developer/answer/16569691)).
Play offers the Play Age Signals API for it and says it doesn't require developers to use
it. Phosphor U doesn't: that API comes as a Google Play library, which the app doesn't
carry, and the app is declared for adults. Whether those laws ask anything of a free app
with no accounts and no purchases is a legal question that this repository can't answer.
