# Changelog

Phosphor U's own changes. Until 0.18.5 the app was released with Phosphor, from
Phosphor's repository; those entries are the app's parts of Phosphor's changelog.

## 0.19.0 (2026-12-12): Talk, characters, and a better ear

- **Character mode.** 🎭 Characters on the main screen: someone for the model to play, in
  a story with you, the same pieces as Phosphor's character box on the computer. Who they
  are and how they talk, the scene, who you play, their first line, a few example lines,
  and their own voice and temperature. Tap one and Start a scene. Three original ones come
  with it (a salvage captain in deep space, a monk with a locked-room mystery in 1211, a
  detective in 1947 Los Angeles); copy and change them, or make your own.
- **Story memory**, per scene: what the character should always keep to (names, what
  happened, promises). A phone's context is small and early messages fall out of it;
  the story memory never does. In the chat, tap the 🎭 chip.
- **Character cards from other apps import as they are**: the usual `.json`, or the
  `.png` with the card inside (V1, V2 and V3). They're copied into the app and stay on the
  phone. `{{char}}` and `{{user}}` are filled in.
- **Characters talk, too**: Talk works in a scene, in the character's own voice, and a
  character being read aloud is asked to leave out stage directions.
- Settings moved to ⚙ at the top of the main screen, to make room.
- **Talk keeps the screen on** while it lasts. The screen timing out used to end it.
- In a scene, **＋ starts a new scene with the same character**.
- Holding the mic and saying nothing it could catch now says so, instead of doing nothing.
- **Fixed before release** (found in a full review): ending Talk in its first second, while
  the voice loads, left the microphone listening; the reading speed you set was only
  used after changing it again; card import would have crashed on Android 12 (it used
  something Android 13 has); a card's first line showed `{{user}}`; with a LiteRT-LM
  model, a scene re-read the whole story on every turn.

- **Talk: a conversation by voice, hands-free.** Tap 🗣 Talk in a chat and just talk.
  When you pause, what you said is sent; the answer is read out loud as it's written;
  then the phone listens again. Tap the circle to cut in while it thinks or speaks; End
  Talk goes back to typing. The microphone is set aside while the model answers and
  while the phone speaks, so it never hears itself. Talk ends when you leave the chat or
  the app (folding or unfolding the phone doesn't count). All on the phone, like before.
- **Moonshine Base listens now, instead of Whisper tiny.en.** On the same LibriSpeech
  clips it got 7.5% of words wrong where Whisper tiny.en got 11.1%, and it wrote a short
  sentence down quicker (176 ms against 203 ms on a computer's CPU). Whisper base.en was
  barely better than tiny (10.4%) at twice the time. Moonshine is MIT, by Useful Sensors.
  It makes the APK about 175 MB bigger (about 530 MB).
- **Silero VAD hears where speech starts and stops** (MIT). Talk uses it to know when
  you've finished; holding the mic uses it too, so silence and breaths never turn into
  words.
- **Fixed: opening another chat while an answer was written** dropped it from the screen
  and let the next answer start under it. The answer now keeps going and lands in its own
  chat; the other chat says it's answering elsewhere.
- **Fixed: emoji you typed reached the model as broken characters.** Android hands text
  to native code in Java's own variant of UTF-8; it's converted properly now.
- **Fixed: a download cut off without an error could become a broken model.** The size
  is checked; a short one stays a part-download and resumes on the next tap.
- **Fixed: a long chat in code or another language** could stop with "longer than the
  model's context" when it would have fitted holding less of the conversation. It tries
  once more with less before saying so.
- **Fixed: deleting the loaded model** could delete the file before the model was
  unloaded, and left it showing as loaded. Unload, then delete; never mid-answer.
- **Fixed: stopping an answer while it was read out loud** could crash the voice (two
  threads changing the same text). A model that failed to load no longer leaves its
  memory behind. Refusing the microphone now says why the app needs it.

## 0.18.6 (2026-12-06): its own repository

- **Phosphor U has its own repository**, moved from Phosphor's `android-u/` with its
  whole history. Releases are published here now:
  [Phosphor-U.apk](https://github.com/The-Cate-Tech/phosphor-u/releases/latest/download/Phosphor-U.apk)
  is always the newest. Same package and signing key, so it updates over 0.18.5 and keeps
  your chats and models. Why: [docs/DECISIONS.md](https://github.com/The-Cate-Tech/phosphor-u/blob/main/docs/DECISIONS.md#its-own-repository-0186).
- **Screenshots in the README**, drawn from the real screens with sample data
  (Paparazzi, no phone or emulator); `scripts/screenshots.sh` redraws them.
- **Its own build and release**: every push fetches the pinned parts and runs the tests,
  the licence check and a debug build; `scripts/tag-release.sh` tags a release, and
  GitHub builds, signs and publishes it with `SHA256SUMS`, its notes taken from this file.
- Downloads identify themselves as `PhosphorU/0.18` with this repository's address, and
  the app's notices point here for its source.

## 0.18.5 (2026-12-05): the Models crash fixed; a model to start with

- **Phosphor U closed when you opened Models**, every time, once a model was downloaded:
  the downloaded file and its entry in the download list used the same key in one list,
  and Compose stops the app on a repeated key. They're kept apart now.
- **A crash report** is kept on the phone and shown at the next start, with Copy.
- **A model to start with.** The first start offers Gemma 4 E2B Heretic (Google's
  phone-sized Gemma 4 with its refusals removed, Apache-2.0, 3.4 GB) as one tap; it loads
  itself when the download is done. Too big to ship inside the APK, and no Heretic model
  exists for LiteRT, so it's a GGUF on llama.cpp.
- **Downloads are checked.** A model with a known SHA-256 is checked before it becomes a
  model; a broken or swapped download is deleted and said so.

## 0.18.3 (2026-12-05): Phosphor U

The first release: models on your phone itself, offline.

- **Two engines.** llama.cpp (b13019, built from source with the NDK, ARM's KleidiAI
  kernels) runs any GGUF on the CPU. Google's LiteRT-LM runs `.litertlm` models (Gemma
  and the others Google converts) on the GPU, falling back to the CPU. The Tensor TPU
  isn't usable: Google's Tensor SDK is a sign-up beta that only lets in apps on its
  allowlist.
- **The model's own chat template** (Jinja, through llama.cpp's common library) builds
  the prompt, with its thinking switch: Qwen3's Off really is off, and gpt-oss's Low,
  Medium and High reach it as `reasoning_effort`. The thought streams apart from the
  answer, and the conversation the model already read is kept between turns, so only the
  new message is read.
- **Personalities**: Assistant, Creative, Teacher, Terminal coach, Writer, Storyteller
  and Plain, the same instructions as Phosphor on the computer, and your own (name,
  instructions, temperature, length, thinking, voice). Each chat keeps its own.
- **Voice, built in**: Whisper tiny.en listens (hold the mic), Kokoro reads answers out
  loud a sentence at a time as they stream (11 voices). Both through sherpa-onnx, in the
  APK, so voice works offline from the first start.
- **Models**: import a `.gguf` or `.litertlm` from the phone, or download one of a short
  list from Hugging Face, only when you tap Download (a cut-off download resumes). Gated
  ones (Gemma's licence) open their page instead: Phosphor U never signs in for you.
- Its own icon: the CRT with a **U**.
- **It carries its licences**: the GPL text, where its source is, and every licence and
  notice its parts ask for, on a Licences screen (Settings → Licences and source).
- The engine is tested on a computer against a real model
  (`app/src/main/cpp/test/host-test.sh`): thought and answer apart, no template tags in
  the answer, earlier turns reused, stop works.
