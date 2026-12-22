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

## Supported versions

Only the newest release gets fixes.
