# Phosphor U: Privacy Policy

*Effective 2 January 2027. This is the privacy policy of Phosphor U and Phosphor U Play Edition, version 0.22.1 and later.*

Phosphor U is an app that runs AI models on your phone. It is made by Dennis Godowsky (Cate-Tech). This policy says what the app does with your information. The short version: **everything stays on your phone, and the developer receives nothing unless you send it yourself.**

## What is collected

**Nothing is collected by the developer or by anyone else.** The app has no account, no analytics, no advertising, no advertising ID, no crash reporting service and no server of its own. It contains no Google Play library.

## What the app can reach on your phone, and why

- **The microphone,** if you allow it. It is used only while you hold the microphone button, during Talk, during a brain dump, or when you ask the assistant window to listen. Your speech is turned into text on the phone. The sound is never stored and never sent anywhere.
- **A file you pick or share to the app:** a PDF, Word or text file to ask about, a model file, a character card or a backup. The app reads only the file you chose. It has no permission to look through your storage.
- **Text you send it from another app,** through Share or the menu over selected text. It gets only that text, only when you tap it.
- **As your phone's assistant,** if you choose it as the digital assistant app: it opens, listens and answers. It does not read what is on your screen.
- **Your fingerprint, face or PIN,** if you turn on the app lock. Android checks them and tells the app only yes or no.
- **Your clock and calendar apps.** A timer, an alarm or a date you ask for is handed to them. The app does not read your alarms or your calendar.

## What stays on your phone

The app keeps these in its own private storage on your phone, where other apps cannot read them:

- your chats, personalities, characters and the actions you saved;
- brain dumps (the text of what you said; the sound itself is never kept);
- pictures you make in Pixel;
- the text of files you ask about;
- what you tell it to remember about you ("About you");
- your settings, and a list of the downloads the app has made;
- the model files you download or import;
- reports of answers you flagged, until you delete them;
- a note of why the app stopped, if it ever stops on an error. It is shown to you once at the next start and then deleted.

## The internet

The app connects to the internet only when you tap a download: a model, from Hugging Face (huggingface.co and the servers it sends the download through). Hugging Face receives what any download reveals: your IP address, which file was fetched, and the name and version of the app. Nothing about you or your chats is sent. Hugging Face's own privacy policy covers that download: https://huggingface.co/privacy

The app lists every connection it has made (Settings, then Privacy and backup), and its Offline lock refuses all connections.

Installing and updating the Play Edition is done by Google Play, under Google's privacy policy. Google Play shows the developer totals it gathers itself, such as installs, ratings, and crash counts from phones whose owners share diagnostics with Google. The app plays no part in that and sends Google nothing.

## What leaves the phone, and only when you send it

Nothing is shared with anyone by the app itself. These leave the phone only because you chose to send them:

- A chat, note or picture you choose to share or save to a file.
- A backup you make. You choose where it is saved, and can lock it with a passphrase.
- A report about an answer (Play Edition), if you tap Send: it opens your email app with the reason you gave, the answer, your question, the name of the model and the app's version, addressed to the developer. You see it before it is sent, and it is sent by your email app, not by Phosphor U. The report stays on your phone until you delete it there.
- A timer, alarm or calendar entry you ask for, which is handed to your clock or calendar app.

## How your information is kept safe

- It is kept in the app's private storage, which Android closes to other apps.
- Android's cloud backup and phone-to-phone transfer are switched off for the app, so your chats are not copied to a cloud account.
- The app lock, if you turn it on, asks for your fingerprint, face or PIN, and keeps the app out of screenshots and the recent-apps picture.
- A backup locked with a passphrase is encrypted with AES-256-GCM, with its key made from your passphrase by Argon2id.
- Downloads use an encrypted connection (HTTPS), and each file is checked against its SHA-256 checksum before it is used.
- The developer runs no server, so there is no copy of your information anywhere else to be lost or stolen.

## How long it is kept, and how to delete it

- What is on your phone stays until you delete it. In the app you can delete a chat, a brain dump, a picture, a report, a model, and anything it remembers about you (one thing, or all of it with Forget everything). Uninstalling the app, or clearing its storage in Android's settings, deletes all of it.
- The developer holds none of it, so there is nothing to ask the developer to delete, with one exception: a report you sent by email. It is kept in the developer's mailbox, used only to decide which models the app offers and what it tells them, shown to no one else, and deleted when you ask. Write to the address you sent it to.
- A file you shared or saved, and a backup you made, are yours: the app cannot reach or delete them afterwards.

## Children

Phosphor U is made for adults. It is not directed at children, and it collects no information from anyone of any age.

## Changes

If this policy changes, the new version is published at the same address with a new date, and the next version of the app carries the new text.

## Contact

Dennis Godowsky (Cate-Tech), the developer of Phosphor U. For a question about this policy or about your privacy, write to the support email address shown on the app's Google Play listing, or open an issue at https://github.com/The-Cate-Tech/phosphor-u-play/issues (issues are public, so put nothing private in one).
