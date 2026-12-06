#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Dennis Godowsky
"""A release's notes: its CHANGELOG.md entry, then how to get and check the APK."""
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
print(f"""
---

## Download

[`Phosphor-U-{version}.apk`](https://github.com/{repo}/releases/download/{tag}/Phosphor-U-{version}.apk): models on your phone itself, offline, with voice.

Open this page on the phone, tap the APK, and allow your browser to install apps when
Android asks (once). Updates install over the top: every release is signed with the same
key. `https://github.com/{repo}/releases/latest/download/Phosphor-U.apk` is always the
newest. To check a download on a computer: `sha256sum -c SHA256SUMS --ignore-missing`.
""")
