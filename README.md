# Proxy

Calling customer care in India means pressing through menus and then waiting on hold. People put it off for days. Proxy does that part for you, from your own phone and your own number. You do the talking.

Built for the Sarvam AI Year-End Hackathon, "Stop Procrastinating" track.

**Demo video:** to be added.

## How it works

1. Say or type what you need, in Hindi, English or Punjabi, and enter the helpline number.
2. Proxy places the call on loudspeaker and listens to the menu.
3. It waits for the whole menu, then presses the key that fits. If it is not sure, it asks you.
4. It waits through hold messages and adverts.
5. When a person answers, your phone vibrates and shows a full-screen alert, even when locked. Proxy plays a short line that asks the person to wait, and suggests what you can say first.
6. Tap **I am here**. Proxy stops listening and you talk.

That short line is the only thing Proxy ever says on a call. It never enters an OTP, PIN, CVV, password or card number. **Take over** is on the screen for as long as Proxy is working.

## Try it without calling anyone

**Start practice call** on the **Call** tab runs a made-up helpline with recorded voices. It is a simulation and places no phone call. Sarvam does the listening and choosing, as on a real call. It needs only the microphone permission and a Sarvam key, and takes about a minute.

## Sarvam products used

| Product | What it does here |
| --- | --- |
| Saaras v4 | Turns the call into text while the menu plays, and turns your spoken request into text. Detects the language by itself |
| Sarvam Prism | Decides whether a line is a menu, a hold message, a person, a request for private details or a goodbye. Chooses the key, with a probability |
| Sarvam 105B | Turns what you said into a short, clear request, and writes the first thing you can say to the person |
| Bulbul v4 | Speaks the "please wait" line in the language of the call. It also made the voices for the practice call |

Proxy presses a key only when Prism gives it at least 70%. Plain rules back Prism up. For example, a line that repeats is a recording, not a person.

## Results

In simulated calls, using the real Prism on written helpline scripts:

| | First run, 24 calls | After one fix, same 24 plus 8 new calls |
| --- | --- | --- |
| Calls with no mistake | 23 | 32 |
| Right keys | 21 of 21 | 23 of 23 |
| Wrong keys | 0 | 0 |
| People missed | 0 | 0 |
| False alarms | 1 | 0 |

The false alarm was a Hindi advert that Proxy took for a person. [The evaluation page](docs/evaluation.md) explains the fix and what these numbers do not show.

On a real call to Jio on 199, with a Samsung Galaxy S24:

- Proxy heard the whole Punjabi menu and pressed 3 for "my internet is slow", which is the network problems option.
- It then took noise for a person and missed the second menu. That is fixed, but not yet tested again on a real call.

In the real app on an Android 17 emulator, with synthetic voices:

- It got through two menus and two hold messages, then noticed the person.
- The alert woke a locked screen. The vibration stopped at **I am here**.

## Install

You need Android 10 or later and a Sarvam API key from [dashboard.sarvam.ai](https://dashboard.sarvam.ai).

Google Play restricts apps that use an accessibility service to hear calls, so Proxy is shared as an APK.

1. Install the APK and open Proxy.
2. Finish the four steps on **Setup**. Proxy checks your key with Sarvam and stores it encrypted on the phone.
3. If Android greys out the accessibility switch, tap **Open app info**, then the three dots, then **Allow restricted settings**.

## Privacy

- Your spoken request and the call audio go to Sarvam to be turned into text. Proxy never saves the audio.
- Proxy listens only on a call you start with **Call with Proxy**.
- Proxy never places a call without your tap. Emergency numbers always go to the phone's own dialer.

## Build

You need JDK 17 and the Android SDK.

1. To skip typing the key in debug builds, add it to `local.properties`. Git ignores this file.

   ```properties
   sarvam.api.key=YOUR_KEY
   ```

2. Install on a connected phone:

   ```bash
   ./gradlew :app:installDebug
   ```

Do not share a debug APK. It contains your key. `./gradlew :app:assembleRelease` makes one without it.

## Code

| Module | Contents |
| --- | --- |
| `core` | Call states and decisions. Plain Kotlin, tested without a phone |
| `sarvam` | Clients for the four Sarvam products |
| `app` | The Android app |
| `eval` | Scripted calls, transcript replay and Prism checks. These use real credits |

## Known limits

- Only one phone model has been tested on real calls, and only with one company.
- The alert, the "please wait" line and the spoken request have not been tested on a real phone yet. We do not know whether the other side can hear the line.
- Proxy must be the default phone app, and it needs an accessibility service. Android blocks call audio for apps without one.
- The call must be on loudspeaker and unmuted while Proxy listens.
- Proxy understands menus that use keys. It cannot answer a menu that asks you to speak.
- Error messages from Sarvam appear in English.
- Changing the app language inside Proxy needs Android 13 or later.
