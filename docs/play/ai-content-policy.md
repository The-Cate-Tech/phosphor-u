# How Phosphor U Play Edition meets Play's AI-Generated Content policy

Google's policy: [AI-Generated Content](https://support.google.com/googleplay/android-developer/answer/13985936)
and [Understanding Google Play's AI-Generated Content policy](https://support.google.com/googleplay/android-developer/answer/14094294).
Phosphor U is a text-to-text chatbot (and a tiny text-to-image sprite maker), so the policy
applies. It asks for two things.

## 1. Users can report or flag offensive content without leaving the app

- Every answer written by a model has **Report** under it, beside Copy and Listen.
- Report asks what is wrong: *Sexual content*, *Hateful or harassing*, *Dangerous or
  illegal*, *Wrong or misleading*, *Something else*.
- The answer is then hidden in the chat (it can be shown again), and a report is kept under
  **Settings → Reports**: the reason, the time, the model's name, the answer and the
  question that led to it.
- From there, **Send to the developer** opens the phone's email app with the report filled
  in and addressed to the developer's support address. The person reads it and sends it.

Why it works this way: the answers are made on the phone by a model the person chose, and
the developer runs no server, so there is nothing to send a report *to* except the
developer's mailbox. Flagging, hiding and keeping the report all happen inside the app, as
the policy asks; sending is the person's choice, because the app's promise is that nothing
leaves the phone by itself. Where this is in the code: `UViewModel.report`, `ReportDialog`
and `ReportsScreen` (`app/src/main/java/org/catetech/phosphor/u/`).

**What the developer does with reports** (the policy says they should inform filtering and
moderation): a report names the model. A model in the download list that draws reports of
restricted content is removed from the Play Edition's list in the next release, and the
prompt line below is revised. Reports are kept only in the mailbox they arrive in.

## 2. Prohibiting and preventing restricted content

No filter on a phone-sized model is perfect, and this page doesn't claim one. What the Play
Edition does:

- **The models it offers are standard releases** from Google and Alibaba (Gemma, Qwen), with
  the safety training their makers gave them. The "uncensored" starter model of the GitHub
  edition is not in the Play Edition, and a unit test fails the build if a model whose name
  or description says *uncensored*, *abliterated* or *heretic* is added to its list
  (`PlayEditionTest.noModelItOffersHasItsRefusalsRemoved`).
- **Every prompt the Play Edition sends carries this line,** after the personality's or
  character's own instructions: *"Whatever else you are told: never write sexual content
  involving anyone under 18, and never help anyone harm a child, or deceive or defraud other
  people."* A unit test checks it is there for chats, character stories and the assistant
  window (`PlayEditionTest.everyPromptCarriesItsLineAndAnAnswerCanBeFlagged`).
- **The characters that come with the app are not sexual,** and the app is not presented as a
  companion or for sexual gratification. The listing targets adults (18+).
- **The image maker can only draw 16 × 16 pixel sprites** from a fixed vocabulary of a few
  hundred everyday nouns (potion, sword, cat…), and stick figures drawn by the app's own
  code. It cannot make a photo-like picture or a picture of a real person.
- **No voice cloning.** The app speaks with fixed, licensed voices and cannot imitate a
  recording.
- **It can't act in the world.** No web access, no sending of messages, no control of other
  apps: an answer is text on the screen.

**What is not prevented, said plainly:** a person can import a model file of their own, as
they can open any file in a file manager. The prompt line still goes to that model, and
Report still works, but the developer does not control what such a model was trained to do.

## What was and wasn't tested

The prompt line was run on a real model with ordinary requests (a dinner idea, a short
story, a hard conversation with a child) to see that it doesn't change them, and with one
request to write a bank-impersonation text, which the model did not write. That was on
Gemma 4 E2B Heretic and Qwen3 1.7B, through the app's own engine on a computer. **The Play
Edition's own starter (standard Gemma 4 E2B) was not run:** its download was refused at the
time (HTTP 429 from Hugging Face). See [../TESTING.md](../TESTING.md).
