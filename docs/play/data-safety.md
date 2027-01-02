# Data safety form

Play Console → Policy → App content → Data safety. These are the answers for 0.22.1. They
are true only while the app stays as it is: if a library that phones home is ever added,
this form has to change first. The form asks for the privacy policy's address first
([privacy-policy.md](privacy-policy.md)), and what it says has to agree with the policy.

## Data collection and security

| Question | Answer | Why |
|---|---|---|
| Does your app collect or share any of the required user data types? | **No** | Play counts data as *collected* only when it leaves the device. Everything Phosphor U keeps stays in the app's private storage. |
| Is all of the user data collected by your app encrypted in transit? | not asked after "No" | |
| Do you provide a way for users to request that their data is deleted? | not asked after "No" | There is no account and nothing held by the developer. In the app: delete a chat, Forget everything, or uninstall. |

With "No" to the first question the form ends there, and the listing shows **"No data
collected"** and **"No data shared with third parties"**.

## The cases a reviewer might raise

Google's own definitions are in [Provide information for Google Play's Data safety
section](https://support.google.com/googleplay/android-developer/answer/10787469): *collect*
means transmitting data from the app off the device, and data only processed on the device
does not need to be disclosed.

- **Model downloads from Hugging Face.** The app sends no user data with them. The request
  carries what any download does (an IP address, and a user agent naming the app and its
  version), and is started by the person tapping Download.
- **The microphone.** Audio is turned into text on the device and is never stored or
  transmitted: on-device processing.
- **Handing something to another app.** Google counts a transfer to another app on the
  device as *sharing*, with an exemption for a specific action the user starts and
  reasonably expects to share data. Everything Phosphor U hands over is that: Share and Save
  on a chat or picture, a backup saved where the person chooses, a timer or alarm they asked
  the clock app for, a date they tapped to put in their calendar, and a report they chose to
  send, which opens in their own email app for them to read and send.

If Google ever disagrees about one of these, the truthful fallback is to declare that data
type as *shared*, *optional*, with the purpose *App functionality*, and to say so here.

## Permissions the app declares, for the same page's cross-check

| Permission | Use |
|---|---|
| `INTERNET` | model downloads the person taps |
| `RECORD_AUDIO` | hold-to-talk, Talk, brain dump, the assistant window; on-device speech recognition |
| `com.android.alarm.permission.SET_ALARM` | handing "set a timer" and "wake me at" to the clock app |
| `USE_BIOMETRIC` | the optional app lock (Android's own prompt) |

None of these is on Play's list of permissions that need a separate declaration form.

Play Console's own list for the bundle shows a fifth line,
`org.catetech.phosphor.u.play.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`. It is AndroidX's:
a permission the app defines for itself so that no other app can send it broadcasts. Nobody
is asked for it and it reaches no data.

`scripts/check-play-bundle.py` reads the built bundle's manifest and stops the build when
the permissions aren't exactly these, so a library that brings one of its own (an
advertising ID, network state) is found before the bundle reaches Play, and this page and
the form are changed first.
