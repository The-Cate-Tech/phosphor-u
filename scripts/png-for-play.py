#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2027 Dennis Godowsky
"""Rewrites PNG files in the form Google Play's listing takes, in place.

    png-for-play.py opaque FILE...   24-bit RGB with no alpha channel: what Play takes for
                                     screenshots and the feature graphic. A see-through pixel
                                     is laid over the app's own background colour first.
    png-for-play.py alpha FILE...    32-bit RGBA: what Play takes for the store icon.

Google asks for screenshots and the feature graphic as 24-bit PNGs with no alpha channel,
and for the icon as a 32-bit one, and the screens the tests draw come out the other way
round. Python's own library only: no ImageMagick or Pillow needed. Reads 8-bit RGB and RGBA files that aren't
interlaced, which is what Paparazzi and rsvg-convert write.
"""
import struct
import sys
import zlib

BACKGROUND = (0x11, 0x13, 0x18)  # Modern.bg in app/src/main/java/.../ui/Theme.kt
SIGNATURE = b"\x89PNG\r\n\x1a\n"


def read(path):
    """-> width, height, channels (3 or 4), rows of raw bytes"""
    data = open(path, "rb").read()
    if data[:8] != SIGNATURE:
        sys.exit(f"{path}: not a PNG file")
    at, packed, head = 8, b"", None
    while at < len(data):
        size, kind = struct.unpack(">I4s", data[at:at + 8])
        body = data[at + 8:at + 8 + size]
        if kind == b"IHDR":
            head = struct.unpack(">IIBBBBB", body)
        elif kind == b"IDAT":
            packed += body
        at += 12 + size
    width, height, depth, colour, _, _, interlace = head
    if depth != 8 or colour not in (2, 6) or interlace:
        sys.exit(f"{path}: only 8-bit RGB or RGBA without interlacing can be read (this is depth {depth}, colour type {colour})")
    n = 3 if colour == 2 else 4
    raw = zlib.decompress(packed)
    stride = width * n
    rows, before = [], bytearray(stride)
    for y in range(height):
        start = y * (stride + 1)
        kind, row = raw[start], bytearray(raw[start + 1:start + 1 + stride])
        if kind == 1:
            for i in range(n, stride):
                row[i] = (row[i] + row[i - n]) & 255
        elif kind == 2:
            for i in range(stride):
                row[i] = (row[i] + before[i]) & 255
        elif kind == 3:
            for i in range(stride):
                row[i] = (row[i] + (((row[i - n] if i >= n else 0) + before[i]) >> 1)) & 255
        elif kind == 4:
            for i in range(stride):
                a = row[i - n] if i >= n else 0
                b = before[i]
                c = before[i - n] if i >= n else 0
                p = a + b - c
                pa, pb, pc = abs(p - a), abs(p - b), abs(p - c)
                row[i] = (row[i] + (a if pa <= pb and pa <= pc else b if pb <= pc else c)) & 255
        elif kind != 0:
            sys.exit(f"{path}: unknown filter {kind} in row {y}")
        rows.append(row)
        before = row
    return width, height, n, rows


def chunk(kind, body):
    return struct.pack(">I", len(body)) + kind + body + struct.pack(">I", zlib.crc32(kind + body))


def write(path, width, height, n, rows):
    """Tries three ways of preparing the rows for packing and keeps the smallest file."""
    stride = width * n
    best = None
    for kind in (0, 1, 2):
        out, before = bytearray(), bytes(stride)
        for row in rows:
            out.append(kind)
            if kind == 0:
                out += row
            elif kind == 1:
                out += row[:n] + bytes((row[i] - row[i - n]) & 255 for i in range(n, stride))
            else:
                out += bytes((row[i] - before[i]) & 255 for i in range(stride))
            before = row
        packed = zlib.compress(bytes(out), 9)
        if best is None or len(packed) < len(best):
            best = packed
    head = struct.pack(">IIBBBBB", width, height, 8, 2 if n == 3 else 6, 0, 0, 0)
    with open(path, "wb") as f:
        f.write(SIGNATURE + chunk(b"IHDR", head) + chunk(b"IDAT", best) + chunk(b"IEND", b""))


def opaque(rows, n):
    if n == 3:
        return rows
    out = []
    for row in rows:
        flat = bytearray(len(row) // 4 * 3)
        for x in range(len(row) // 4):
            r, g, b, a = row[x * 4:x * 4 + 4]
            if a != 255:
                r, g, b = ((c * a + back * (255 - a) + 127) // 255 for c, back in zip((r, g, b), BACKGROUND))
            flat[x * 3:x * 3 + 3] = bytes((r, g, b))
        out.append(flat)
    return out


def with_alpha(rows, n):
    if n == 4:
        return rows
    out = []
    for row in rows:
        full = bytearray(len(row) // 3 * 4)
        for x in range(len(row) // 3):
            full[x * 4:x * 4 + 4] = row[x * 3:x * 3 + 3] + b"\xff"
        out.append(full)
    return out


def main():
    if len(sys.argv) < 3 or sys.argv[1] not in ("opaque", "alpha"):
        sys.exit(__doc__)
    for path in sys.argv[2:]:
        width, height, n, rows = read(path)
        if sys.argv[1] == "opaque":
            write(path, width, height, 3, opaque(rows, n))
        else:
            write(path, width, height, 4, with_alpha(rows, n))
        print(f"{path}: {width} x {height}, {'RGB, no alpha' if sys.argv[1] == 'opaque' else 'RGBA'}")


if __name__ == "__main__":
    main()
