#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Dennis Godowsky
#
# Makes the Play Edition's repository from this one. The app has one source; the Play
# Edition's repository (The-Cate-Tech/phosphor-u-play) is that source with the Play Edition's
# own front page and build in front of it:
#   every tracked file here, as it is at HEAD
#   play-edition/README.md                    -> README.md   (this repository's README is kept as README-PHOSPHOR-U.md)
#   play-edition/.github/workflows/build.yml  -> .github/workflows/build.yml
#   SOURCE                                    which commit of phosphor-u it was made from
#
# Usage: scripts/make-play-repo.sh <a checkout of phosphor-u-play>
# It changes files in that folder and stops there: look at `git status` in it, then commit
# and push yourself.
set -euo pipefail
root=$(cd "$(dirname "$0")/.." && pwd)
dest=${1:?usage: scripts/make-play-repo.sh <a checkout of phosphor-u-play>}
[ -d "$dest/.git" ] || { echo "$dest isn't a git checkout" >&2; exit 1; }
dest=$(cd "$dest" && pwd)
[ "$dest" != "$root" ] || { echo "that's this repository" >&2; exit 1; }
cd "$root"
[ -z "$(git status --porcelain)" ] || { echo "uncommitted changes here: commit first, so SOURCE names a real commit" >&2; exit 1; }
commit=$(git rev-parse HEAD)
# what the last run put there and this one doesn't is removed, so a deleted file doesn't linger
(cd "$dest" && git ls-files -z | xargs -0 -r rm -f --)
git archive --format=tar HEAD | tar -x -C "$dest"
mv "$dest/README.md" "$dest/README-PHOSPHOR-U.md"
cp play-edition/README.md "$dest/README.md"
cp play-edition/.github/workflows/build.yml "$dest/.github/workflows/build.yml"
rm -rf "$dest/play-edition"
rm -f "$dest/scripts/make-play-repo.sh"
# the links that must point at this copy's own pages
sed -i 's#The-Cate-Tech/phosphor-u/actions#The-Cate-Tech/phosphor-u-play/actions#g; s#The-Cate-Tech/phosphor-u/security#The-Cate-Tech/phosphor-u-play/security#g' "$dest/SECURITY.md" "$dest/scripts/tag-release.sh"
printf 'Made from https://github.com/The-Cate-Tech/phosphor-u at commit\n%s\nby scripts/make-play-repo.sh. Change things there, not here.\n' "$commit" > "$dest/SOURCE"
echo "Wrote the Play Edition into $dest from $commit."
(cd "$dest" && git status --short | head -20)
