#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2027 Dennis Godowsky
"""Looks inside a built Play Edition bundle (.aab) for what Google's pages ask of an upload
and what a shrunk build can silently lose. Python's own library only.

    scripts/check-play-bundle.py app/build/outputs/bundle/playRelease/app-play-release.aab

  the app ID, the version, and that it targets Android 16 (API 36) or newer
  the permissions: exactly the ones docs/play/data-safety.md declares, so a library that
      adds one (an advertising ID, say) stops the build before it reaches Play
  the code: how much there is, and that it went through R8 when there is more than 10 MB of
      it (Play's rule from 15 February 2027), with the map Play uses to read crash reports
  every native method in the code still has the name its library knows it by, and the
      classes native code reads by name (proguard-play.pro) kept theirs, after shrinking
  every native library is laid out for 16 KB memory pages
  the voice is there as an install-time asset pack

It cannot say what Play will measure as a download size, or the percentages Play's App
bundle explorer shows for shrinking, optimisation and renaming: those are Play's own sums.
Exits 1 and says what's wrong.
"""
import pathlib
import re
import struct
import sys
import zipfile

EXPECTED_ID = "org.catetech.phosphor.u.play"
# docs/play/data-safety.md lists these four. The fifth is AndroidX's own: a permission the
# app defines for itself so that no other app can send it broadcasts. Nobody is asked for it.
EXPECTED_PERMISSIONS = {
    "android.permission.INTERNET",
    "android.permission.RECORD_AUDIO",
    "com.android.alarm.permission.SET_ALARM",
    "android.permission.USE_BIOMETRIC",
    EXPECTED_ID + ".DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION",
}
MIN_TARGET = 36
DEX_LIMIT = 10 * 1024 * 1024  # over this, Play asks for shrunk, optimised and renamed code
wrong = []


def bad(what):
    wrong.append(what)


# ---- a compiled manifest is a protobuf: read it without knowing its schema
def varint(b, at):
    n = shift = 0
    while True:
        c = b[at]
        at += 1
        n |= (c & 0x7F) << shift
        if not c & 0x80:
            return n, at
        shift += 7


def fields(b):
    """-> [(number, value)] where value is an int or bytes; None if b isn't a message"""
    out, at = [], 0
    try:
        while at < len(b):
            key, at = varint(b, at)
            number, kind = key >> 3, key & 7
            if number == 0:
                return None
            if kind == 0:
                v, at = varint(b, at)
            elif kind == 1:
                v, at = b[at:at + 8], at + 8
            elif kind == 2:
                size, at = varint(b, at)
                v, at = b[at:at + size], at + size
                if len(v) != size:
                    return None
            elif kind == 5:
                v, at = b[at:at + 4], at + 4
            else:
                return None
            out.append((number, v))
    except IndexError:
        return None
    return out if at == len(b) else None


def attributes(b, found, element=""):
    """Walks the manifest, collecting (element, attribute name, value)."""
    f = fields(b)
    if f is None:
        return
    strings = {n: v for n, v in f if isinstance(v, bytes)}
    # an XmlElement has its name in field 2 or 3 and attributes in field 4; an XmlAttribute
    # has namespace 1, name 2, value 3. Both shapes are tried; wrong guesses find nothing.
    name = strings.get(2, b"")
    value = strings.get(3, b"")
    if re.fullmatch(rb"[A-Za-z][A-Za-z0-9_]*", name or b"") and value is not None and fields(value) is None or value == b"":
        try:
            found.append((element, name.decode(), value.decode()))
        except UnicodeDecodeError:
            pass
    here = element
    for n, v in f:
        if isinstance(v, bytes) and n in (2, 3) and re.fullmatch(rb"[a-z][a-z-]*", v) and any(m == 4 for m, _ in f):
            here = v.decode()
    for n, v in f:
        if isinstance(v, bytes) and len(v) > 2:
            attributes(v, found, here)


# ---- a .dex file: the classes it defines and the methods each one has
def uleb(b, at):
    n = shift = 0
    while True:
        c = b[at]
        at += 1
        n |= (c & 0x7F) << shift
        if not c & 0x80:
            return n, at
        shift += 7


def dex_classes(b):
    """-> {class descriptor: {method name: is native}}, and the R8/D8 marker strings"""
    u32 = lambda at: struct.unpack_from("<I", b, at)[0]
    n_str, o_str, n_type, o_type = u32(0x38), u32(0x3C), u32(0x40), u32(0x44)
    n_meth, o_meth, n_class, o_class = u32(0x58), u32(0x5C), u32(0x60), u32(0x64)

    def string(i):
        at = u32(o_str + 4 * i)
        _, at = uleb(b, at)
        return b[at:b.index(b"\0", at)].decode("utf-8", "replace")

    type_name = lambda i: string(u32(o_type + 4 * i))
    method = lambda i: string(struct.unpack_from("<HHI", b, o_meth + 8 * i)[2])
    classes = {}
    for c in range(n_class):
        class_idx, _, _, _, _, _, data_off, _ = struct.unpack_from("<8I", b, o_class + 32 * c)
        methods = {}
        if data_off:
            at = data_off
            counts = []
            for _ in range(4):
                v, at = uleb(b, at)
                counts.append(v)
            for _ in range(counts[0] + counts[1]):      # fields: index, flags
                _, at = uleb(b, at)
                _, at = uleb(b, at)
            for group in (counts[2], counts[3]):         # direct, then virtual methods
                idx = 0
                for _ in range(group):
                    diff, at = uleb(b, at)
                    flags, at = uleb(b, at)
                    _, at = uleb(b, at)
                    idx += diff
                    methods[method(idx)] = bool(flags & 0x100) or methods.get(method(idx), False)
        classes[type_name(class_idx)] = methods
    markers = [m.group(0).decode("utf-8", "replace") for m in re.finditer(rb"~~(R8|D8|L8)\{[^}]*\}", b)]
    return classes, markers


def jni_symbol(descriptor, method):
    """('Lorg/catetech/x/Y$Z;', 'run_it') -> Java_org_catetech_x_Y_00024Z_run_1it, the name a
    native library exports for it"""
    def mangle(s):
        return "".join(c if c.isascii() and c.isalnum() else "_1" if c == "_" else "_" if c == "/" else f"_0{ord(c):04x}" for c in s)
    return "Java_" + mangle(descriptor[1:-1]) + "_" + mangle(method)


# Whole packages whose classes native code reads by name: app/proguard-play.pro keeps them
# as they are, and this checks that it still does.
KEPT_WHOLE = ("com.k2fsa.sherpa.onnx.", "com.google.ai.edge.litertlm.", "org.catetech.phosphor.u.engine.LlamaNative", "org.catetech.phosphor.u.pixel.SpriteNative")


def main():
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    aab = zipfile.ZipFile(sys.argv[1])
    names = aab.namelist()

    # ---- the manifest
    found = []
    attributes(aab.read("base/manifest/AndroidManifest.xml"), found)
    get = lambda attr: next((v for _, a, v in found if a == attr and v), "")
    package, code, version = get("package"), get("versionCode"), get("versionName")
    target, lowest = get("targetSdkVersion"), get("minSdkVersion")
    print(f"ok  {package} {version} (version code {code}), Android {lowest}+ targeting API {target}")
    if package != EXPECTED_ID:
        bad(f"the app ID is {package}, not {EXPECTED_ID}")
    if not target.isdigit() or int(target) < MIN_TARGET:
        bad(f"it targets API {target or '?'}, and Play takes {MIN_TARGET} or newer from a new app")
    asked = {v for _, a, v in found if a == "name" and re.search(r"\.permission\.[A-Z_]+$|_PERMISSION$", v)}
    if asked != EXPECTED_PERMISSIONS:
        for p in sorted(asked - EXPECTED_PERMISSIONS):
            bad(f"a permission nobody declared: {p}. Find which library brought it; if it stays, docs/play/data-safety.md and the Data safety form change first")
        for p in sorted(EXPECTED_PERMISSIONS - asked):
            bad(f"the permission {p} is gone: take it out of docs/play/data-safety.md and of this script")
    else:
        print(f"ok  permissions: the four in docs/play/data-safety.md, and AndroidX's own one")
    if any("AD_ID" in v for _, _, v in found):
        bad("the manifest names the advertising ID")

    # ---- the code
    dex = [n for n in names if re.fullmatch(r"base/dex/classes\d*\.dex", n)]
    classes, markers, size = {}, [], 0
    for n in dex:
        data = aab.read(n)
        size += len(data)
        c, m = dex_classes(data)
        classes.update(c)
        markers += m
    shrunk = any(m.startswith("~~R8") and '"compilation-mode":"release"' in m for m in markers)
    print(f"ok  code: {size / 1048576:.1f} MB in {len(dex)} dex file{'s' if len(dex) != 1 else ''}, {len(classes)} classes, " +
          ("shrunk by R8" if shrunk else "not shrunk"))
    if size > DEX_LIMIT and not shrunk:
        bad(f"{size / 1048576:.1f} MB of code that R8 hasn't shrunk: over 10 MB, Play asks for shrinking, optimisation and renaming (docs/play/release.md)")
    if shrunk and "BUNDLE-METADATA/com.android.tools.build.obfuscation/proguard.map" not in names:
        bad("shrunk, but the bundle carries no map of the new names: Play couldn't read its crash reports")

    # ---- native code and Kotlin find each other by name
    libs = [n for n in names if re.fullmatch(r"base/lib/arm64-v8a/[^/]+\.so", n)]
    if not libs:
        bad("no arm64 native libraries in the bundle")
    sos = {pathlib.Path(n).name: aab.read(n) for n in libs}
    exported = {m.group(1).decode() for so in sos.values() for m in re.finditer(rb"\x00(Java_[A-Za-z0-9_]+)(?=\x00)", so)}
    natives = lost = 0
    for cls, methods in sorted(classes.items()):
        for meth, native in sorted(methods.items()):
            if not native:
                continue
            natives += 1
            sym = jni_symbol(cls, meth)
            # exported under its JNI name (with or without the argument types after "__"), or
            # registered by the library itself, which then holds the class's and the method's names
            if sym in exported or any(e.startswith(sym + "__") for e in exported):
                continue
            if any(cls[1:-1].encode() + b"\x00" in so and b"\x00" + meth.encode() + b"\x00" in so for so in sos.values()):
                continue
            lost += 1
            bad(f"no native library knows {cls[1:-1]}.{meth}: it was renamed by the shrinker, or its library is missing (app/proguard-play.pro)")
    sink = classes.get("Lorg/catetech/phosphor/u/engine/LlamaNative$Sink;")
    if sink is None or "piece" not in sink:
        lost += 1
        bad("LlamaNative.Sink.piece, which the engine calls for every word of an answer, has lost its name (app/proguard-play.pro)")
    if natives == 0:
        bad("the code has no native methods at all: the engines are missing")
    renamed = 0
    if shrunk and "BUNDLE-METADATA/com.android.tools.build.obfuscation/proguard.map" in names:
        # The map lists each class as "old -> new:" and its members under it. A member that was
        # also copied into another method has extra lines that end in that method's name, so a
        # member counts as renamed only when no line gives it its own name back. Names with a
        # "$" were made by the compilers, not written in the library: native code can't ask for them.
        def members_renamed(cls, seen):
            return [f"{cls}.{name}" for name, now in sorted(seen.items()) if "$" not in name and name not in now]
        was, seen, gone = None, {}, []
        with aab.open("BUNDLE-METADATA/com.android.tools.build.obfuscation/proguard.map") as f:
            for raw in f:
                line = raw.decode("utf-8", "replace").rstrip("\n")
                if not line.strip() or line.lstrip().startswith("#"):
                    continue
                if not line.startswith(" "):
                    if was:
                        gone += members_renamed(was, seen)
                    old, _, now = line.rstrip(":").partition(" -> ")
                    was, seen = (old, {}) if old.startswith(KEPT_WHOLE) and "$$" not in old else (None, {})
                    if was and old != now:
                        gone.append(f"{old} (now {now})")
                elif was:
                    m = re.match(r"\s+(?:\d+:\d+:)?\S+ ([^\s(:]+)(?:\([^)]*\))?(?::\d+)* -> (\S+)$", line)
                    if m and "." not in m.group(1):
                        seen.setdefault(m.group(1), set()).add(m.group(2))
        if was:
            gone += members_renamed(was, seen)
        renamed = len(gone)
        for g in gone[:20]:
            bad(f"{g} lost its name in shrinking, and native code reads it by name (app/proguard-play.pro)")
    if not lost and not renamed:
        print(f"ok  native code: all {natives} native methods are known to a library by their names" +
              (", and the classes native code reads kept theirs" if shrunk else ""))

    # ---- 16 KB pages: every loadable part of every library must be aligned to 16384 or more
    small = []
    for n in libs:
        so = aab.read(n)
        if so[:4] != b"\x7fELF" or so[4] != 2:
            small.append(pathlib.Path(n).name + " (not a 64-bit library)")
            continue
        phoff, = struct.unpack_from("<Q", so, 0x20)
        phentsize, phnum = struct.unpack_from("<HH", so, 0x36)
        for i in range(phnum):
            kind, = struct.unpack_from("<I", so, phoff + i * phentsize)
            align, = struct.unpack_from("<Q", so, phoff + i * phentsize + 0x30)
            if kind == 1 and align < 16384:
                small.append(f"{pathlib.Path(n).name} ({align})")
                break
    if small:
        bad("not built for 16 KB memory pages, which Play requires: " + ", ".join(small))
    else:
        print(f"ok  16 KB pages: all {len(libs)} native libraries are aligned for them")

    # ---- the voice
    voice = [n for n in names if n.startswith("voice/assets/voice/")]
    pack = aab.read("voice/manifest/AndroidManifest.xml") if "voice/manifest/AndroidManifest.xml" in names else b""
    if not voice or b"install-time" not in pack:
        bad("the voice isn't in the bundle as an install-time asset pack")
    else:
        total = sum(aab.getinfo(n).file_size for n in voice)
        print(f"ok  the voice: an install-time asset pack, {total / 1048576:.0f} MB in {len(voice)} files")
    if "base/assets/PRIVACY.md" not in names:
        bad("the privacy policy isn't inside the app (base/assets/PRIVACY.md)")
    else:
        print("ok  the privacy policy is inside the app")

    if wrong:
        print("\nNot ready for Play Console:", file=sys.stderr)
        for w in wrong:
            print(f"  - {w}", file=sys.stderr)
        sys.exit(1)
    print("The bundle has what Google's pages ask of an upload, as far as a file can show. Its download\n"
          "sizes and the percentages in Play's App bundle explorer are Play's to work out: look after the upload.")


if __name__ == "__main__":
    main()
