# The privacy policy, and where Google Play wants it

The policy itself is [PRIVACY.md](../../PRIVACY.md), at the top of the repository. It is
one file, and Play wants it in two places:

| Where | What to give |
|---|---|
| Play Console → Policy → App content → Privacy policy | `https://github.com/The-Cate-Tech/phosphor-u-play/blob/main/PRIVACY.md` |
| Inside the app | nothing to do: the build copies PRIVACY.md into the app (`app/build.gradle.kts`), and it is read under Settings → Privacy and backup → **Read the privacy policy**, and at the foot of Settings. It needs no connection, and offers the web page too |

Google's rule, from its [User Data policy](https://support.google.com/googleplay/android-developer/answer/10144311)
(read 1 January 2027): every app posts a privacy policy link in Play Console **and** a link
or the text inside the app, also an app that collects nothing.

## What Google asks of the policy, and where it is

| Google asks for | In PRIVACY.md |
|---|---|
| a title that calls it a privacy policy | the first line |
| the app, or the developer named on the listing, named in it | the first paragraph names both editions and Dennis Godowsky (Cate-Tech) |
| who the developer is, and a way to ask about privacy | Contact |
| what is accessed, collected, used and shared, and with whom | What is collected; What the app can reach on your phone, and why; The internet; What leaves the phone |
| how it is kept safe | How your information is kept safe |
| how long it is kept, and how it is deleted | How long it is kept, and how to delete it |
| a public address that isn't a PDF, isn't limited to some countries and can't be edited by visitors | the GitHub page above |

`PolicyTest` fails the build when one of these parts goes missing from the file, when the
copy in the app isn't the file, or when the file uses Markdown the app can't draw (a table,
a link in brackets).

## Before the first upload

- **The support email.** Contact says "the support email address shown on the app's Google
  Play listing" and gives the issues page, which is a way to ask and so meets the rule. When
  the address is chosen, write it into that sentence as well: a reviewer then finds it
  without opening the listing.
- **Read it once as your own promise.** It says a report someone emails you is kept in your
  mailbox, used only to decide which models the app offers, shown to nobody else, and
  deleted when they ask. If you'd do it differently, change the sentence, not the practice.
- **The address is in the app** (`PRIVACY_URL` in each edition's `Edition.kt`; a test checks
  it). If the policy ever moves, say to a site of its own, change it there, in this file, in
  Play Console and in the listing, and leave a copy at the old address: apps already
  installed still point to it.

A site of its own would be GitHub Pages for the repository (Settings → Pages → Deploy from a
branch → `main`, `/ (root)`). It isn't needed: Play's rule is met by the page above.

## When the policy changes

Change PRIVACY.md and its date, in phosphor-u. The next release carries the new text inside
the app; the web page changes when the Play Edition's repository is written again
(`scripts/make-play-repo.sh`). If what leaves the phone changes, the Data safety form
([data-safety.md](data-safety.md)) changes first, before the release.
