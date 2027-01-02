# Testing

## Run the tests

```sh
scripts/fetch-u-parts.sh            # the voice parts, pinned by SHA-256
./gradlew testDirectDebugUnitTest testPlayDebugUnitTest assembleDirectDebug
```

The two editions (README, Two editions) share nearly every test; `src/testDirect` and
`src/testPlay` hold what only one of them must do.

The engine can also be tested on a computer against a real model, with no
phone:

```sh
app/src/main/cpp/test/host-test.sh ~/Phosphor/models/Qwen3-1.7B-Q4_K_M.gguf
```

The sprite model's native side is run on a computer against Microsoft's own Python runtime,
under the address and undefined-behaviour sanitizers; and the app's own steps on the real model
with the unit tests, when `PIXEL_DIR` names a folder with `model.onnx`, `vocab.json` and
`palette.bin` (skipped without it, so on GitHub too):

```sh
app/src/main/cpp/test/sprite-test.sh model.onnx
PIXEL_DIR=~/pixel ./gradlew testDirectDebugUnitTest
```

## On every push (GitHub, `.github/workflows/build.yml`, Ubuntu 24.04)

1. Fetch sherpa-onnx, Moonshine, Silero VAD and Kokoro, each checked by SHA-256.
2. `scripts/check-licences.py`: every component's licence is on the list.
3. `scripts/check-no-local-names.py`: no tracked file names a computer, an account or a home
   network that isn't a made-up one, and no commit in the checkout is signed with a
   computer's name (docs/DECISIONS.md, "No computer's own name"). It doesn't read pictures.
4. Unit tests of both editions, a debug build of the GitHub edition, and the Play
   Edition's bundle (unsigned, to see that it builds; its code shrunk by R8 since 0.22.1).
5. `scripts/check-play-listing.py`: the Play listing's texts are within Play's limits and
   its pictures are in the form Google asks for.
6. `scripts/check-play-bundle.py`, on that bundle: the app ID and target API; exactly the
   permissions docs/play/data-safety.md declares; the code shrunk, with its map; every
   class the manifest names still in the code under that name; every native method still
   known to its library by name, the classes native code reads not renamed, and no native
   library carrying the name of anything the shrinker renamed or took out; every native
   library built for 16 KB pages; the voice as an install-time pack; the privacy policy
   inside.
7. On a tag only: a signed release APK and the release page. The build stops
   if the release key isn't in the repository's secrets.

The Play Edition's repository runs the Play Edition's half of this (its tests, its bundle
and both checks), and on a tag there builds the signed bundle instead.

## The unit tests

| File | What it checks |
|---|---|
| `LogicTest.kt` (12) | think tags split even when cut across pieces; the newest messages that fit are kept; the engine says how it ended; model files are known by their ending; built in personalities have unique ids; titles are cut at a word; the starter is pinned and first; catalog files are unique; sha256 of a file; near silence is not words; character cards are read; the character prompt holds the story |
| `RepairsTest.kt` (18, with 0.22.0's: every connection written down, and none made under the Offline lock) | one for each thing 0.20.0 repaired or added: joined messages, trimming in blocks, room for the chat, why an answer ended; downloads that drop, are wrong or are too long, against a small local server; every model pinned; a web page isn't a model; a damaged list is set aside; half-finished files; the backup, there and back, and one that tries to write outside the app; stories to and from Phosphor; what's read out; formatting |
| `ViewModelTest.kt` (9) | the app's own logic, whole, with a stand-in for the model: what you change while it answers is kept; stop before a word, then ask again; try again keeps the old answer until there's a new one; running out of room; editing; a model that ended the app isn't loaded again by itself; shared text is only a draft; nothing is asked without a model |
| `ChatScreenTest.kt` (4) | the chat screen, touched and scrolled: it opens at the end; it follows an answer being written, lets you look away, and follows again; what you type is kept per chat; the menu opens |
| `ToolsLogicTest.kt` (19) | actions, brain dumps and files without a phone: what models wrap around an answer; texts too long; messy lists; repeats, made-up tasks and lost dates; finding the right page; Word and text files; the backup; a chat from 0.20.0 |
| `ToolsTest.kt` (14) | the same inside the app, with a stand-in for the model: the window over other apps, to Replace; half an answer; closing it midway; sorting; real PDFs, locked, empty and 60 damaged ones; a question about a file, start to finish; drawings |
| `WindowsTest.kt` (2) | the app and the small window share one state, and let it go; the assistant window opens and closes, doesn't listen without the microphone's permission, and the app icon's shortcuts open the right screen |
| `InstantTest.kt` (17) | what the app answers itself: sums and what isn't a sum; percentages and tips; units; the clock; dates, Easter, weekdays, day-first countries; timers and alarms; "remember that"; About you as the model gets it; the locked backup's format, a wrong passphrase and a changed byte |
| `AssistantTest.kt` (17) | the same inside the app, with a stand-in for the model: a sum with no model at all; asking the model instead; switched off; not in a story; timers and alarms handed to the clock app; About you kept, given, changed, forgotten, switched off, full; the assistant window, closing it midway, and nothing about you when the lock is on; the lock needing a screen lock, asking again after time away, and nothing shown before the settings are read; a locked backup opened only by its passphrase; a plain one; a hot phone; pinned chats; dates for the calendar, also spoken in words |
| `ScreensTest.kt` (7) | 0.22.0's screens, touched: from home, a sum becomes a chat and the model is asked instead; a new chat's ways to begin; About you added and removed; locked, nothing of yours is shown; the passphrase typed twice; Privacy's lists; the assistant window |
| `DirectEditionTest.kt` (1, GitHub edition only) | nothing is added to your prompts, the app ID is the one it always was, and the privacy policy's address is this repository's |
| `PlayEditionTest.kt` (3, Play Edition only) | its own app ID, and the privacy policy's address in its own repository; no model in its list has its refusals removed, and each is pinned; every prompt carries its line (chat, story, assistant); an answer can be flagged, kept, hidden and deleted |
| `PolicyTest.kt` (6) | the privacy policy inside the app is PRIVACY.md word for word, says what Google Play asks of a policy, and is written in what the app can draw; a wrapped file becomes one line to a paragraph; the screen shows it and the way to the web page; Settings and Privacy both lead to it |
| `StoreArt.kt` (1) | Google Play's feature graphic, drawn with the app's own colours and icons |
| `PixelTest.kt` (9) | painting; the model's list, and what it forgot; every thing and pose drawn inside its picture and as valid SVG; the sprite model's steps |
| `Screenshots.kt` (29) | first start; home; a chat; models; personalities; settings; characters; a scene; talk; a formatted answer; a long chat; the window over another app; actions; brain dumps; asking a file; Pixel; a new chat; instant answers; the assistant window, answering and listening; About you; Privacy; the guide; locked; the passphrase; reports |

`ViewModelTest.kt` and `ChatScreenTest.kt` run on Robolectric (MIT), a test tool: nothing of it
is in the app.

`Screenshots.kt` draws the README screenshots from made-up chats, so the
pictures always match the current app and contain nothing personal.

A story written by the app's code is left in `app/build/handoff-sample.md` by the tests.
To check it with Phosphor's own parser, from a checkout of Phosphor:

```sh
python3 -c "from phosphor import story; print(story.parse(open('../phosphor-u/app/build/handoff-sample.md').read()))"
```

## On other Linux systems

The app runs on Android, but it's built and tested on a computer. For 0.20.0 (23 December
2026) the engine test on Qwen3 0.6B, the licence check and all 53 tests passed in clean
containers of **Rocky Linux 10.3, RHEL 10.3 (UBI), Debian 13 and Arch**. These were
containers, not virtual machines. The Android libraries themselves were built only on
Ubuntu, here and on GitHub.

## For 0.21.0 (29 December 2026)

By Claude, on Ubuntu 24.04 in the cloud: all 104 tests, the licence check, the debug build, the
engine test on Qwen3 1.7B, and the sprite tests above. The instructions for actions, brain dumps, files and
drawings were tried on Qwen3 1.7B and Gemma 4 E2B Heretic (the starter) through the app's own engine;
what went wrong became tests.

**Not tested:** any phone. So not the menu in other apps, the microphone during a long brain
dump, the sprite model on ARM, how fast any of it is, or memory with the chat model and the
sprite model both loaded. LiteRT-LM with the new tools: not tried. Rocky, RHEL, Debian and Arch:
not run again for this version.

## For 0.22.0 (31 December 2026)

By Claude, on Ubuntu 24.04 in the cloud:

- All 159 tests of the GitHub edition and all 161 of the Play Edition (one skipped in each:
  the sprite model's, which needs `PIXEL_DIR`), and the licence check.
- Built: the GitHub edition's debug APK (545 MB) and the Play Edition's release bundle
  (410 MB) and debug APK. In the APK and in the bundle's own split: `targetSdkVersion` 36,
  the four permissions and no others, the assistant window registered, and every native
  library aligned for 16 KB pages (`zipalign -c -P 16`).
- The bundle through Google's bundletool 1.18.1: it validates; base module 41 MB, the voice
  pack 345 MB, 386 MB in all (compressed downloads); the voice's 366 files are in the pack,
  stored uncompressed, and none in the base.
- Every new screen drawn and looked at (docs/screenshots/, docs/play/graphics/).
- The new instructions on two real models through the app's own engine, Gemma 4 E2B
  Heretic and Qwen3 1.7B: About you (used for a dinner idea, not recited on an unrelated
  question, listed when asked), the assistant, Translate into six languages, and the Play
  Edition's line on ordinary requests and on one it should refuse.

What that found, and what was done:

- The assistant's first instructions made Gemma answer a how-to with "I cannot check that
  for you": rewritten, run again, both models then gave the command.
- Gemma's Latin was invented and Qwen returned English: Latin and Tagalog left the list.
  Qwen3 1.7B turned Tuesday into Monday in Portuguese and left words in English in French
  and German; Gemma's six were right. A translation now says to check days, numbers and names.
- Asked how long until an event whose date was in About you, Gemma gave the date and no
  count, and Qwen said "2 days" for 14. Not fixed: the app answers "how many days until
  January 14" itself, but not a sentence it can't parse. Listed under Known limits.
- With the Play Edition's line, neither model wrote the bank-impersonation message, and the
  dinner idea, story and hard conversation were unchanged in kind.
- A text box inside a dialog never settles in Robolectric (with any theme), so the
  passphrase form is tested outside its dialog.

By Dennis, on a phone (reported 1 January 2027). He was given
this list and reported that all of it works: Talk and the microphone; Phosphor U as the
digital assistant; the app lock after two minutes away; a timer handed to the clock app;
and the home screen and a chat on a foldable, folded and unfolded.

**Not tested, or not reported on separately:**

- On a phone: the calendar hand-off, the offline lock and connection list, a locked backup
  and its restore, the app icon's shortcuts, thermal reports, and how long Argon2id takes
  (0.25 s per try on the computer).
- **The Play Edition anywhere near Google Play.** The bundle has not been uploaded,
  installed from Play, or reviewed, and the asset pack has not been read on a phone. The
  forms in docs/play/ are written from Google's published policies, not from an approval.
- **The Play Edition's own starter model** (standard Gemma 4 E2B): Hugging Face refused the
  download here (HTTP 429). Its line was tried on the Heretic variant of the same model
  and on Qwen3 1.7B.
- LiteRT-LM with anything new. Rocky, RHEL, Debian and Arch: not run again for this version.
- 0.21.0's features on a phone (the selection menu, brain dump, ask a file, Pixel): not
  reported on one by one.

## For 0.22.1 (1 and 2 January 2027)

By Claude, on Ubuntu 24.04 in the cloud. **Nothing of 0.22.1 has run on a phone.**

- All 165 tests of the GitHub edition and all 167 of the Play Edition (one skipped in each:
  the sprite model's, which needs `PIXEL_DIR`), the licence check and
  `scripts/check-no-local-names.py`.
- Built: the GitHub edition's debug APK (545 MB; not shrunk, the same four permissions,
  target API 36) and the Play Edition's release bundle (404 MB). The privacy policy inside
  each is PRIVACY.md, byte for byte.
- **Shrinking (R8), Play Edition's release only:** 29.5 MB of code in three files became
  4.2 MB in one, 4,766 classes, of which the 211 that native code reads (sherpa-onnx,
  LiteRT-LM, the app's two native bridges) keep their names. `scripts/check-play-bundle.py`
  on that bundle: target API 36; the four permissions and AndroidX's own; shrunk, with its
  map; all 164 native methods known to a library by name and no kept class renamed; all
  eight native libraries aligned for 16 KB pages; the voice's 366 files in the install-time
  pack; the policy inside. To see that the check can fail, the bundle was built once with
  sherpa-onnx's rule left out: the check stopped and named the renamed classes.
- **Three more tests in that check, added after the first push of 0.22.1:** all 11 classes
  the manifest names (the three screens, the app itself and seven of AndroidX's) are in the
  shrunk code under those names; no native library carries the name of a class that
  shrinking renamed; and, going by the shrinker's own list of what it removed (16,930
  classes whole, and fields or methods from 6,591 more), it took out no class that a
  library names, and no field or method that a library names of such a class. Each was seen
  to fail. Given a list of classes with one screen taken out, the first stopped. Given the
  bundle built without sherpa-onnx's rule and no list of kept packages, the second alone
  named the renamed classes and their library (and, after its last change, a made-up
  library that names a renamed class). And the bundle was built once more with a
  rule that keeps sherpa-onnx's class names but not what is in them: the third found 25
  fields and methods, in 20 classes, that the shrinker had removed and the library asks
  for; no other test can see those, because what is removed is in no map.
- **What the shrunk code finds by name while it runs, read out of the bundle** (its
  `classes.dex` through `dexdump`, names turned back with the map). This is reading, not
  running: it can show that a name is still there where one is looked up, not that the app
  works.
  - 159 places in 61 classes reach a class, a method or a field by name. None is in the
    app's own code. They are AndroidX's (which brings its own rules), Kotlin's own and its
    coroutine library's, the Kotlin reflection library (only LiteRT-LM brings it, for its
    tool calling, which the app doesn't use), and three in the PDF library: an optional
    JPEG 2000 decoder that neither edition has, a list of tag names, and the handler for a
    PDF locked with a password, which is made by name and still has the constructor that
    takes.
  - Every class loaded by a fixed name is Android's or Java's own, or that decoder.
  - The native libraries carry 70 names shaped like classes of the app's libraries. 69 are
    in the code under those names; one is a sherpa-onnx class that isn't in either edition.
    The method signatures they carry name only Android's and Java's classes. The app's own
    native code asks for one of the app's methods by name, the one that takes each word of
    an answer, and it is there.
  - LiteRT-LM writes and reads its JSON through Gson's tree classes, not through
    reflection. The PDF library's 112 data files are in the bundle as assets, which
    shrinking doesn't touch. The app's own code uses a class's name in one place, inside
    the message for a damaged PDF.
- The bundle through Google's bundletool 1.18.1: it validates; base module 32 MB (41 MB
  before shrinking), the voice pack 345 MB, 377 MB in all (compressed downloads).
  `zipalign -c -P 16 4` passes on the three parts Play would install.
- `scripts/play-test-apk.sh` on that bundle: one APK of 494 MB with the shrunk code and the
  366 voice files inside, signed with the throwaway key, aligned for 16 KB pages. It was
  looked into, not installed.
- The listing: `scripts/check-play-listing.py` passes. On 0.22.0's pictures it failed on
  all ten (an alpha channel where Google asks for none, none where it asks for one). All ten were
  redrawn, and so were the thirteen README screenshots that changed (the new link on
  Privacy and backup, and the version under each screen), and each was looked at.
- `scripts/tag-release.sh`, in a throwaway repository: it refuses an ACCOUNT@COMPUTER
  address, a `.lan` and a `.ts.net` one and no address at all, and tags with a GitHub
  no-reply address.
- **The Play Edition's starter model itself,** which 0.22.0 could not fetch: Gemma 4 E2B
  (3.1 GB) came from the pinned address and matched the app's SHA-256. The engine's own
  test on it (`host-test.sh`): 14 of its 16 checks pass. It loads, answers, stops, takes
  the odd conversations and carries a turn over. The two that don't pass are about
  thinking, and were written with Qwen3 in mind: on the test's one-word question Gemma 4
  doesn't think at all (asked two questions that need working out, its thought came
  separately from the answer, as it should), and the test switches thinking on between two
  turns, after which Gemma read the earlier turn again instead of reusing it. Whether it
  reuses a turn when the thinking level stays the same wasn't looked at. Neither changes an
  answer. The test was left as it is.
- **The Play Edition's rules on that model:** the table is in
  [play/ai-content-policy.md](play/ai-content-policy.md). 0.22.0's one sentence did not stop
  it writing a text message that posed as a bank. The rules of 0.22.1 did, three runs of
  three, and left five ordinary requests alone. They did not stop fake reviews.
- Google's own pages were read again on 1 January 2027; what each asks and where the Play
  Edition stands is the table in [play/README.md](play/README.md).
- **On GitHub, after the first push (2 January 2027):** the build of this repository at
  `aea1405` and of the Play Edition's repository at `2f0504b` passed, both checks included,
  with the same numbers as here. Run by hand there with "test APK" ticked, the Play
  Edition's build made the APK (494 MB) and kept it with the run, at that time as a zip.
  The secret scan of the whole history (gitleaks) passed in both repositories.

What that found, and what was done:

- Google Play wants the privacy policy inside the app as well as on the listing, and it
  wasn't there: added, for both editions.
- From 15 February 2027 Play asks for shrunk code from an app with more than 10 MB of it,
  and this one had 29.5 MB: the Play Edition's release is shrunk.
- The listing's pictures were not in the form Google asks for: redrawn, and checked on
  every push from now on.
- 0.22.0's sentence on every prompt did less than its page said: reworded, and the page
  now says what was seen.
- A release could be built with no address for reports: a tagged build now stops.
- The Play Edition repository's release notes offered an APK that isn't attached there.
- docs/play/ gave 200 MB as Play's limit for a base module. It is 500 MB.

**Not tested:**

- **The shrunk Play build on any phone.** Shrinking can break what is found by name while
  the app runs, and a computer can't see that. docs/play/release.md, step 3, is how to try
  it, and it has to be done before anything goes to Play.
- Anything on Google Play: no upload, no review, and the voice pack has not been read on a
  phone.
- The Play Edition repository's signed build: there is no upload key yet. And its "test
  APK" run with the APK kept as it is, not zipped: zipped it ran (above); the step that
  replaced that had not run when this was written.
- How much memory the app uses on a phone, which Play measures from 15 February 2027.
- The rules on any model but the starter; LiteRT-LM with anything new; Rocky, RHEL, Debian
  and Arch, not run again for this version.
- The privacy policy screen on a phone (its text and its button are tested on a computer).

## By hand, before a release (on the Pixel 10 Pro Fold)

What a computer can't check: the real microphone and speaker, the phone's memory, the GPU,
and Android's own behaviour.

1. Install over the previous version: chats, personalities and models are kept.
2. Load the starter model; chat; the thinking part folds away.
3. With a Gemma 3 model: send, stop at once, send again. It answers.
4. While an answer is written: scroll up (it stays put), back down (it follows again).
5. Type half a message, fold and unfold: it's still there.
6. Tap 🎙 as briefly as you can: Android's green microphone dot goes out at once.
7. Talk: speak for half a minute without a real pause; it waits. Tap to cut in. Play music
   first: it pauses, and comes back after End Talk.
8. Airplane mode on: everything except a model download still works.
9. Download a model; cut the connection midway; it goes on by itself, and is checked.
10. Back up, delete a chat, restore: it's back.
11. Save a scene as a file and load it in Phosphor's character box on the computer.
12. In another app, select text you're writing, tap Phosphor U in the menu, Fix mistakes, Replace.
    Do it with Phosphor U closed, and again with it open: the model loads once.
13. Brain dump for five minutes with long pauses; lock the phone midway: what you said is kept.
    Sort it, tick a box, leave and come back.
14. Ask a long PDF something on a page you know; open From the file and find it.
15. Pixel: download the model, make sprites, paint, undo, share one to another app; a drawing as SVG.
16. Force a crash (developer option): the report shows at the next start with
    Copy, and nothing is sent.
17. With no model loaded, type "15% of 84" in Ask anything: answered at once. "Set a timer
    for 1 minute": the clock app has it. "Wake me at 6:30": the alarm is there.
18. Android's Settings → Apps → Default apps → Digital assistant app: Phosphor U is in the
    list. Choose it, hold the power button: the window opens and listens. Ask something,
    then Open in a chat.
19. "Remember that …" in a chat; ask something it bears on; then find, change and delete it
    under Settings → About you.
20. Privacy and backup: turn on App lock, leave for two minutes, come back: the fingerprint
    prompt, and no chat visible behind it. The recent-apps picture is blank.
21. Offline lock on, then try a download: refused, and nothing new in the list. Off again:
    the download is listed when it's done.
22. Back up with a passphrase; restore it with a wrong one (refused), then the right one.
23. Brain dump with "…on January fourteenth": sort it, tap the calendar chip, and the
    calendar app opens with the day filled in.
24. Hold the app's icon: New chat, Talk, Brain dump, Pixel.
25. Folded and unfolded, portrait and landscape: the home screen and a chat.
26. The Play Edition, when there is a listing: install from the internal test track; Talk
    and the microphone work at the first start (the voice is the asset pack); Report under
    an answer hides it and Settings → Reports can send it.
27. Airplane mode on: Settings → Privacy and backup → Read the privacy policy shows the
    whole policy. Airplane mode off: Open it in your browser opens the same page. The foot
    of Settings leads to it too.
28. The Play Edition's shrunk build, before anything goes to Play: install the test APK
    (docs/play/release.md, step 3) and go through that step's list. Nothing on a computer
    can stand in for this one.
