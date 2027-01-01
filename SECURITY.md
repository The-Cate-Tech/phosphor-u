# Security

## Reporting

Please report security problems privately: open the
[Security tab](https://github.com/The-Cate-Tech/phosphor-u/security) and choose **Report a
vulnerability**. If that button isn't there, open an issue that only asks for a private
contact, and leave the details out of it. Say what happens, on which version, and how to
make it happen.

## How this is checked

**Every week**, an automatic scan looks for leaked secrets (gitleaks, the whole git
history).
The results are public under [Actions](https://github.com/The-Cate-Tech/phosphor-u/actions/workflows/security-scan.yml).

**Every release** comes with `SHA256SUMS`, so you can check that your download arrived intact.

**Last review: 22 December 2026.**

- Source: the whole git history was searched for secrets and for the published markers of
  LeaderboardCoup, the fake AI agent skills campaign reported that week. None found.
- Release file: the APK matched its published checksum. It was unpacked and searched for the
  same markers, and had none.
- Dependencies: not scanned yet.

This was not an antivirus scan, and it did not cover older releases. No scan
catches everything, so reports are welcome.

## What protects your chats

Android keeps the app's files from other apps and encrypts them with the phone's lock;
Android's cloud backup is off for the app. The optional app lock (0.22.0) is Android's own
fingerprint, face or PIN prompt, and keeps other people out of the app on an unlocked
phone; it is not a second layer of encryption. A backup locked with a passphrase is
AES-256-GCM with an Argon2id key (the format is in `app/src/main/java/.../data/Vault.kt`
and docs/DECISIONS.md); a backup you save without one is a plain zip, and the app says so.
Problems in any of these are security reports: please send them as above.

## Supported versions

Only the newest release gets fixes.

## History rewritten for privacy, 2027-01-01

A security and privacy audit found one person's first name in old commits of this repository. It was
removed from the history, so later commits and tags have new ids. Today's files and the app
didn't change. If you cloned this repository before, clone it again. Why, and what was checked:
[SECURITY-AUDITS.md](https://github.com/The-Cate-Tech/phosphor-suite/blob/main/SECURITY-AUDITS.md).
