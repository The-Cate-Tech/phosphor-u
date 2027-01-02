# What Phosphor U does

Every feature, and which phones run which models. Back to the [README](../README.md).

## What it does

**New in 0.22.0** is marked ●. What each thing is and how to try it is also in the app:
the **?** on the home screen.

### Ask

- **Chats with a model on the phone.** The answer streams in; a model that thinks shows
  its thinking folded away ("Thought, 214 words"), apart from the answer. Try again, edit
  your last message, copy an answer, have it read out, or have one that ran out of room go
  on. Answers are formatted, with code in its own box.
- ● **Instant answers.** Sums, percentages, tips, units, dates ("how many days until
  Easter", "what day is July 4 2031"), timers and alarms are worked out by the app's own
  code: exactly, at once, with no model loaded. Each says *Worked out by the app, not a
  model*, with **Ask the model instead** beside it. Timers and alarms are set in your
  clock app. A small model gets arithmetic and dates wrong; code doesn't.
- ● **The phone's assistant.** Choose Phosphor U under Android's Settings → Apps → Default
  apps → Digital assistant app, and holding the power or home button opens a small window
  over whatever you're doing. It listens, or you type; it answers out loud when you spoke.
  It's given nothing from the screen behind it.
- **Talk, hands-free.** Tap Talk and have a conversation: you speak, pause, and the answer
  is read back as it's written; then it listens again. Tap the ring to cut in. The
  microphone is off while it answers and speaks, and Talk ends when you leave the chat or
  a phone call comes in.
- ● **About you.** Tell it something once ("remember that I'm vegetarian", or Settings →
  About you) and it's given to the model, with today's date, in every chat. It's a list
  in your own words that you can read, change and delete; nothing is worked out about you
  behind your back. Not used in character stories or when asking about a file.

### Do things with what you have

- **In every app.** Select text anywhere, tap **Phosphor U** in the menu over it, and pick:
  Fix mistakes, Rewrite, Shorten, Work email, Reply, Explain, To-do list, ● **Translate**
  (six languages, or say another), ● **Listen** (read it out), one of your own, or just say
  what to do. Replace puts the answer where the text was. It sees only what you selected,
  and an answer that's cut short can't replace anything.
- **Brain dump.** Talk for as long as you like. The phone writes it down as you speak, and
  the model sorts it into to-dos you can tick, dates and notes. Your own words are always
  kept beside it, and a date you said that the model left out is put back. ● A line with a
  date in it ("January fourteenth, the recital") can go to your calendar with one tap.
- **Ask a file.** A PDF, Word (.docx) or text file, from the app or shared from another. A
  long one is searched and the model gets the parts that fit your question; each answer shows
  which parts those were, and how much of the file it hasn't seen. Scans don't work yet.
- **Phosphor Pixel.** Tiny pictures: 16×16 sprites from a few words (an 18 MB model, one more
  tap to download), with a pencil, fill and undo; and stick figures and step diagrams that
  the chat model plans and the app draws, saved as PNG or SVG.

### Make it yours

- **Personalities.** Assistant, Creative, Teacher, Terminal coach, Writer, Storyteller
  and Plain come with it (the same instructions as Phosphor on the computer). Make your
  own: a name, who they are and how they talk, temperature, how long an answer may be,
  how much to think, and which voice. Each chat keeps its own personality and thinking level.
- **Character mode.** Someone for the model to play, in a story with you: who they are,
  the scene, who you play, their first line, their own voice. Three original characters
  come with it; make your own, or import character cards from other apps (`.json`, or a
  `.png` with the card inside). Each scene keeps a story memory the character always
  holds to, however long the chat gets. Characters work in Talk too.
- ● **A home screen that's the whole app at a glance:** the six tools, your chats by day
  (search them, ● pin the ones you return to), and a box that starts a chat with whatever
  you type. ● Hold the app's icon for New chat, Talk, Brain dump and Pixel.

### Keep it private

- ● **App lock.** Your fingerprint, face or the phone's own PIN to open Phosphor U, and
  again after a minute away. Android's own prompt: the app never sees any of them. With
  it on, the app is kept out of screenshots and the recent-apps picture.
- ● **Offline lock.** One switch refuses every connection, downloads included.
- ● **Every connection, listed.** Settings → Privacy and backup shows each time the app
  has used the internet: when, which servers, for which file, how much.
- **The privacy policy, in the app** (0.22.1). Settings → Privacy and backup → Read the
  privacy policy: the whole of [PRIVACY.md](../PRIVACY.md), with no connection needed.
- ● **Backups you can lock.** Back up everything you made to one file, locked with a
  passphrase (AES-256-GCM, the key made by Argon2id), or as a plain zip if you'd rather.
  Restoring adds to what's there and loses nothing.
- **A crash** is kept on the phone and shown at the next start, with a Copy button for a
  bug report. Nothing is sent anywhere.

### Models and voice

- **Two engines, picked by the file:**
  - **llama.cpp** for `.gguf`: any GGUF model, the same files Phosphor runs on the
    computer, on the phone's CPU (with ARM's KleidiAI kernels). The model's own chat
    template builds the prompt, so thinking switches work as the model intends: Qwen3's
    Off really is off; gpt-oss's Low, Medium and High set how much it thinks.
  - **LiteRT-LM** for `.litertlm`: Google's engine, on the GPU (falling back to the
    CPU). Faster on the GPU, but only for models Google converts (Gemma, Qwen2.5 and a
    few others).
- **Voice, on the phone.** Hold the microphone and talk; let go and Moonshine writes it
  down and sends it. The speaker button reads answers out loud with Kokoro (11 voices), a
  sentence at a time as they arrive; **Listen** under any answer reads just that one.
  Moonshine, Silero VAD and Kokoro are inside the APK, so they work offline from the first
  start.
- **A model to start with.** Gemma 4 E2B Heretic (3.4 GB, Apache-2.0): Google's
  phone-sized Gemma 4 with its refusals removed by Heretic. It answers what plainer
  models decline; that doesn't make it more accurate. One tap, checked by SHA-256, and it
  loads itself. (The Play Edition starts with Gemma 4 E2B as Google published it.)
- **Models.** Import a `.gguf` or `.litertlm` you already have, or download one from the
  short list (Qwen3 1.7B and 4B, Gemma 3 4B, Qwen2.5 1.5B for LiteRT). A download goes on
  by itself after a dropped connection, and each one is checked by SHA-256 before it's
  used. Keep the app on the screen while one downloads: Android pauses apps that aren't.
- ● **A hot phone is looked after.** When Android reports the phone is getting hot the app
  says so, and at the critical level it stops the answer.

### What it's built around

Other on-device apps are good at other things: a marketplace of personas, benchmarks,
pictures as input, agent skills that reach the web. Phosphor U is built around these:

- **Code where code is right.** Sums, units and dates are answered by the app, not by a
  model asked to call a calculator, so they are exact and need no model at all.
- **It comes to where you are:** the selection menu of every app, the phone's assistant
  gesture, Android's Share, the app icon's shortcuts.
- **Speech into something kept:** a spoken brain dump becomes to-dos you tick and dates
  you can put in your calendar, with your own words beside them.
- **What it knows about you is only what you wrote,** in a list you can read and edit.
- **Nothing to trust blindly:** every connection it has made is listed, one switch
  refuses them all, and there is no account, no paid tier, no marketplace and no optional
  telemetry to turn off. One free GPL app.

What it deliberately doesn't do is in [docs/ROADMAP.md](ROADMAP.md): no web search,
and nothing that controls the phone.

## The TPU

Not yet, and not by choice. The Tensor chip's TPU is reached through Google's Tensor SDK,
which is a sign-up beta, and the phone only lets in apps on Google's list (by package
name and signing key). A GPL app anyone can build can't be on that list. When Google
opens it, LiteRT-LM is the way in, and Phosphor U already uses LiteRT-LM.

## Phones and memory

A Pixel 10 Pro Fold (16 GB) runs 4B models comfortably and 8B ones at 4-bit; 8 GB phones
should stay at 4B or below. The context setting (Settings) is the other half of the
memory: 4K is the default; 8K or 16K need more RAM, and the model reloads to use it.

## Pictures

<p>
<img src="screenshots/2-chats.png" width="32%" alt="Home: the loaded model, six tools (Talk, Brain dump, Ask a file, Pixel, Characters, Actions), a pinned chat, today's and yesterday's chats, and a box to ask anything">
<img src="screenshots/3-chat.png" width="32%" alt="A chat with the Terminal coach: the folded thought and the answer, with Copy, Listen and Try again under it">
<img src="screenshots/17-instant.png" width="32%" alt="Instant answers, each marked Worked out by the app, not a model: a tip, the days until Easter, miles in kilometres, a timer set">
</p>
<p>
<img src="screenshots/18-assistant.png" width="32%" alt="The assistant window over another app: a question about naming a grey cat, the answer, Open in a chat and Listen">
<img src="screenshots/7-talk.png" width="32%" alt="Talk: hands-free, the phone speaking its answer, a ring to tap to cut in, End Talk">
<img src="screenshots/11-actions.png" width="32%" alt="A small window over another app: a message with typing mistakes, Fix mistakes chosen among the actions with Translate and Listen, the corrected text, Copy, Listen and Replace">
</p>
<p>
<img src="screenshots/12-brain-dump.png" width="32%" alt="A brain dump: to-dos with boxes to tick, dates, notes, a date offered for the calendar, and what was said">
<img src="screenshots/13-ask-a-file.png" width="32%" alt="Asking lease.pdf how much the rent is: the answer with passage numbers, and From the file under it">
<img src="screenshots/14-pixel.png" width="32%" alt="Phosphor Pixel: four red potions just made, and your pictures: a cat, a skull, a robot, a house">
</p>
<p>
<img src="screenshots/19-about-you.png" width="32%" alt="About you: five things the person has told it, each with a cross to forget it, a switch to use them in chats, and Forget everything">
<img src="screenshots/20-privacy.png" width="32%" alt="Privacy and backup: the privacy policy, App lock on, Offline lock, Back up and Restore, and the two downloads the app has ever made">
<img src="screenshots/21-guide.png" width="32%" alt="What Phosphor U can do: Chat, Instant answers, Talk and The phone's assistant, each with something to try">
</p>
<p>
<img src="screenshots/1-first-start.png" width="32%" alt="The first start: one tap downloads a model to begin with, and sums that work before any model">
<img src="screenshots/4-models.png" width="32%" alt="Models: three on the phone, one loaded, and the download list">
<img src="screenshots/5-personalities.png" width="32%" alt="Personalities: Assistant, Creative, Teacher, Terminal coach, Writer, Storyteller, Plain">
</p>
<p>
<img src="screenshots/8-characters.png" width="32%" alt="Characters: Captain Mara Voss, Brother Anselm, Ruth Calloway; New character, Import a card">
<img src="screenshots/9-scene.png" width="32%" alt="A scene with Brother Anselm: his opening line, a question, his answer in character">
<img src="screenshots/15-drawing.png" width="32%" alt="A stick-figure drawing: the sun, a house, a man waving and saying Here, boy! to his dog">
</p>
<p>
<img src="screenshots/16-new-chat.png" width="32%" alt="A new chat: four ways to begin, and four things the app answers itself">
<img src="screenshots/6-settings.png" width="32%" alt="Settings: Models, Personalities, About you, Privacy and backup, the guide; Instant answers, context, CPU threads, LiteRT-LM on the GPU or CPU">
<img src="screenshots/10-formatted.png" width="32%" alt="A formatted answer: bold, a code box, a list; Copy, Listen, Try again and Continue under it">
</p>

*The real screens, drawn from the app's code with sample data ([how](BUILDING.md#screenshots)).*
