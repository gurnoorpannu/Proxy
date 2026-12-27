# How Proxy works

## From sound to a key press

1. The helpline plays through the loudspeaker, and Proxy records it with the phone's microphone.
2. Saaras sends back each sentence as text, in the language spoken.
3. Proxy asks Prism what kind of line it was. If the menu has offered keys, it also asks which key fits the request.
4. Prism returns a probability for each answer.
5. The decision code in `core` combines those probabilities with fixed rules, then presses a key, waits, alerts you or asks you.

Prism reads the menu in its original language. We compared that with English translations on 16 Hindi, English and Punjabi lines, and both got every line right. Proxy uses the original because it needs no translation step.

## Call states

```mermaid
stateDiagram-v2
    [*] --> DIALING
    DIALING --> MENU: call connects
    MENU --> MENU: key pressed
    MENU --> HOLD: hold message or 20 s of silence
    HOLD --> MENU: another menu
    MENU --> HUMAN: person speaks
    HOLD --> HUMAN: person speaks
    MENU --> NEEDS_USER: not sure, or private details
    HOLD --> NEEDS_USER: private details
    NEEDS_USER --> MENU: you press a key, or tap Done after private details
    NEEDS_USER --> HUMAN: person speaks
    HUMAN --> MENU: you hand the call back
```

You can take over from `MENU`, `HOLD` or `NEEDS_USER`, which moves the call to `HUMAN`. Hanging up in any state ends it.

`CallEngine` is a pure function. It takes the current session and an event, then returns the new session and a list of actions. The tests run whole calls through it without a phone.

## Rules on top of Prism

| Situation | Rule |
| --- | --- |
| When to press | Wait for a pause of 2.5 seconds, or for the menu to start again. |
| Which key | Press only a key the menu offered, and only at 70% or more. Otherwise ask the user. |
| Is it a person? | Prism must give 80%, or 50% when the line has a greeting or a question. |
| Stray words | A line under 3 words needs a greeting or a question to count as a person. |
| Repeated lines | A line of 4 or more words that was heard before is a recording. |
| Private details | When a line names an OTP, PIN, CVV, password or card number, ask Prism a second question: does the call want it now, is it a warning, or is it a menu option? At 20% for "now", stop listening and call the user. Other lines need 60%. |
| Going in circles | Never press the same key twice in the same menu. Ask the user the third time the menu plays. |

In `NEEDS_USER`, Proxy keeps listening unless the reason is private details.

Four of these came from failures:

- On a real Jio call, noise after a key press became the word "हाँ।". Proxy took it for a person and stopped listening. That led to the rule for stray words.
- Saaras puts a full stop between a Hindi or Punjabi option and its key, as in "For network. 3 press." Prism then matched each key to the wrong option. Proxy now joins the two before asking.
- "Never share your OTP with anyone" counted as a request for an OTP. Changing the wording of the main question fixed that but made Proxy take an advert for a person, so the check is now a question of its own.
- A Hindi advert on hold was taken for a person. Proxy now tells Prism what the last hold message was.

## Hearing the call

Android gives normal apps silence instead of call audio. In the Android source, `AudioPolicyService` makes an exception for an app that has an accessibility service turned on, runs in the foreground, and records with the `VOICE_RECOGNITION` source. Proxy meets all three conditions. Its accessibility service does nothing else and does not read the screen.

Phone makers can change this behaviour. When Android blocks an app it sends exact zeros, so Proxy checks for five seconds of zeros and tells you if it cannot hear.

A muted call also records as zeros, so Proxy unmutes the call when it starts to listen.

## Placing the call

Proxy is the default phone app, so Android gives it control of the call through `InCallService`. That is how it turns on the loudspeaker and sends key tones. Its call screen also handles your ordinary calls, and it listens only to the call you started with **Call with Proxy**.

## Calling you back

When a person answers, Proxy stops recording first. It then vibrates until you tap **I am here**. The alert fills the screen when the phone is locked or shows the call. If you are using another app, it appears as a banner.

Proxy also plays one sentence from Bulbul through the loudspeaker. Proxy makes that sentence once for each language and keeps it, so it plays without a delay. If Bulbul is not available, Proxy beeps.
