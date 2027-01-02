#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Dennis Godowsky
#
# Tag the version in app/build.gradle.kts and push the tag: GitHub then builds, signs and
# publishes the release (.github/workflows/build.yml). Run on main, after pushing.
# It refuses when git has no name and address of its own to sign the tag with, or one that
# is this computer's: a tag says who made it, in public, for good.
set -euo pipefail
cd "$(dirname "$0")/.."
version=$(sed -n 's/.*versionName = "\([^"]*\)".*/\1/p' app/build.gradle.kts)
tag="v$version"
grep -q "^## $version " CHANGELOG.md || { echo "CHANGELOG.md has no '## $version' entry: write it first" >&2; exit 1; }
[ -z "$(git status --porcelain)" ] || { echo "uncommitted changes: commit and push first" >&2; exit 1; }
git fetch -q origin main --tags
[ "$(git rev-parse HEAD)" = "$(git rev-parse origin/main)" ] || { echo "main isn't pushed (or is behind): git pull / git push first" >&2; exit 1; }
if git rev-parse -q --verify "refs/tags/$tag" >/dev/null; then
    echo "$tag already exists: raise versionName (and versionCode) in app/build.gradle.kts" >&2
    exit 1
fi
# who the tag will say made it. Left to itself git signs a tag as ACCOUNT@COMPUTER, which put a
# computer's network name into an old tag here (docs/DECISIONS.md, "No computer's own name")
tagger_name="$(git config user.name || true)"
tagger_mail="$(git config user.email || true)"
this_pc="$(hostname 2>/dev/null | tr 'A-Z' 'a-z' || true)"
mail_host="$(printf '%s' "${tagger_mail##*@}" | tr 'A-Z' 'a-z')"
local_mail=0
case "$mail_host" in
    ""|*.lan|*.local|*.localdomain|*.internal|*.home|*.home.arpa|*.ts.net|localhost) local_mail=1 ;;
    *.*) ;;
    *) local_mail=1 ;;
esac
[ -n "$this_pc" ] && { [ "$mail_host" = "$this_pc" ] || [ "$mail_host" = "${this_pc%%.*}" ]; } && local_mail=1
if [ -z "$tagger_name" ] || [ -z "$tagger_mail" ] || [ "$local_mail" = 1 ]; then
    echo "git would sign this tag with a name made from this account and this computer, and a tag is public for good. Give git a name and an address that aren't the computer's, then run this again:
  git config --global user.name \"YOUR NAME\"
  git config --global user.email \"ID+LOGIN@users.noreply.github.com\"
(GitHub shows that address under Settings, Emails.) Nothing was tagged." >&2
    exit 1
fi
git tag -a "$tag" -m "Phosphor U $version"
git push -q origin "$tag"
echo "Tagged $tag. GitHub is building it: https://github.com/The-Cate-Tech/phosphor-u/actions"
