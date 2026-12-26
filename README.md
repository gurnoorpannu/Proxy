# Proxy

Calling customer care in India means pressing through menus and then waiting on hold. Proxy does that part for you, from your own phone and your own number. You do the talking.

Built for the Sarvam AI Year-End Hackathon, "Stop Procrastinating" track. **This is work in progress.** The core loop works. The full experience is still being built.

## How it works

1. You type a helpline number and what you need, in Hindi, English or Punjabi.
2. Proxy places the call on loudspeaker and listens to the menu.
3. It waits for the whole menu, then presses the key that fits. If it is not sure, it asks you.
4. It waits through hold messages.
5. When a person answers, it stops listening and hands the call to you.

Proxy never talks to customer care for you. It never enters an OTP, PIN, CVV, password or card number.

## Sarvam products used

| Product | What it does here |
| --- | --- |
| Saaras v4, live WebSocket | Turns the call into text while the menu plays, with automatic language detection |
| Sarvam Prism | Decides whether a line is a menu, a hold message, a person, a request for private details or a goodbye. Chooses the key, with a probability |

Proxy presses a key only when Prism gives it at least 70%. Plain rules back Prism up. For example, a line that repeats is a recording, not a person.

## What has been tested

On a Samsung Galaxy S24 with Android 17, calling Jio on 199:

- Proxy heard the whole Punjabi menu and pressed 3 for "my internet is slow", which is the network problems option.
- On that same call it then mistook noise for a person and missed the second menu. That is fixed, but not yet retested on a real call.

In the real app on an Android emulator, with synthetic voices fed into the microphone:

- It got through two menus and two hold messages, then noticed the person.
- It asked the user when no option fitted.

Prism on 16 made-up lines: 16 of 16 recognised, 6 of 6 keys right, in both the original language and English. This is a small set. We also changed one question after an earlier run got 5 of 6 keys.

## Privacy

- Call audio goes to Sarvam to be turned into text. Proxy never saves the audio.
- Proxy listens only on a call you start with **Call with Proxy**.
- Emergency numbers always go to the phone's own dialer.

## Build

You need JDK 17, the Android SDK and a [Sarvam API key](https://docs.sarvam.ai).

1. Add the key to `local.properties`. Git ignores this file.

   ```properties
   sarvam.api.key=YOUR_KEY
   ```

2. Install on a connected phone:

   ```bash
   ./gradlew :app:installDebug
   ```

3. Open Proxy and finish the three steps on **Setup**.

Do not share a debug APK. It contains your key.

## Code

| Module | Contents |
| --- | --- |
| `core` | Call states and decisions. Plain Kotlin, tested without a phone |
| `sarvam` | Saaras and Prism clients |
| `app` | The Android app |
| `eval` | Simulated calls and Prism checks. These use real credits |

## Known limits

- Proxy must be the default phone app, and it needs an accessibility service. Android blocks call audio for apps without one. Google Play restricts this use, so Proxy will be shared as an APK.
- The call must be on loudspeaker and unmuted while Proxy listens.
- Only one phone model has been tested.
- There is no sound or vibration yet when a person answers.
