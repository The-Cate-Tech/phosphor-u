#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2027 Dennis Godowsky
"""No computer's own name in the repository (the suite's rule of 2027-01-01).

Not the name a network gave a machine, not an account's prompt, not a home folder: not in
a file, and not in who a commit says made it. It had happened four ways in the suite: a test
built from a pasted terminal line, tags signed with git's own guess (ACCOUNT@COMPUTER),
packages that name the computer that built them, and a picture of a real window.

This check can't know the real names, and must not: written here they would be public. So
it holds every tracked file to made-up ones. A prompt, a home folder, a tailnet name or a
name that carries an address is either one of those below, or the check fails and says
where. scripts/tag-release.sh checks who a tag would be signed as before it is made.

Adding a name to a list below is saying "I made this one up". Don't add one you read off a
screen. The same check as tests/test_no_local_names.py in Phosphor Local AI, with the lists
cut down to what this repository uses. Python's own library only; CI runs it on every push.
"""
import pathlib
import re
import shutil
import subprocess
import sys

ROOT = pathlib.Path(__file__).resolve().parents[1]

# the only tailnet, accounts and computers that files may name
TAILNETS = {"tail1234"}
ACCOUNTS = {"you", "user", "alex"}
PROMPT_HOSTS = {"this-computer", "syn-2001-0db8-0000-0000-0000-0000-0000-0001"}
# tailnet addresses (100.64.0.0/10): the range itself and one invented one
TAILNET_ADDRESSES = {"100.64.0.0", "100.101.102.103"}
# text that is other people's and stays as they wrote it
# (and this file, whose examples of what is caught would otherwise catch themselves)
NOT_OURS = ("LICENSE", "app/src/main/assets/licenses/", "scripts/check-no-local-names.py")

TS_NET = re.compile(rb"\b[A-Za-z0-9-]+\.([A-Za-z0-9-]+)\.ts\.net\b")
PROMPT = re.compile(rb"(?<![\w.@/-])([a-z_][a-z0-9_.-]{0,31})@([A-Za-z0-9][A-Za-z0-9.-]{0,62}):[~/]")
HOME = re.compile(rb"/home/([A-Za-z0-9_.-]+)/")
# a name an internet provider or a cloud gives a machine carries its address:
# syn-2600-..., ip-10-0-0-7, c-73-12-..., pool-96-...
CARRIES_V6 = re.compile(rb"\b[a-z]{1,8}-((?:[0-9a-f]{1,4}-){5,7}[0-9a-f]{1,4})\b", re.I)
CARRIES_V4 = re.compile(rb"\b(?:ip|c|pool|static|dyn|dhcp|host|cpe|syn)-((?:\d{1,3}-){3}\d{1,3})\b", re.I)
TAILNET_ADDRESS = re.compile(rb"(?<![\d.])100\.(?:6[4-9]|[7-9]\d|1[01]\d|12[0-7])\.\d{1,3}\.\d{1,3}(?![\d.])")
DOC_V4 = ("192-0-2-", "198-51-100-", "203-0-113-")


def problems(data):
    bad = []
    for m in TS_NET.finditer(data):
        if m.group(1).decode() not in TAILNETS:
            bad.append(f"a tailnet name that isn't the made-up one: {m.group(0).decode()}")
    for m in PROMPT.finditer(data):
        user, host = m.group(1).decode(), m.group(2).decode()
        if user not in ACCOUNTS or host not in PROMPT_HOSTS:
            bad.append(f"a terminal prompt with an account or computer that isn't made up: {user}@{host}")
    for m in HOME.finditer(data):
        if m.group(1).decode() not in ACCOUNTS:
            bad.append(f"a home folder that isn't a made-up account's: /home/{m.group(1).decode()}/")
    for m in CARRIES_V6.finditer(data):
        if not m.group(1).lower().startswith(b"2001-0db8-"):
            bad.append("a computer's name that carries a real-looking address (use 2001-0db8-...): " + m.group(0).decode())
    for m in CARRIES_V4.finditer(data):
        if not m.group(1).decode().startswith(DOC_V4):
            bad.append("a computer's name that carries a real-looking address (use 192-0-2-...): " + m.group(0).decode())
    for m in TAILNET_ADDRESS.finditer(data):
        if m.group(0).decode() not in TAILNET_ADDRESSES:
            bad.append(f"a tailnet address that isn't one of the made-up ones: {m.group(0).decode()}")
    return bad


# the check itself is checked first, every time: it must tell a pasted name from a made-up one
EXAMPLES = [
    (b"ssh pc.tail9f3c21.ts.net", True),
    (b"dana@greybox:~/Downloads$ ./gradlew", True),
    (b"File \"/home/dana/Android/Sdk/x\"", True),
    (b"gethostname -> syn-2600-1700-1a2b-3c4d-0000-0000-0000-00ff", True),
    (b"from ip-172-31-4-9.ec2.internal", True),
    (b"tailscale ip -> 100.87.12.4", True),
    (b"ssh desktop.tail1234.ts.net; alex@syn-2001-0db8-0000-0000-0000-0000-0000-0001:~$ ls", False),
    (b"you@this-computer:~$ ./gradlew   /home/you/Android/Sdk/   100.101.102.103", False),
    (b"git clone git@github.com:The-Cate-Tech/phosphor-u.git  https://me:pw@host.org/x", False),
    (b"version 1.2.3-4-5-6-7-8, sha 0a1b2c3d, mailto:someone@example.org, return@launch", False),
]


def main():
    for text, caught in EXAMPLES:
        if bool(problems(text)) is not caught:
            sys.exit(f"the check itself is broken: {text!r} should {'be caught' if caught else 'pass'}")
    if shutil.which("git") is None or not (ROOT / ".git").exists():
        print("not a git checkout: the files are checked where they are pushed from")
        return
    out = subprocess.run(["git", "ls-files", "-z"], cwd=ROOT, capture_output=True, check=True).stdout
    tracked = [p.decode() for p in out.split(b"\0") if p and not p.decode().startswith(NOT_OURS)]
    found, read = [], 0
    for name in tracked:
        try:
            data = (ROOT / name).read_bytes()
        except OSError:
            continue
        if b"\0" in data[:4000]:
            continue  # a picture or a font: looked at by eye (docs/TESTING.md says when)
        read += 1
        found += [f"{name}: {p}" for p in problems(data)]
    # git's own guess for a missing name is ACCOUNT@COMPUTER. This looks at what the checkout
    # holds (on GitHub's machines that is the newest commit).
    mails = set(subprocess.run(["git", "log", "-200", "--format=%ae%n%ce"], cwd=ROOT, capture_output=True, text=True).stdout.split())
    local = re.compile(r"@([^.@]+|.*\.(lan|local|localdomain|internal|home|home\.arpa|ts\.net))$", re.I)
    if any(local.search(m) for m in mails):
        found.append("a commit here names a computer in the address it is signed with (the address itself isn't printed)")
    if found:
        print("\n".join(found[:20]), file=sys.stderr)
        sys.exit("Use a made-up name from scripts/check-no-local-names.py, never one read off a screen.")
    print(f"ok  no computer's own name: {read} text files, and who signed the commits in this checkout")


if __name__ == "__main__":
    main()
