# Roadmap

## Waiting on Google

- **The TPU.** The Tensor chip's TPU is reached through Google's Tensor SDK, a
  sign-up beta that only admits apps on Google's list by package name and
  signing key. A GPL app anyone can build can't be on that list. When Google
  opens it, LiteRT-LM is the way in, and Phosphor U already runs LiteRT-LM on
  the GPU.

## Next, when asked for

- **Text from photos** (receipts, signs, scanned PDFs). Needs a second model.
- **Better file search**, with a small embedding model.
- **Pictures as character portraits.**
- **Downloads with the app closed.** Needs Android's foreground service and permission to
  show a notification: two more permissions, so it's a decision and not a detail.
- **Speech in other languages.** Moonshine Base is English only.
- **A lock on the app** (fingerprint or face), and an encrypted backup.

## Not planned

- RPM, Flatpak or AppImage packages. Phosphor U is an Android app; on Linux the app that
  runs models on the computer is [Phosphor](https://github.com/The-Cate-Tech/phosphor).

- Google Play services, an account, analytics or crash reporting. Phosphor U
  stays usable on GrapheneOS with nothing leaving the phone.
- Signing in to Hugging Face for gated models. Their pages open in the browser instead.
