# Two editions, and the other apps

The download from GitHub, the one for Google Play, and how Phosphor U works with the rest of the suite. Back to the [README](../README.md).

## Two editions

One source, two apps (`direct` and `play` in `app/build.gradle.kts`):

| | Phosphor U (this repository's releases) | Phosphor U Play Edition |
|---|---|---|
| Where it comes from | an APK you download | Google Play, once listed |
| App ID | `org.catetech.phosphor.u` | `org.catetech.phosphor.u.play` |
| Needs Google Play | no: works on GrapheneOS with no Google apps | to install and update |
| Google Play libraries inside | none | none |
| Starter model | Gemma 4 E2B Heretic | Gemma 4 E2B, as published |
| Added to your prompts | nothing | a few sentences: no sexual content involving minors, no help harming children, nothing written to trick or defraud people |
| Report on answers | no | yes, kept on the phone; sent only if you send it |
| The voice | inside the APK | an install-time asset pack |
| The code | as written | shrunk by R8, which Play asks for |

Both can be on one phone; a backup from one restores in the other. The Play Edition has its
own repository, [phosphor-u-play](https://github.com/The-Cate-Tech/phosphor-u-play), which
`scripts/make-play-repo.sh` writes from this one, so there is one place to change things.
What Google Play needs (the listing, the data-safety and rating answers, the reviewer's
notes and the release steps) is in [docs/play/](play/README.md). Both editions carry the
same [privacy policy](../PRIVACY.md), inside the app and on the web.
Why it's built this way: [docs/DECISIONS.md](DECISIONS.md#two-editions-0220).

## With the rest of the Phosphor suite

Phosphor U stands alone: it needs no computer and never connects to one. What it shares
with the other apps are files you move yourself.

| App | What connects, and why |
|---|---|
| [Phosphor](https://github.com/The-Cate-Tech/phosphor) (computer) | **Stories and characters**, as one Markdown format. Save a scene here (the three dots → Save as a file), load it in Phosphor's character box, and go on with a bigger model; or import Phosphor's `.md` under Characters. The personalities have the same instructions on both. `.gguf` models are the same files |
| [Phosphor Link](https://github.com/The-Cate-Tech/phosphor-link) (phone) | **Nothing, on purpose.** Link is a window onto the models on your computer; U is the models on the phone. They install side by side |
| Any app | **Text**, through Android's own Share, in both directions |
