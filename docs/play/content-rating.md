# Content rating and the other declarations

Play Console → Policy → App content. One section per form.

## Content rating (the IARC questionnaire)

- **Email address:** the support address
- **Category:** *All other app types* (it is a utility, not a game or a social app)

| Question group | Answer | Note |
|---|---|---|
| Violence | No | the app ships no violent content |
| Sexuality | No | |
| Language | No | |
| Controlled substances | No | |
| Gambling | No | |
| Does the app allow users to interact or exchange content with other users? | **No** | there are no other users: nothing is shared inside the app |
| Does the app share the user's current location with other users? | No | no location permission at all |
| Does the app allow users to purchase digital goods? | No | |
| Does the app contain user-generated content shared with others? | No | |
| Is the app a web browser or search engine? | No | |
| Is the app primarily a news or educational product? | No | |

If the questionnaire has a question about **generative AI** or **unrestricted content the app
can produce** (IARC has been adding them), answer **yes, the app generates text and small
images with AI from the user's prompts**, and describe the safeguards in
[ai-content-policy.md](ai-content-policy.md). Answer what is asked truthfully even where it
raises the rating: a wrong rating is a policy strike, a higher one is not.

Expected result with the answers above: Everyone / PEGI 3 or one step higher if the AI
question applies. The rating is Google's and IARC's to give, not ours to predict.

## Target audience and content

- **Target age groups:** 18 and over only. (Choosing any group under 13 brings the Families
  policy, which an open-ended chatbot shouldn't be under; 13 to 17 brings teen-safety
  requirements. 18+ is the honest choice for a general assistant with role-play characters.)
- **Does your store listing unintentionally appeal to children?** No.

## Ads

- **Does your app contain ads?** No.

## App access

See [review-notes.md](review-notes.md): all of the app is available without signing in.

## Government apps, financial features, health

- **Is this a government app?** No.
- **Financial features:** none.
- **Health:** none. Phosphor U is not a medical app and the listing makes no health claims.

## News apps, COVID-19 tracing

- No, and no.

## Advertising ID

- **Does your app use an advertising ID?** No. (The manifest has no `AD_ID` permission, and
  no library in the app adds one. Check after any dependency update:
  `aapt2 dump permissions` on the built APK.)

## Age-restricted content, and child safety standards

- Play's Age-Restricted Content and Functionality policy (the "Restrict minor access"
  switch is required) covers real-money gambling, dating and matchmaking, and apps that
  connect strangers to chat. Phosphor U is none of these, so nothing is required. With
  18 and over as the only target age group, Play Console may still offer to restrict minor
  access: saying yes agrees with everything else declared here.
- The Child Safety Standards policy covers social, dating, and anonymous or random chat
  apps. Not this one: nobody meets anybody in it.

(Both read on 1 January 2027; the second was widened to chat apps on 26 August 2026.)

## Sensitive permissions and APIs

None of the app's permissions needs a declaration form (no SMS, call log, location, all-files
access, accessibility service, VPN, foreground service types or exact alarms). The app is
offered in the system's **Digital assistant app** list through an activity that answers
`ACTION_ASSIST`; that needs no permission and no declaration. It does not read the screen.
