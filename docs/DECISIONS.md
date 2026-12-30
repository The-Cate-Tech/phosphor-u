# Why Phosphor U is built the way it is

Each decision, what was chosen, and why. Phosphor's own decisions are in
[Phosphor's DECISIONS.md](https://github.com/The-Cate-Tech/phosphor/blob/main/docs/DECISIONS.md);
Phosphor Link's in [its DECISIONS.md](https://github.com/The-Cate-Tech/phosphor-link/blob/main/docs/DECISIONS.md).

## What the app is

**A second app, not a mode of Phosphor Link (0.18.3).** Link is a thin client: 25 MB,
no models, one job. Running models on the phone needs llama.cpp, LiteRT-LM and the voice:
340 MB, and a newer Kotlin than Link uses. Two apps keep Link small, mean nothing in
Phosphor U can break it, and let each person install only what they use. The name: U, as
in you, the phone in your hand.

**Offline first.** The phone has no computer to fall back on, so everything (the model,
the voice, the chats) works with no connection at all. The only connection the app ever
makes is a download the person taps.

## Engines

**Both engines, picked by the file (0.18.3).** llama.cpp runs any GGUF, the same files
as Phosphor on the computer, so a model someone already has works. LiteRT-LM is faster
on the GPU but runs only models Google converts. The person chooses a model; the file's
type chooses the engine. Both sit behind one interface (`ChatEngine`), so the screens
don't know which is running.

**One engine thread.** Neither llama.cpp nor LiteRT-LM is thread-safe, and a phone holds
one model at a time. Every engine call runs on one dedicated thread, so a load, a reply
and an unload can never overlap.

**llama.cpp built from source, at a pinned commit.** The NDK build lets ggml use ARM's
KleidiAI kernels for the phone's CPU, and the source is exactly what the GPL notice
points to. CMake fetches llama.cpp at a fixed commit (b13019); `LLAMA_SRC` points it at a
local checkout for offline builds.

**The model's own template, through llama.cpp's common library (0.18.3).** llama.h's
built-in template list knows formats, not switches: Qwen3's Off would have needed a
prompt hack. llama.cpp's common library renders the GGUF's own Jinja template with
`enable_thinking` and `reasoning_effort`, and parses the stream back into thought and
answer for every format it knows, gpt-oss's channels included. Template tags leaked into
answers until the reasoning format was set to DeepSeek's (which the parser uses for all
of them); the host test checks for that now.

**Earlier turns are reused.** The conversation the model has already read is kept
between turns, so a reply only reads the new message. On a phone CPU, re-reading a long
chat every turn would make the second reply slower than the first.

**Kotlin 2.2 and AGP 8.13 (0.18.3).** LiteRT-LM's library is built with Kotlin 2.2;
Kotlin 2.1 can't read its metadata, and Kotlin 2.2 with AGP 8.7 failed to build. So
Phosphor U moved to AGP 8.13.2 and Gradle 8.14.3. Phosphor Link stays where it is; being
separate projects is what made that possible.

**64-bit ARM only.** Every phone that can hold a useful model in memory is arm64. One ABI
keeps the APK from doubling.

## The TPU

**No TPU, said plainly (0.18.3).** The Tensor G5's TPU is reached through Google's
Tensor SDK, a sign-up beta, and the phone admits only apps on Google's allowlist (package
and signing key). A GPL app anyone can rebuild can't be on it. LiteRT-LM is Google's way
to the TPU when it opens, so Phosphor U uses LiteRT-LM already, for the GPU.

## Voice

**Voice inside the APK, as asked (0.18.3).** Kokoro and Whisper tiny.en made the APK
340 MB, but voice works offline from the first start, with nothing fetched later and
nothing to go wrong on a train.

**sherpa-onnx for all of it.** One runtime runs the listening model and Kokoro (speaking), on
the CPU, with no Google speech services: those send audio to Google, and GrapheneOS
phones often don't have them.

**Kokoro reads a sentence at a time.** It starts speaking when the first sentence of the
answer is done, instead of waiting for the whole answer.

**Hold to talk.** Holding the mic button makes it clear when the phone is listening, and
the recording ends when the finger lifts. No always-on listening.

**Moonshine Base instead of Whisper tiny.en (0.19.0).** Asked for: a small, open-source
listener, quick and accurate enough for a real-time conversation. Four were measured with
the runtime the phone uses (sherpa-onnx 1.13.8, int8, 2 threads), on 73 LibriSpeech clips:

| Model | Words wrong | Time per short sentence | Size |
|---|---|---|---|
| Whisper tiny.en | 11.1% | 203 ms | 99 MB |
| Whisper base.en | 10.4% | 358 ms | 154 MB |
| Moonshine Tiny | 10.1% | 121 ms | 120 MB |
| **Moonshine Base** | **7.5%** | **176 ms** | 274 MB |

(Times are from a computer's CPU; a phone is slower, in the same order.) Moonshine Base
makes a third fewer mistakes than what shipped and is still quicker. Whisper always reads
30 seconds of audio, however short the sentence; Moonshine reads only what was said,
which is what a back-and-forth is made of. Whisper's next size up was barely more
accurate for twice the time. Moonshine is MIT (Useful Sensors), like Whisper. The cost is
the APK: about 175 MB bigger. English only, as tiny.en was.

**Talk: hands-free, half-duplex (0.19.0).** Silero VAD (MIT, 0.6 MB) hears when speech
starts and stops; a 0.7-second pause ends your turn. The microphone is set aside while the
model answers and while Kokoro speaks, then reopened, so the phone never hears its own
voice and answers itself. Cutting in is a tap, not a word: talking over the phone would
need echo cancelling good enough to tell your voice from its own, and that varies by
phone. The call-style microphone source (echo cancelling and noise suppression, where
the phone has them) is used anyway, for a cleaner ear. Talk stops when you leave the chat
or the app, so the microphone is never open behind your back; folding or unfolding the
phone isn't leaving.

**The VAD on held recordings too (0.19.0).** Only the parts it hears as speech are
written down, so a held button with nothing said, or a breath, stays empty instead of
becoming a word or two.

**Two kinds of pause (0.20.0).** Silero VAD hands over a piece of speech when you pause,
which is the end of your turn, and also when a piece reaches 20 seconds, which isn't.
0.19.0 took both for the end. Now a piece that was cut for its length waits for the rest.
Tried first and dropped: cutting at every 0.4-second pause and counting the silence
ourselves. It split an ordinary sentence in the test recordings, because the VAD needs a
quarter of a second to be sure that speech has started again.

**The pause is a setting (0.20.0).** 0.7 seconds suits a quick exchange and cuts in on
someone who thinks between words. People differ, so it's 0.5 to 2.5 seconds, theirs to
pick.

**Talk holds the sound (0.20.0).** It asks Android for the audio, so music pauses, and it
ends when something else takes it: nobody wants a phone call transcribed. Leaving the app ends it too, after
one second: folding the phone takes the app off one display and puts it on the other, and
that looks like leaving for a moment.

**Code isn't read out (0.20.0).** A command read aloud symbol by symbol helps nobody; it's
on the screen.

## Conversations

**Trimmed in blocks (0.20.0).** A phone's context fills quickly, and the oldest messages
have to go. Dropping one each turn changes the start of what the model reads each turn, and
then nothing it already read can be reused: a minute of reading before every answer. So
when it's full it's cut to about half and left to grow. The cuts are worked out from the
chat itself, so they fall in the same places every time.

**The answer's room is capped at a third of the context (0.20.0).** A personality set to
4,000-token answers on a 4,096-token context left no room for the question's own
conversation. An answer that needs more says it ran out, and Continue goes on.

**Continue is a message you can see (0.20.0).** It sends "Go on from where you stopped."
Both engines understand that, and nothing is put in your chat without showing.

**A small Markdown (0.20.0).** Written for this app rather than taking a library: headings,
lists, bold, italics, code. Links aren't live and pictures aren't fetched, so an answer
can't make the phone connect to anything.

## Personalities

**The same instructions as on the computer (0.18.3).** Assistant, Creative, Teacher,
Terminal coach, Writer, Storyteller and Plain are Phosphor's personalities, so a
personality behaves the same on both. The spoken ones are told their reply may be read
aloud, so they write plain sentences without markdown.

**A personality carries its dials.** Temperature, answer length, how much to think and
which voice belong to who the model is: a storyteller wants a high temperature and no
thinking; a terminal coach the opposite. Built-in ones can't be edited; tapping one makes
your own copy, so an update can improve the built-ins without overwriting your changes.

**Each chat keeps its personality and thinking level.** Switching in one chat doesn't
change another.

## Characters

**Character mode beside personalities, not instead of them (0.19.0).** A personality is
how an assistant talks; a character is someone in a story. Both are kept, and each chat
is one or the other: the 🎭 chip switches. A character carries what Phosphor's character
box on the computer does: who they are, the scene, who you play, their first line, example
lines, plus a voice, temperature and reply length. Thinking is off by default in a scene:
a character answers in the moment.

**The first line goes in the instructions, not first in the chat (0.19.0).** It's shown as
the scene's first message, but many models' templates (Gemma's among them) refuse a
conversation that starts with the model speaking. So the model is told the story opened
with that line, and the chat it reads starts with you.

**Story memory, written by you (0.19.0).** On a phone, 4K of context is a few pages; a
long scene forgets its start. The story memory sits in the instructions, so it's never
dropped. It's yours to write rather than written by the model: a summary written by a
small model drifts, and the person telling the story knows what matters.

**Character cards import as they are (0.19.0).** Thousands of characters exist as cards
in one open format (a JSON file, or a PNG with the JSON in a text chunk; V1, V2, V3).
Reading those means anyone's characters work out of the box. Only the parts Phosphor U
uses are read (name, description, personality, scenario, first message, example lines);
nothing in a card can run, and nothing is fetched.

**One story format with Phosphor (0.20.0).** Phosphor on the computer keeps characters and
whole stories as Markdown with fixed headings. Phosphor U writes and reads the same, so a
story moves between a phone and a computer as a file, with no link between them: the app
stays local-only. Phosphor has a few more headings (what they want, what they never do,
the world); they're folded into "who they are" and "the scene" when a card comes in. The
test reads a story written by Phosphor's own code, and Phosphor's parser was run on one
written here.

**Original starter characters only.** The three that come with it were written for
Phosphor U; none is anyone else's.

## Models

**A model to start with, a tap away (0.18.5).** An app that opens on "no model loaded"
loses people. The first start offers one model as one button: Gemma 4 E2B Heretic,
Google's phone-sized Gemma 4 with its refusals removed by Heretic. It was asked for: a
small Heretic model, on LiteRT-LM if possible, otherwise a GGUF. No Heretic model exists
for LiteRT-LM (Google converts only its own releases), so it's a GGUF on llama.cpp. It's
Apache-2.0, and the app says plainly that answering more doesn't mean being more
accurate.

**Not inside the APK.** At 3.4 GB it would make the APK too big for GitHub's 2 GB file
limit, and everyone would download it on every update.

**Downloads are checked (0.18.5).** A model with a known SHA-256 is checked before it
becomes a model; a broken or swapped download is deleted, and the app says so. The
checksum is the one Hugging Face publishes for the file, recorded in `Catalog.kt`.

**Every one is pinned (0.20.0).** Each entry names the exact upload (a commit on Hugging
Face), not "the newest", with its SHA-256. A file that changes there later isn't what was
checked here, so it isn't what you get. A new version comes with an app update.

**Downloads only when tapped, and they resume.** Nothing is fetched in the background.
A download cut off by a lost signal picks up where it stopped, by itself since 0.20.0. It
doesn't run with the app closed: that takes Android's foreground service and permission to
notify, which is on the [roadmap](ROADMAP.md) rather than slipped in.

**Gated models open their page (0.18.3).** Gemma's own releases need a Hugging Face
account and an accepted licence. Phosphor U never signs in or keeps a token: it opens the
model's page in the browser, and the person imports the file after.

**Import any file.** Android's file picker, so no storage permission. The file is copied
into the app's private storage, where only the app can read it.

## Tools (0.21.0)

**Actions before anything cleverer.** Rewriting the text someone has just selected is what a
model this size is good at, and it's where people already are: in another app. No agent that
works the phone, and no web search: small models aren't reliable enough for the first, and
the second would end "nothing leaves the phone".

**A cut-off answer can't replace anything.** Replace works only when the model finished by
itself. A text too long to come back whole is refused before the model sees it, not trimmed.

**One state for the whole app.** The window over other apps is a second activity, and each
activity had its own ViewModel, so its own model: 3.4 GB twice. The state now belongs to the
app and goes when the last window closes; after the small window, two minutes later, so that
one text after another doesn't load the model each time.

**The instruction is said twice, before the text and after it.** Tried on Qwen3 1.7B and
Gemma 4 E2B: said once before, "Shorten" was ignored by the smaller model; said once after,
"Fix mistakes" left mistakes in.

**What small models get wrong is checked in code.** Sorting a brain dump, Qwen3 1.7B listed its
own instructions as tasks and said things twice, and Gemma 4 E2B lost the date of a recital. So
an item with hardly a word of what was said is dropped, a repeat is joined to its task, and
a sentence with a date that's nowhere in the result is put back as it was spoken. Your words
are never changed.

**A file is searched by words, not by a second model.** BM25 needs no download and can be
shown. Its weakness is other words for the same thing ("cat", on a page about "pets"), so
for a long file the chat model first suggests some; it costs a few seconds. An embedding
model would do better and is a possible next step. How much of the file was read is always
said, because "I didn't find it" means little when most of it wasn't looked at.

**PdfBox and not Android's own PDF reader.** Android's gives text only from version 15, and
the app runs on 12. PdfBox is Java, so a PDF made to break its reader can't corrupt memory, and
it can be tested on a computer. Only text is taken from a file; links and scripts are never
followed. It asks for a Bouncy Castle from 2022; the app builds with a current one.

**Sprites from a model, stick figures from code.** mini-pixel-art's medium model (4.35 million
numbers) draws good sprites; the large one, twice the size and time, looked the same side by side. Asked for a stick figure it
draws a lamp post. So a chat model says what's in a drawing, and code draws it: clean lines at any
size, an SVG to edit, and nothing to download. What you named and the model forgot is put back.

**The sprite model runs on the ONNX Runtime already inside for the voice,** opened by name, so the
app doesn't grow by a second one. It isn't in the APK because of where its training pictures
came from ([LICENSING.md](LICENSING.md)).

## Privacy and reliability

**Nothing leaves the phone.** Chats, personalities and settings are JSON in the app's
private storage. Android's backup is off for the app. No analytics, no crash reporting
service, no account, no Google Play services.

**A backup you make, not one that happens (0.20.0).** Android's backup stays off, which also
meant a lost phone lost everything. The backup is a zip of plain JSON, so it can be read
without this app. It isn't encrypted, and the screen says so: a password that's forgotten
loses the chats as surely as no backup. Restoring adds to what's there, keeps the newer of
two copies, and never uses a name inside the zip as a path.

**Shared text is a draft (0.20.0).** Any app can hand text to Phosphor U, so nothing is
asked of the model, saved or sent until you press Send.

**A crash stays on the phone (0.18.5).** The app keeps the last crash and shows it at the
next start with a Copy button, for a bug report if the person chooses to send one. It
came from a real bug: the app closed on Models, every time, because a downloaded file and
its line in the download list had the same key in one list. Compose stops the app on a
repeated key. The keys are namespaced now ("have:", "get:"), and the screenshot test
draws that screen with both kinds in it.

**Tested where there's no phone (0.18.3).** The engine is plain C++ behind a thin JNI
layer, so `host-test.sh` runs the same file on a computer against a real model: thought
and answer apart, no template tags in the answer, earlier turns reused, stop works. Since
0.20.0 it also gives it conversations that templates refuse, because that's how the app
closed on Gemma; and the ViewModel is run whole, with a stand-in for the model.

**No C++ exception reaches Java (0.20.0).** llama.cpp's chat templates are small programs
that may throw. One that isn't caught at the border ends the whole app, so the engine
catches them and gives a reason instead.

**Libraries come from Google's mirror of Maven Central first (0.20.0).** Maven Central
limits how much cloud machines may fetch, and a build of 0.20.0 failed on it. The mirror
holds the same files, and Central is still there when something isn't on it. A release
that can't be built because a server is busy isn't a release.

## Its own repository (0.18.6)

**Moved out of Phosphor's repository, with its whole history.** Until 0.18.5 the app was
`android-u/` inside Phosphor. It moved here because:

- **Its own releases.** A 340 MB APK no longer rides along with every Phosphor release,
  and an app fix no longer needs one.
- **Its own build.** The app needs the NDK, pinned parts and a newer Kotlin; none of that
  belongs in a Python project's builds.
- **Its own issues and history.**

The history came with it (`git subtree split`), so every commit since the first is still
here, with its message.

**The version continues from Phosphor's (0.18.6).** Android refuses an update whose
`versionCode` is lower than the installed one, and installed copies are 1805 (0.18.5).
Starting over at 0.1 would have broken every update. From here the app's version moves at
its own pace.

**The same package name and release key as before.** `org.catetech.phosphor.u`, signed
with the key Phosphor Link uses: installed copies update in place and keep their chats.

**`fetch-u-parts.sh` lives here now.** The large parts (sherpa-onnx, the voice models,
LiteRT-LM's notices) are fetched at build time, each checked against a SHA-256 written
in the script, instead of being committed: 300 MB of binaries would make every clone
slow, and a pinned checksum proves the build used exactly those files.

**The release is the tag.** `scripts/tag-release.sh` refuses to tag without a CHANGELOG
entry, with uncommitted changes, or when main isn't pushed, and the build refuses a tag
that doesn't match `versionName`.

**No key, no release.** Without the release key in the repository's secrets, a tag
fails loudly. An APK signed with a throwaway key installs once and can never be updated.

**Screenshots drawn from the code (0.18.6).** There's no KVM where the app is built, so
no emulator. Paparazzi draws the real Compose screens on the JVM with Android's own
layout library, from sample data in `Screenshots.kt`. `UViewModel` takes a preview state
and then opens nothing (its store is opened only when first used), so no model loads and
no file is touched. Photos from a real phone can sit beside them.

**Fixed-name downloads.** Each release carries `Phosphor-U.apk` as well as
`Phosphor-U-X.Y.Z.apk`, so `/releases/latest/download/Phosphor-U.apk` is always the
newest and can be shared as one link.
