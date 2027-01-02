# Phosphor U Play Edition: what Google Play needs

Everything to put Phosphor U on Google Play, in the order Play Console asks for it. Each
file is written so its text can be pasted into the form it names.

| File | Where it goes in Play Console |
|---|---|
| [release.md](release.md) | the steps, start to finish: account, signing, testing, production |
| [store-listing.md](store-listing.md) | Grow → Store presence → Main store listing |
| [graphics/](graphics/) | the same page: icon, feature graphic, phone screenshots, and their alt text |
| [../../PRIVACY.md](../../PRIVACY.md) | Policy → App content → Privacy policy: its address is in [privacy-policy.md](privacy-policy.md) |
| [data-safety.md](data-safety.md) | Policy → App content → Data safety |
| [content-rating.md](content-rating.md) | Policy → App content → Content rating, Target audience, Ads, and the other declarations |
| [ai-content-policy.md](ai-content-policy.md) | how the app meets Play's AI-Generated Content policy; the reviewer may ask |
| [review-notes.md](review-notes.md) | Policy → App content → App access, and notes for the reviewer |

Two checks hold what is here to what Google's pages ask for. GitHub runs both on every push:

```bash
python3 scripts/check-play-listing.py
python3 scripts/check-play-bundle.py app/build/outputs/bundle/playRelease/app-play-release.aab
```

## What the Play Edition is

The same app as the APK on GitHub, from the same source, built as its own *edition*
(`play`, in `app/build.gradle.kts`). It differs in six ways, all of them for Play's rules:

1. **Its own app ID,** `org.catetech.phosphor.u.play`, so it and the GitHub APK can both be
   on one phone, and each updates from its own place.
2. **An app bundle (`.aab`), with the voice as an install-time asset pack.** The pack
   arrives with the install, so the voice still works offline from the first start, and no
   Google Play library is in the app for it. Measured for 0.22.1 with Google's bundletool:
   base 32 MB, voice pack 345 MB (compressed downloads).
3. **A standard starter model.** Gemma 4 E2B as Google published it, where the GitHub
   edition starts with a variant that has its refusals removed. No model in the Play
   Edition's download list is an "uncensored" one.
4. **A few sentences added to every prompt,** telling the model never to write sexual
   content involving minors, help harm a child, or write anything meant to trick or
   defraud people, and to say so in a sentence when asked. Reworded in 0.22.1, after the
   first wording was tried on the starter model itself.
5. **Report on every answer.** It hides the answer and keeps a report on the phone, which the
   person can send to the developer by email. Nothing is sent by itself.
6. **Its code is shrunk by R8** (0.22.1). Play measures how much of an app's code has been
   shrunk, optimised and renamed, and asks for it from 15 February 2027
   ([release.md](release.md#what-play-measures-from-15-february-2027)). The APK from GitHub
   is not shrunk.

It still has no account, no ads, no analytics, no crash reporting and no Google Play
services library, and makes no connection but a model download the person taps. Both
editions carry the privacy policy inside the app (0.22.1).

## Where it stands against Google's rules

Read on Google's own pages on 1 January 2027. The rules change: each row names its page.

| Google asks | Where the Play Edition stands | How that is known |
|---|---|---|
| A new app targets Android 16 (API 36), since 31 August 2026 ([target API level](https://support.google.com/googleplay/android-developer/answer/11926878)) | it does | `check-play-bundle.py` reads it from the bundle |
| Native libraries built for 16 KB memory pages, for apps targeting Android 15 and later ([16 KB pages](https://android-developers.googleblog.com/2025/05/prepare-play-apps-for-devices-with-16kb-page-size.html)) | all eight are | the same script reads each library; `zipalign -c -P 16` passes on the splits |
| A base module up to 500 MB, one asset pack up to 1.5 GB, 4 GB installed at once ([size limits](https://support.google.com/googleplay/android-developer/answer/9859372)) | 32 MB, 345 MB, 377 MB | bundletool 1.18.1; Play's own sums can differ a little |
| A privacy policy on the listing **and** inside the app, for every app ([User Data](https://support.google.com/googleplay/android-developer/answer/10144311)) | both, the same text | [privacy-policy.md](privacy-policy.md); `PolicyTest` |
| The Data safety form, also for an app that collects nothing ([Data safety](https://support.google.com/googleplay/android-developer/answer/10787469)) | answers written: nothing collected, nothing shared | [data-safety.md](data-safety.md); the bundle's permissions are checked against it |
| A generative AI app prevents restricted content and lets people report an answer without leaving the app ([AI-Generated Content](https://support.google.com/googleplay/android-developer/answer/13985936)) | Report under every answer; standard models only; a few sentences on every prompt, tried on the starter model | [ai-content-policy.md](ai-content-policy.md); `PlayEditionTest`. **Whether sending the report by email satisfies the reviewer is Google's to say** |
| A content rating, a target audience, and the ads, health, financial and other declarations ([app content](https://support.google.com/googleplay/android-developer/answer/9859455)) | answers written: adults, no ads, none of the rest | [content-rating.md](content-rating.md) |
| Icon 512 × 512 as a 32-bit PNG; feature graphic 1024 × 500 and 2 to 8 screenshots as 24-bit PNGs with no alpha ([preview assets](https://support.google.com/googleplay/android-developer/answer/9866151)) | all in that form, with alt text | `check-play-listing.py` |
| Name up to 30 characters, short description 80, full description 4000 ([set up your app](https://support.google.com/googleplay/android-developer/answer/9859152)) | 22, 77 and about 2,650 | the same script |
| From 15 February 2027: code over 10 MB shrunk, optimised and renamed by a quarter or more; memory under Play's thresholds ([memory and code](https://support.google.com/googleplay/android-developer/answer/18852573)) | 4.2 MB of code after R8 (29.5 MB before), so under the 10 MB where the rule starts. **Memory on a phone: not measured** | `check-play-bundle.py`; [release.md](release.md#what-play-measures-from-15-february-2027) |
| A new personal developer account runs a closed test, 12 testers for 14 days, before production ([testing](https://support.google.com/googleplay/android-developer/answer/14151465)) | yours to do, or to avoid with an organization account | [release.md](release.md) |

## Before the first upload: what only Dennis can do

- **Confirm the app ID.** `org.catetech.phosphor.u.play` can never be changed after the
  first upload. To use another, change `applicationIdSuffix` in `app/build.gradle.kts` first.
- **Choose a support email address.** It is public on the listing, it is where reports are
  sent, and it belongs in the privacy policy's Contact. It goes in three places:
  `PLAY_REPORT_EMAIL` in the Play Edition repository's secrets (a tagged build stops without
  it), the listing, and the Contact sentence of PRIVACY.md.
- **Open the Play Console account, and make the upload key.** [release.md](release.md),
  steps 0 and 1. The kind of account decides what Play shows the public about you: a
  personal one your name and country, an organization its address and a phone number.
- **Read the privacy policy as your own promise** ([privacy-policy.md](privacy-policy.md)).

## Not done, and said so

Nothing here has been through Google's review, and the Play Edition has not been installed
on a phone from Play or from a bundle. **The shrunk code has not run on a phone at all:**
what a computer can check about it is checked (`scripts/check-play-bundle.py`), and
[release.md](release.md#3-try-it-on-a-phone-before-play) says how to try it before anything
goes to Play. See [../TESTING.md](../TESTING.md).
