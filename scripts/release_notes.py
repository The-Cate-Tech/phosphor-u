#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Dennis Godowsky
"""A release's notes: its CHANGELOG.md entry, then how to get and check the APK (or, in the
Play Edition's repository, what the attached bundle is for)."""
import pathlib
import re
import sys

tag = sys.argv[1]
version = tag.removeprefix("v")
text = pathlib.Path(__file__).resolve().parents[1].joinpath("CHANGELOG.md").read_text()
m = re.search(rf"^## {re.escape(version)} .*?$(.*?)(?=^## |\Z)", text, re.M | re.S)
if not m:
    sys.exit(f"CHANGELOG.md has no entry for {version}")
repo = "The-Cate-Tech/phosphor-u"
print(m.group(1).strip())
# The Play Edition's repository (scripts/make-play-repo.sh writes SOURCE there) releases the
# bundle for Play Console, not something to install.
if pathlib.Path(__file__).resolve().parents[1].joinpath("SOURCE").exists():
    print(f"""
---

## What is attached

`Phosphor-U-Play-{version}.aab` is the Play Edition's signed app bundle, for uploading to
Google Play Console (docs/play/release.md). A bundle can't be installed on a phone: on Google
Play, install Phosphor U from there; without Google Play, the app is
[Phosphor-U-{version}.apk](https://github.com/{repo}/releases) in Phosphor U's own releases.

`Phosphor-U-Play-{version}-mapping.txt.gz` turns the shortened names in a crash note from
the Play Edition back into the real ones. To check a download: `sha256sum -c SHA256SUMS`.
""")
    sys.exit(0)
print(f"""
---

## Download

[`Phosphor-U-{version}.apk`](https://github.com/{repo}/releases/download/{tag}/Phosphor-U-{version}.apk): models on your phone itself, offline, with voice.

Open this page on the phone, tap the APK, and allow your browser to install apps when
Android asks (once). Updates install over the top: every release is signed with the same
key. `https://github.com/{repo}/releases/latest/download/Phosphor-U.apk` is always the
newest. To check a download on a computer: `sha256sum -c SHA256SUMS --ignore-missing`.
""")
