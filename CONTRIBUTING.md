# Contributing to Phosphor U

Thank you for looking. A few things keep Phosphor U free and its history clean.

## Where changes go

This repository is the one source for both editions. The Play Edition's repository,
[phosphor-u-play](https://github.com/The-Cate-Tech/phosphor-u-play), is written from this
one by `scripts/make-play-repo.sh`: send changes here, also when they are about the Play
Edition.

## Licence of what you send

Phosphor U is GPL-3.0-or-later ([LICENSE](LICENSE)). Anything you contribute comes in under
the same licence. Add the two-line header to any new source file:

```
// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
```

If the file is mostly your own work, add your own copyright line under it. You keep the
copyright in what you wrote. The GPL is what lets everyone else use it.

## Sign off your commits (DCO)

Each commit of yours carries a `Signed-off-by:` line (`git commit -s`). It means you agree
to the [Developer Certificate of Origin](https://developercertificate.org/): you wrote the
change, or have the right to submit it under the project's licence. It is a statement only
a person can make, about their own work.

## New dependencies, models and voices

Phosphor U only takes things that keep it free to use for anything:

- **code**: a licence compatible with GPL-3.0 (MIT, BSD, ISC, Apache-2.0, MPL-2.0,
  LGPL-3.0, GPL-3.0...). `scripts/check-licences.py` fails the build when a library has no
  line in `app/src/main/assets/licenses/NOTICES.md`.
- **models** in the download list: Apache-2.0 or as open, pinned to a commit and a SHA-256
  (`data/Catalog.kt`, and each edition's `Edition.kt`). The Play Edition's list takes only
  standard releases.
- **voices**: the weights and the recordings they were trained on under Apache-2.0, MIT,
  BSD, CC0 or CC BY.
- **nothing that phones home.** No analytics, crash reporting, ads or account libraries,
  and no Google Play services, in either edition.

Add each one to [docs/LICENSING.md](docs/LICENSING.md) and to NOTICES.md, with where you
read its licence.

## AI-assisted work

Phosphor U is written with an AI programming assistant, and says so. If you use one, that's
fine. Say so in the commit with an `Assisted-by:` line naming the tool. Don't list an AI as
an author or co-author, and don't let one sign off for you: you understand and have tested
what you send, and you answer for it, not the tool. The Phosphor suite's AI policy will be
added here as `AI-POLICY.md` when it is published.

## Before you send it

```
scripts/fetch-u-parts.sh
python3 scripts/check-licences.py
./gradlew testDirectDebugUnitTest testPlayDebugUnitTest
```

Then, in the same change: a line in [CHANGELOG.md](CHANGELOG.md); an entry in
[docs/DECISIONS.md](docs/DECISIONS.md) if you chose between real alternatives; and
[docs/TESTING.md](docs/TESTING.md) if what is tested changed. Write what you tested and what
you didn't: a check nobody ran is written down as not run.

## The name

Forks are welcome under the GPL. A fork you distribute needs its own name and icon
([TRADEMARKS.md](TRADEMARKS.md)).
