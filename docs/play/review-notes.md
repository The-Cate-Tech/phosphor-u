# App access and notes for Google's reviewer

## App access (Play Console → Policy → App content → App access)

Choose: **All functionality is available without special access.** There is no sign-in,
no account, no paywall and no region lock.

## Notes for the reviewer

Paste this where Play Console offers a free-text box for the reviewer (App access →
"Any other information", and the release notes for testers):

```
Phosphor U runs AI models on the device. It has no account and no server.

To try it:
1. Open the app. The home screen offers a starter model: tap "Download it" (Gemma 4 E2B,
   about 3.1 GB, from huggingface.co; use Wi-Fi). It loads by itself when done.
2. Without any model, these already work, answered by the app's own code: type
   "15% of 84", "5 miles in km" or "how many days until Easter" in "Ask anything".
3. With the model loaded: tap + for a new chat and ask anything.

AI-generated content policy: every model answer has "Report" under it (next to Copy and
Listen). It hides the answer and keeps the report under Settings > Reports, from where it
can be sent to the developer by email. Every prompt also carries an instruction not to
produce sexual content involving minors or content that helps harm children or deceive
people, and the models offered in the app are standard Gemma and Qwen releases.

Permissions: the microphone is used only for hold-to-talk, Talk, Brain dump and the
assistant window, with speech recognised on the device. INTERNET is used only for model
downloads the user taps; Settings > Privacy and backup lists every connection made.

Privacy policy: in the app under Settings > Privacy and backup > "Read the privacy policy"
(the full text, readable offline), and at the address on the store listing. The app
collects no data: there is no account, no analytics and no server.

The large install size is the on-device speech models (an install-time asset pack).
```

## If the reviewer can't download the model

The review device may not have 3 GB free or may be on a slow link. Step 2 above shows the
app working without any model, and the smallest model in the list is Qwen3 1.7B (about
1.8 GB). There is no smaller way in: an on-device model is the point of the app.

## Things reviewers have been known to ask AI apps

| Question | Answer |
|---|---|
| Where is the in-app reporting? | Report, under every model answer; Settings → Reports |
| Who moderates? | See [ai-content-policy.md](ai-content-policy.md), "What the developer does with reports" |
| Is user data sent to an AI service? | No. There is no AI service: the model runs on the phone |
| Why the microphone? | On-device speech recognition, only while the user is talking to the app |
| Why does it register as an assistant? | So the user can choose it as the digital assistant app. It reads nothing from the screen |
| Why so large? | 427 MB of speech models, delivered as an install-time asset pack |
| Where is the privacy policy in the app? | Settings → Privacy and backup → Read the privacy policy; also at the foot of Settings |
| Does a report reach the developer? | Settings → Reports → Send to the developer opens the person's email app, addressed to the support address. A release can't be built without that address |
