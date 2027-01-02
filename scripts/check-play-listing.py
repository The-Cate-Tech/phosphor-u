#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2027 Dennis Godowsky
"""Checks docs/play/ against what Google asks of a Play listing, so a picture or a text that
isn't in that form is found here and not in Play Console. Python's own library only.

  the texts in docs/play/store-listing.md   the name (30 characters), the short description
                                            (80) and the full one (4000), and that the counts
                                            the file states are the real ones
  docs/play/graphics/icon-512.png           512 x 512, 32-bit PNG with alpha, up to 1024 KB
  docs/play/graphics/feature-1024x500.png   1024 x 500, 24-bit PNG without alpha
  docs/play/graphics/phone-N.png            2 to 8 of them, 24-bit PNG without alpha, 9:16,
                                            each side 320 to 3840 pixels, up to 8 MB; four or
                                            more at 1080 pixels wide, which Play asks before
                                            it will feature an app

The limits are Google's, read on 2027-01-01:
https://support.google.com/googleplay/android-developer/answer/9866151 (preview assets) and
https://support.google.com/googleplay/android-developer/answer/9859152 (store listing).
Exits 1 and says what's wrong, or prints one line for each thing checked.
"""
import pathlib
import re
import struct
import sys

root = pathlib.Path(__file__).resolve().parents[1]
play = root / "docs" / "play"
wrong = []


def bad(what):
    wrong.append(what)


def png(path):
    """-> width, height, bit depth, colour type, has a transparency chunk, bytes"""
    data = path.read_bytes()
    if data[:8] != b"\x89PNG\r\n\x1a\n":
        return None
    width, height, depth, colour = struct.unpack(">IIBB", data[16:26])
    return width, height, depth, colour, b"tRNS" in data, len(data)


# ---- the texts
listing = (play / "store-listing.md").read_text()
LIMITS = {"App name": 30, "Short description": 80, "Full description": 4000}
for title, limit in LIMITS.items():
    m = re.search(rf"^## {title}(?: \((\d+) of (\d+)\))?\s*\n+```\n(.*?)\n```", listing, re.M | re.S)
    if not m:
        bad(f"store-listing.md: no '## {title}' section with its text in a code block")
        continue
    text = m.group(3)
    n = len(text)
    if n > limit:
        bad(f"{title}: {n} characters, and Play takes {limit}")
    if m.group(1) and (int(m.group(1)) != n or int(m.group(2)) != limit):
        bad(f"{title}: the heading says {m.group(1)} of {m.group(2)}, and it is {n} of {limit}")
    if title != "Full description":
        # Play's metadata rules for the short texts: nothing about rank, price or promotion, no emoji
        for word in ("best", "#1", "top", "free", "new", "sale", "download now", "no ads"):
            if re.search(rf"(?<![a-z]){re.escape(word)}(?![a-z])", text.lower()):
                bad(f"{title}: '{word}' isn't allowed there by Play's metadata rules")
        if any(ord(c) > 0x2BFF for c in text):
            bad(f"{title}: has an emoji or a symbol Play doesn't take there")
    print(f"ok  {title}: {n} of {limit} characters")

# ---- the pictures
g = play / "graphics"
icon = png(g / "icon-512.png") if (g / "icon-512.png").exists() else None
if not icon:
    bad("graphics/icon-512.png is missing or isn't a PNG")
else:
    w, h, depth, colour, _, size = icon
    if (w, h) != (512, 512):
        bad(f"icon-512.png is {w} x {h}, and Play takes 512 x 512")
    if depth != 8 or colour != 6:
        bad("icon-512.png must be a 32-bit PNG with alpha (scripts/png-for-play.py alpha)")
    if size > 1024 * 1024:
        bad(f"icon-512.png is {size // 1024} KB, and Play takes up to 1024 KB")
    print(f"ok  icon-512.png: {w} x {h}, {size // 1024} KB")

feature = png(g / "feature-1024x500.png") if (g / "feature-1024x500.png").exists() else None
if not feature:
    bad("graphics/feature-1024x500.png is missing or isn't a PNG")
else:
    w, h, depth, colour, trns, size = feature
    if (w, h) != (1024, 500):
        bad(f"feature-1024x500.png is {w} x {h}")
    if depth != 8 or colour != 2 or trns:
        bad("feature-1024x500.png must be a 24-bit PNG without alpha (scripts/png-for-play.py opaque)")
    print(f"ok  feature-1024x500.png: {w} x {h}, {size // 1024} KB")

shots = sorted(g.glob("phone-*.png"), key=lambda p: int(re.sub(r"\D", "", p.stem) or 0))
if not 2 <= len(shots) <= 8:
    bad(f"{len(shots)} phone screenshots, and Play takes 2 to 8")
if [p.name for p in shots] != [f"phone-{i}.png" for i in range(1, len(shots) + 1)]:
    bad("the phone screenshots aren't numbered phone-1.png, phone-2.png, … without a gap")
wide = 0
for p in shots:
    info = png(p)
    if not info:
        bad(f"{p.name} isn't a PNG")
        continue
    w, h, depth, colour, trns, size = info
    if depth != 8 or colour != 2 or trns:
        bad(f"{p.name} must be a 24-bit PNG without alpha (scripts/png-for-play.py opaque)")
    if not (320 <= w <= 3840 and 320 <= h <= 3840):
        bad(f"{p.name} is {w} x {h}: each side must be 320 to 3840 pixels")
    if w * 16 != h * 9:
        bad(f"{p.name} is {w} x {h}, which isn't 9:16")
    if size > 8 * 1024 * 1024:
        bad(f"{p.name} is over 8 MB")
    if w >= 1080:
        wide += 1
if shots and wide < 4:
    bad(f"only {wide} screenshots are 1080 pixels wide or more: Play asks for four before it will feature an app")
if shots:
    print(f"ok  {len(shots)} phone screenshots, {wide} of them 1080 pixels wide or more")

# each picture has its line of alt text, and none is longer than Play takes
for name in ["feature-1024x500.png"] + [p.name for p in shots]:
    m = re.search(rf"^\| `{re.escape(name)}` \| (.*?) \|$", listing, re.M)
    if not m:
        bad(f"store-listing.md has no alt text row for {name}")
    elif len(m.group(1)) > 140:
        bad(f"the alt text for {name} is {len(m.group(1))} characters, and Play takes 140")
if not wrong:
    print(f"ok  alt text for the feature graphic and {len(shots)} screenshots, each 140 characters or fewer")

if wrong:
    print("\nNot ready for Play Console:", file=sys.stderr)
    for w in wrong:
        print(f"  - {w}", file=sys.stderr)
    sys.exit(1)
print("The listing's texts and pictures are in the form Google asks for.")
