# Changelog

Phosphor U's own changes. Until 0.18.5 the app was released with Phosphor, from
Phosphor's repository; those entries are the app's parts of Phosphor's changelog.

## 0.22.1 (2027-01-02): what Google Play asks for

Nothing changes in how the app answers. This version makes the Play Edition ready for
Google's forms and checks, and adds one thing to both editions: the privacy policy, inside
the app. Not on Play yet.

**New**

- **The privacy policy, in the app.** Settings → Privacy and backup → **Read the privacy
  policy**, and at the foot of Settings. It is [PRIVACY.md](PRIVACY.md) word for word,
  readable with no connection, with a button to the same page on the web. Google Play asks
  every app for its policy in the app as well as on the listing.

**Play Edition**

- **Its release is shrunk by R8:** 29.5 MB of code becomes 4.2 MB, and the part of the
  download that isn't the voice goes from 41 MB to 32 MB. From 15 February 2027 Google Play
  asks this of apps with more than 10 MB of code. The APK from GitHub is not shrunk, and
  is the same as before. **The shrunk build has not run on a phone yet.**
- **The listing's pictures are in the form Google asks for:** screenshots and the feature
  graphic without an alpha channel, the icon with one. The pictures of 0.22.0 were the
  other way round. Each now has alt text.
- **A release can't be built without the address reports go to,** so Report can't ship
  pointing nowhere. The release also carries the map of its shortened names, for reading a
  crash note.
- **Two checks run on every push:** `scripts/check-play-listing.py` (the listing's texts and
  pictures against Play's limits) and `scripts/check-play-bundle.py` (the bundle: the
  permissions it asks for, its code, that what Android and native code find by name is
  still there under that name after shrinking, 16 KB pages, the voice pack).
- **A test APK:** `scripts/play-test-apk.sh`, or "test APK" when the Play Edition
  repository's build is run by hand, makes one APK from the bundle to try on a phone before
  anything goes to Play. GitHub keeps it as the APK itself, so a phone can install it from
  the download.
- **`docs/play/` brought up to Google's pages as they read on 1 January 2027:** the size
  limits (a base module may be 500 MB now), the code and memory requirements of 15 February
  2027, what each kind of developer account shows the public, what a privacy policy must
  say, developer verification, and a table of where the Play Edition stands on each rule.

**Fixed**

- The Play Edition repository's release notes offered an APK that isn't attached there.
  They now say what the bundle is for.
- CONTRIBUTING.md and the Play Edition's README said the AI policy was still to come. It
  is in the repository.
- "Google libraries inside: none" in two tables now says "Google Play libraries": LiteRT-LM,
  the second engine, is Google's, in both editions.

## 0.22.0 (2026-12-31): the whole app at a glance, an assistant, and two editions

**New**

- **A new home screen.** Six tools (Talk, Brain dump, Ask a file, Pixel, Characters,
  Actions), your chats by day with the ones you pin on top, search, and an **Ask anything**
  box that starts a chat with what you type. A new chat offers ways to begin.
- **Instant answers.** Sums, percentages, tips, units, dates, timers and alarms are worked
  out by the app's own code: exactly, at once, with no model loaded. Each one says so, with
  **Ask the model instead** beside it. Switch it off in Settings if you'd rather.
- **The phone's assistant.** Choose Phosphor U as Android's digital assistant app, and a
  small window answers over whatever you're doing, by voice or typing. It reads nothing
  from the screen.
- **About you.** "Remember that I'm vegetarian", or Settings → About you. Your own words,
  given to the model with today's date; yours to read, change and delete.
- **App lock** (fingerprint, face or the phone's PIN), **Offline lock** (refuses every
  connection), and **a list of every connection the app has made.**
- **Backups you can lock** with a passphrase (AES-256-GCM, Argon2id). Plain backups, and
  backups from 0.20.0 and 0.21.0, still restore.
- **Translate** and **Listen** on text selected in any app; **Listen** under every answer.
- **A date in a brain dump can go to your calendar** with one tap, also when it was spoken
  in words ("January fourteenth").
- **Pin chats.** Hold the app's icon for New chat, Talk, Brain dump and Pixel.
- **What Phosphor U can do:** a short guide in the app (the ? on the home screen), each
  part with something to try.
- When Android says the phone is too hot, the answer is stopped instead of crawling.
- **Phosphor U Play Edition:** the same app built for Google Play, with its own app ID, the
  voice as an install-time asset pack, a standard starter model, a line on every prompt
  and Report on every answer. Everything Play asks for is in `docs/play/`. Not on Play yet.

**Changed**

- The app's own line icons in place of emoji, and the Inter typeface, so it looks the same
  on every phone. Small print is set tighter.
- Send no longer waits for a model: what the app can answer itself it answers, and
  anything else says what's missing.
- Settings opens with Models, Personalities, About you, Privacy and backup, and the guide.
  Backup and restore moved to Privacy and backup.
- Targets Android 16 (API 36).

**Known limits:** a small model still gets date arithmetic wrong when asked in a sentence
the app can't work out itself ("how long until my sister's birthday?"), and Qwen3 1.7B was seen to
mistranslate a weekday; the translation window says to check. Talk,
the assistant, the app lock and timers were tried on a real phone; the calendar hand-off,
locked backups and the Play Edition's asset pack **have not been**: see docs/TESTING.md.

## 0.21.0 (2026-12-29): useful in every app

**New**

- **Phosphor U in the menu over selected text, in any app.** Fix mistakes, Rewrite, Shorten,
  Work email, Reply, Explain, To-do list, or your own words; Replace puts the answer in the
  text's place. Make your own under ✎ Actions. No new permission.
- **Brain dump.** Talk as long as you like, pauses and all; it's kept as you speak. The
  model sorts it into to-dos, dates and notes, and your own words stay beside it.
- **Ask a file.** PDF, Word and text files, with the passages it was given under each answer.
- **Phosphor Pixel.** 16×16 sprites from a few words (an 18 MB model you download when you want
  it) with a small paint box; stick figures and step diagrams drawn by the app itself; PNG
  and SVG.
- The backup holds these too. Backups from 0.20.0 still restore.

**Fixed**

- **Sharing to Phosphor U from another app could load the model a second time,** because
  Android may open a second window for it. Both windows share one now.

**Known limits:** files that are scans have no text to read; the sprite model knows only the
words it was taught, in English; small models make mistakes, so check what matters. Not yet
tried on a real phone: see docs/TESTING.md.

## 0.20.0 (2026-12-23): a full repair pass, and your chats are yours to keep

A review of every line, with each bug proved before it was fixed. Every fix that a
computer can check has a test now (`RepairsTest.kt`, `ViewModelTest.kt`, `host_test.cpp`).

**Fixed: things that closed the app**

- **Stopping an answer before its first word, then sending again, closed the app** with
  Gemma 3 and other models whose template wants turns to alternate, and that chat closed
  it every time after. The two messages are joined now; and when a template refuses a
  conversation for any other reason, the app says why.
- **A model too big for the phone could close the app at every start,** because it loaded
  itself again each time. Now it isn't loaded again by itself, and you're told. The Models
  screen marks models that are big for the phone's memory.
- **A full phone closed the app** when it couldn't save a chat. It says so instead.
- **Speaking or sending while a model was being changed** could reach a model that was
  gone.
- **Phones with 16 KB memory pages** couldn't load the llama.cpp engine.

**Fixed: the microphone**

- **A quick tap on 🎙 could leave the microphone open** for up to a minute: letting go
  came before recording had started, and was forgotten. It also closes now if the chat
  is left, or the app goes to the background, while you hold it.
- **Talk cut long speech off at 20 seconds** and answered half a sentence. It waits for
  your pause now. In a test with 43 seconds of speech, 0.19.0 made three turns of it; now
  it's one.
- **A phone call ends Talk,** and music pauses while it lasts.

**Fixed: things that lost your work**

- **Story memory, the personality or the thinking level changed while an answer was being
  written** was put back as it was when the answer finished.
- **Folding or unfolding the phone cleared what you were typing,** in a chat and in the
  character and personality editors. So did looking at another screen. A stray tap beside
  an editor no longer closes it.
- **A damaged characters or personalities file** was replaced by an empty one at the next
  save. It's set aside now, and files are safely on the storage before they replace the
  old ones.

**Fixed: things that got in the way**

- **You couldn't scroll while an answer was written:** each word pulled the chat back, to
  the top of the answer rather than its end. It follows the end now, and stops following
  when you scroll away.
- **A long chat got slow:** once it filled the context, the model read all of it again
  before every answer. It's trimmed in blocks now, so most answers read only what's new.
- **A personality with a long "longest answer" forgot the whole conversation.**
- **An answer that ran out of room just stopped.** It says so now, with **Continue**.
- **The 🔊 button didn't work in the middle of an answer.**
- **Downloads go on by themselves** after the connection drops or Android pauses the app.
  A half-finished one shows how much is there, to resume or discard; before, it took up
  gigabytes out of sight. The free space is checked first.
- **Every model in the list is pinned** to an exact upload and its SHA-256; only the
  starter was. An import is checked to be a model and not a saved web page.
- Chats are read and written off the screen's thread, and a long answer is redrawn 20
  times a second, not at every word.
- LiteRT-LM keeps to the personality's longest answer.
- Deleting a model asks first.

**New**

- **Try again**, **Edit** (your last message), **Copy** and **Continue** in a chat.
- **Answers are formatted:** bold, italics, lists, headings, and code in its own box that
  scrolls sideways. Code isn't read out loud any more, nor are emoji and markdown marks.
- **Rename a chat, and search them all** (the box appears once there are more than seven).
- **Save or share a chat** as Markdown. **A story is saved in the same format as Phosphor
  on the computer:** load the file in its character box and carry on there, or import one
  of Phosphor's stories here.
- **Back up and restore** (Settings): your chats, personalities and characters in one zip.
- **Share text to Phosphor U** from any app. It opens as a draft; nothing is asked until
  you send it.
- **How long a pause ends your turn in Talk** is yours to set (Settings).
- **An engine failure or running out of memory** is explained at the next start, like
  other crashes. Still only on the phone.
- The app's name, version and author along the bottom edge.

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
