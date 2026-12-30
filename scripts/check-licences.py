#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Dennis Godowsky
"""The APK carries its licences (app/src/main/assets/licenses/): every library the app
builds with has a line in NOTICES.md, every file NOTICES.md names is there, and the GPL
text is the repository's LICENSE. CI runs this; it fails the build when one slips."""
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parents[1]
LIC = ROOT / "app/src/main/assets/licenses"
KNOWN = {  # a Gradle dependency -> the words its line in NOTICES.md must have
    "androidx.compose": "Jetpack Compose", "androidx.activity": "AndroidX",
    "androidx.lifecycle": "AndroidX", "org.jetbrains.kotlinx:kotlinx-coroutines": "kotlinx.coroutines",
    "org.jetbrains.kotlinx:kotlinx-serialization": "kotlinx.serialization",
    "com.google.zxing:core": "ZXing core", "com.journeyapps:zxing-android-embedded": "zxing-android-embedded",
    "com.google.ai.edge.litertlm": "LiteRT-LM", "com.tom-roush:pdfbox-android": "PdfBox-Android", "org.bouncycastle": "Bouncy Castle", "sherpa-onnx": "sherpa-onnx",
}
FETCHED = ("litert-lm/", "../voice/")  # put in place by scripts/fetch-u-parts.sh
errors = []
notices = (LIC / "NOTICES.md").read_text()
gradle = (ROOT / "app/build.gradle.kts").read_text()
for dep in re.findall(r'^\s*implementation\((?:platform\()?(?:files\()?"([^"]+)"', gradle, re.M):
    key = next((k for k in KNOWN if k in dep), None)
    if key is None:
        errors.append(f"{dep}: unknown here; add its licence to NOTICES.md and KNOWN")
    elif KNOWN[key] not in notices:
        errors.append(f"{dep}: no line in NOTICES.md")
if (LIC / "COPYING.txt").read_text() != (ROOT / "LICENSE").read_text():
    errors.append("COPYING.txt differs from LICENSE")
inside = notices.split("## What's inside")[1]
for name in set(re.findall(r"(?<![\w./-])([\w./-]+\.(?:txt|md)|[\w./-]+/LICENSE)\b", inside)):
    if not name.startswith(FETCHED) and not (LIC / name).exists():
        errors.append(f"NOTICES.md names {name}, which isn't there")
if errors:
    sys.exit("licence check failed:\n  " + "\n  ".join(errors))
print("licences: every library is listed, every named file is there")
