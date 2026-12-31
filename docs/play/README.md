# Phosphor U Play Edition: what Google Play needs

Everything to put Phosphor U on Google Play, in the order Play Console asks for it. Each
file is written so its text can be pasted into the form it names.

| File | Where it goes in Play Console |
|---|---|
| [release.md](release.md) | the steps, start to finish: account, signing, testing, production |
| [store-listing.md](store-listing.md) | Grow → Store presence → Main store listing |
| [graphics/](graphics/) | the same page: icon, feature graphic, phone screenshots |
| [privacy-policy.md](privacy-policy.md) | Policy → App content → Privacy policy (it needs a public address: see the file) |
| [data-safety.md](data-safety.md) | Policy → App content → Data safety |
| [content-rating.md](content-rating.md) | Policy → App content → Content rating, Target audience, Ads, and the other declarations |
| [ai-content-policy.md](ai-content-policy.md) | how the app meets Play's AI-Generated Content policy; the reviewer may ask |
| [review-notes.md](review-notes.md) | Policy → App content → App access, and notes for the reviewer |

## What the Play Edition is

The same app as the APK on GitHub, from the same source, built as its own *edition*
(`play`, in `app/build.gradle.kts`). It differs in five ways, all of them for Play's rules:

1. **Its own app ID,** `org.catetech.phosphor.u.play`, so it and the GitHub APK can both be
   on one phone, and each updates from its own place.
2. **An app bundle (`.aab`), with the voice as an install-time asset pack.** Play takes a
   base module of at most 200 MB; the voice models are 427 MB. Measured for 0.22.0 with
   Google's bundletool: base 41 MB, voice pack 345 MB (compressed downloads). The pack
   arrives with the install, so the voice still works offline from the first start. No
   Google library is in the app for this.
3. **A standard starter model.** Gemma 4 E2B as Google published it, where the GitHub
   edition starts with a variant that has its refusals removed. No model in the Play
   Edition's download list is an "uncensored" one.
4. **One line added to every prompt,** telling the model never to write sexual content
   involving minors, help harm a child, or help deceive or defraud people.
5. **Report on every answer.** It hides the answer and keeps a report on the phone, which the
   person can send to the developer by email. Nothing is sent by itself.

It still has no account, no ads, no analytics, no crash reporting and no Google Play
services library, and makes no connection but a model download the person taps.

## Before the first upload: three things only Dennis can decide

- **The app ID.** `org.catetech.phosphor.u.play` can never be changed after the first
  upload. To use another, change `applicationIdSuffix` in `app/build.gradle.kts` first.
- **A support email address** that will be public on the listing, and that reports are sent
  to. Put it in `~/.gradle/gradle.properties` (not in the repository):
  `phosphor.reportEmail=you@example.org`. Without it, Send opens the email app with no
  address filled in.
- **Where the privacy policy lives.** Play needs a public web address for it.

## Not done, and said so

Nothing here has been through Google's review, and the Play Edition has not been installed
on a phone from Play or from a bundle. See [../TESTING.md](../TESTING.md).
