# Releasing the Play Edition, start to finish

What only a person with the Play Console account can do is marked **(you)**. Everything else
is in the repository already.

## 0. Once: the account

- **(you)** A Google Play developer account (a one-time fee). An *organization* account
  needs a D-U-N-S number; a *personal* account doesn't, but new personal accounts must run a
  closed test first (step 5). I Digress Technologies LLC could register as an organization.
- **(you)** Verify your identity and the contact details Play asks for.

## 1. Once: decide the three things that can't be changed later

1. **The app ID:** `org.catetech.phosphor.u.play` (`applicationIdSuffix` in
   `app/build.gradle.kts`). It is permanent after the first upload.
2. **The upload key.** Play signs the app people install with a key it holds (Play App
   Signing); you sign what you upload with an *upload key*. Make a new one for this, and
   don't reuse the GitHub release key: if an upload key is lost, Google can replace it, and
   the GitHub edition's key is never put at risk.
3. **The support email,** public on the listing.

Making the upload key (it asks for a password, which you choose and keep):

```bash
keytool -genkeypair -v -keystore ~/phosphor-u-play-upload.jks -alias upload -keyalg RSA -keysize 4096 -validity 10000
```

Keep that file and its password somewhere safe and out of every repository.

## 2. Build the bundle

On the computer, in the repository:

```bash
scripts/fetch-u-parts.sh
```

Write `keystore.properties` in the repository's folder (it is in `.gitignore`; never commit
it) with four lines: `storeFile=` the full path of the `.jks` file, `storePassword=`,
`keyAlias=upload`, `keyPassword=`. And once, in `~/.gradle/gradle.properties`, the line
`phosphor.reportEmail=` followed by your support address. Then:

```bash
./gradlew testPlayDebugUnitTest bundlePlayRelease
```

The bundle is `app/build/outputs/bundle/playRelease/app-play-release.aab` (about 410 MB).

To have GitHub build it instead: in the Play Edition's repository, add the secrets
`PLAY_UPLOAD_KEYSTORE_B64` (the `.jks` file through `base64 -w0`), `PLAY_UPLOAD_KEYSTORE_PASSWORD`,
`PLAY_UPLOAD_KEY_ALIAS`, `PLAY_UPLOAD_KEY_PASSWORD` and `PLAY_REPORT_EMAIL`. A tag `vX.Y.Z`
then attaches the signed `.aab` to a GitHub release, for you to upload to Play by hand.
Nothing uploads to Play by itself: that would need a Google service-account key in GitHub,
which is a decision of its own.

## 3. Create the app in Play Console **(you)**

- Create app → name *Phosphor U: Offline AI*, default language English (United States),
  **App**, **Free**. Accept the declarations.
- Release → Setup → App signing: keep **Play App Signing** on (the default).

## 4. Fill in the forms **(you)**, from these files

| Play Console page | File |
|---|---|
| Main store listing, and the graphics | [store-listing.md](store-listing.md), [graphics/](graphics/) |
| App content → Privacy policy | the public address of [privacy-policy.md](privacy-policy.md) |
| App content → App access | [review-notes.md](review-notes.md) |
| App content → Ads, Content rating, Target audience, the rest | [content-rating.md](content-rating.md) |
| App content → Data safety | [data-safety.md](data-safety.md) |

## 5. Test tracks

1. **Internal testing** first: Testing → Internal testing → Create new release → upload the
   `.aab` → add yourself as a tester → open the opt-in link on the phone and install from
   Play. This is the first time the bundle, the asset pack and Play's signing are tried on a
   real phone: go through "By hand, before a release" in [../TESTING.md](../TESTING.md),
   and above all check that **Talk and the microphone work**, since the voice arrives as
   the asset pack.
2. **Closed testing**, if the account is a personal one created after 13 November 2023:
   Google requires a closed test with at least 12 testers opted in for 14 days running
   before you can apply for production
   ([Google's page](https://support.google.com/googleplay/android-developer/answer/14151465)).
   Organization accounts are not asked for this.
3. **Apply for production** when Play Console offers it, answering its questions about the
   test.

## 6. Production

- Production → Create new release → the same `.aab` (or a newer one with a higher
  `versionCode`) → release notes from [../../CHANGELOG.md](../../CHANGELOG.md), in Play's
  500 characters → countries → **Send for review**.
- Review of a new app can take days. A rejection names a policy: fix that one thing, raise
  `versionCode`, upload again.

## Every later release

1. Raise `versionCode` and `versionName` in `app/build.gradle.kts`; CHANGELOG entry; push.
2. Check Google's current target API rule
   ([target API level requirements](https://support.google.com/googleplay/android-developer/answer/11926878)):
   since 31 August 2026 new apps and updates must target Android 16 (API 36), which 0.22.0
   does. It rises about once a year.
3. Build the bundle, upload to internal testing, try it, promote it.
4. If anything changed about what leaves the phone, update Data safety **before** the
   release, not after.

## Play's size limits, and where 0.22.0 stands

From [Google's page on size limits](https://support.google.com/googleplay/android-developer/answer/9859372),
compressed download sizes:

| Part | Limit | 0.22.0, by bundletool 1.18.1 |
|---|---|---|
| Base module | 200 MB | 41 MB |
| One asset pack | 1.5 GB | 345 MB (the voice) |
| Everything installed at once | 4 GB | 386 MB |

Models are not in the bundle: the person downloads them in the app, or imports their own.

## Android 16 and 16 KB pages

The native libraries are built for 16 KB memory pages (NDK r27), which Play requires of apps
targeting Android 15 and later. Checked for 0.22.0 on the bundle's own split:
`zipalign -c -P 16 -v 4` passes on `base-arm64_v8a.apk`.
