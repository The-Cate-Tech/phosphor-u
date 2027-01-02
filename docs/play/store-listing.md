# Store listing

Play Console → Grow → Store presence → Main store listing. The limits are Play's: 30
characters for the name, 80 for the short description, 4000 for the full one.
`python3 scripts/check-play-listing.py` counts them and checks every picture below against
what Google asks for; GitHub runs it on every push.

## App name (22 of 30)

```
Phosphor U: Offline AI
```

## Short description (77 of 80)

```
Private AI chat, voice and tools that run on your phone. No account, offline.
```

## Full description

```
Phosphor U runs AI models on your phone itself. Nothing you say or type leaves it: there is no account, no cloud, no ads and no tracking. After a model is downloaded, everything works in airplane mode.

WHAT IT DOES

• Chat with a model on the phone. Pick a personality (Assistant, Teacher, Terminal coach, Writer and more) or make your own.
• Talk, hands-free. Speak, and the answer is read back to you. The speech recognition and the voice are on the phone too.
• Instant answers. Sums, percentages, tips, unit conversions, dates, timers and alarms are worked out by the app itself: exactly, at once, with no model needed.
• Be the phone's assistant. Choose Phosphor U as your digital assistant app and ask from anywhere with a long press.
• On text in any app. Select text, tap Phosphor U, and fix mistakes, shorten, rewrite, translate, explain it or hear it read out.
• Brain dump. Talk for as long as you like; it's written down and sorted into to-dos, dates and notes. A date can go straight to your calendar.
• Ask a file. Open a PDF, Word or text file and ask about it. Each answer shows which parts of the file it used.
• Pixel. Tiny pixel-art sprites from a few words, and stick-figure sketches and flowcharts.
• Characters. Stories you play a part in, with a memory that lasts the whole story.
• About you. Tell it something once ("remember that I'm vegetarian") and it keeps it in mind. You can read, change and delete every word.

PRIVATE BY CONSTRUCTION

• The only time the app uses the internet is when you tap a model download. Every connection it has ever made is listed in the app.
• Offline lock: refuse every connection until you turn it off.
• App lock with your fingerprint, face or PIN.
• Backups you make yourself, locked with a passphrase (AES-256, Argon2id).
• No account. No analytics. No ads. No crash reporting.

MODELS

The app offers a starter model (Gemma 4 E2B, about 3.1 GB) and a short list of others, downloaded from Hugging Face over Wi-Fi and checked before use. You can also import your own .gguf or .litertlm model files. Two engines are built in: llama.cpp and Google's LiteRT-LM.

GOOD TO KNOW

• Needs Android 12 or newer and a 64-bit ARM phone. 8 GB of RAM is recommended; 12 GB or more for larger models.
• A model on a phone is much smaller than the ones in the cloud. It makes mistakes: check anything that matters. Every answer has a Report button.
• Speech recognition and the voice are English only for now.

FREE SOFTWARE

Phosphor U is free software under the GNU General Public License, version 3 or later. The source is at github.com/The-Cate-Tech/phosphor-u-play. By Dennis Godowsky (Cate-Tech).
```

## Category and tags

- **App or game:** App
- **Category:** Productivity
- **Tags:** Productivity; Tools (choose from Play's list: at most five)

## Contact details

- **Email:** the support address (required, and shown publicly)
- **Website:** `https://github.com/The-Cate-Tech/phosphor-u-play`
- **Phone:** leave empty
- **Privacy policy** (Policy → App content): `https://github.com/The-Cate-Tech/phosphor-u-play/blob/main/PRIVACY.md`
  ([privacy-policy.md](privacy-policy.md))

## Graphics ([graphics/](graphics/), redrawn by `scripts/play-graphics.sh`)

| Play asks for | File | Form |
|---|---|---|
| App icon | `icon-512.png` | 512 × 512, 32-bit PNG with alpha, up to 1024 KB. Play rounds the corners itself |
| Feature graphic | `feature-1024x500.png` | 1024 × 500, 24-bit PNG with no alpha |
| Phone screenshots (2 to 8) | `phone-1.png` … `phone-8.png` | 1080 × 1920 (9:16), 24-bit PNG with no alpha |

Google asks for screenshots and the feature graphic without an alpha channel, and for the
icon with one ([preview assets](https://support.google.com/googleplay/android-developer/answer/9866151)).
`scripts/play-graphics.sh` writes each in its form (`scripts/png-for-play.py`). Four or more screenshots at 1080 pixels is what
Play asks before it will show an app in its featured places; there are eight.

The screenshots, in order: home; a chat; instant answers; the assistant window; a brain
dump; asking a file; Pixel; privacy and backup. They are the real screens drawn from the
app's code with made-up sample data, so they show nothing personal, and they have no status
bar, no phone drawn around them and no words laid over them, which is how Play wants them.

**Tablet and Chromebook screenshots** are optional (Play suggests four or more, 1080 to 7680
pixels, 16:9 or 9:16) and none are provided. The app runs on a tablet and an unfolded
phone; without these pictures Play shows the phone ones there.

### Alt text

Play Console has a box for a description of each picture, for people who use a screen
reader: 140 characters at most.

| File | Alt text |
|---|---|
| `feature-1024x500.png` | Phosphor U: local AI on your phone itself. Private, offline, no account. |
| `phone-1.png` | Home: six tools, pinned and recent chats, and a box to ask anything. |
| `phone-2.png` | A chat that explains what chmod 640 does, with the model's thinking folded away above the answer. |
| `phone-3.png` | Instant answers worked out by the app itself: a tip, the days until Easter, miles in kilometres, a timer. |
| `phone-4.png` | The assistant window answering a question over another app. |
| `phone-5.png` | A brain dump: what was said, sorted into to-dos, dates and notes. |
| `phone-6.png` | Asking a PDF about the rent: the answer, and the pages it came from. |
| `phone-7.png` | Pixel: small pixel-art sprites and stick-figure sketches made from a few words. |
| `phone-8.png` | Privacy and backup: app lock, offline lock, the privacy policy, backups, and every connection the app has made. |

## What the listing must not say

Play's metadata rules: no "best", "#1", "top", "new" or "free" in the name or the short
description, no emoji there, and no "download now"; nothing the app doesn't do; no other
apps' names as keywords. The texts above keep to that, and `scripts/check-play-listing.py`
checks the name and the short description for those words. "Free software" in the full
description is the licence, not a price. If you edit them, keep the sentence about
mistakes: Play's reviewers look for AI apps that overpromise.
