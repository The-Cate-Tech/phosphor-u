#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Dennis Godowsky
#
# Tag the version in app/build.gradle.kts and push the tag: GitHub then builds, signs and
# publishes the release (.github/workflows/build.yml). Run on main, after pushing.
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
git tag -a "$tag" -m "Phosphor U $version"
git push -q origin "$tag"
echo "Tagged $tag. GitHub is building it: https://github.com/The-Cate-Tech/phosphor-u/actions"
