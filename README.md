# Proxy

Proxy is an Android app that calls a helpline for you, presses through the menu, waits on hold, and calls you back to the phone when a real person answers. It uses your own phone and your own number. You do the talking.

We built it for the "Stop Procrastinating" track of the Sarvam AI Year-End Hackathon. People put off calls to customer care because of the menu and the hold music, so Proxy takes over that part.

**[Watch the demo](docs/proxy-demo.mp4)**, 86 seconds. It shows the practice call on an emulator, with a made-up helpline. **[Download the APK](https://github.com/gurnoorpannu/Proxy/releases/latest)** for Android 10 or later. You need your own Sarvam key.

| Say what you need | Proxy works through the menu | A person answers |
| --- | --- | --- |
| <img src="docs/images/request.png" width="240" alt="The request My internet is slow, the number 199 and the button Call with Proxy"> | <img src="docs/images/menu.png" width="240" alt="The practice call in Punjabi. Proxy has pressed 3 and is 93% sure"> | <img src="docs/images/person.png" width="240" alt="A bright full-screen alert with a large button that says I am here"> |

These screenshots come from an Android emulator. The middle one shows the practice call, with the app in Punjabi.

## What a call looks like

1. You type the helpline number, then say or type what you need in English or one of 10 Indian languages.
2. Proxy places the call on loudspeaker and writes down the menu as it plays.
3. When the menu pauses, Proxy presses the key that fits your request. If nothing clearly fits, it presses the option for talking to a person. If there is none, or that person costs money, it asks you.
4. Proxy waits through hold messages and adverts. You can put the phone down.
5. When a person speaks, Proxy stops listening, vibrates and fills the screen with an alert. It also plays one sentence asking the person to wait.
6. You tap **I am here** and talk. The alert screen suggests a first sentence.

After the call, Proxy shows how long it listened for you and which keys it pressed.

**Take over** stays on the call screen while Proxy works, so you can step in at any time.

## Languages

Hindi, Punjabi, Bengali, Gujarati, Kannada, Malayalam, Marathi, Odia, Tamil, Telugu and English. In each one you can use the whole app, say your request, get through a menu and have the person asked to wait.

<img src="docs/images/languages.png" width="720" alt="The call screen in Bengali, Tamil, Telugu and Marathi">

Sarvam 105B drafted the text for the eight newest languages. We checked it by translating it back to English, but native speakers have not read it yet.

## Try it without calling anyone

Tap **Start practice call** on the **Call** tab. Proxy runs a made-up helpline with recorded voices and places no phone call. Saaras and Prism still do the listening and choosing. It takes about a minute and needs only the microphone permission and a Sarvam API key.

## How it uses Sarvam

| Product | Job in Proxy |
| --- | --- |
| Saaras v4 | Writes down the call while it plays, over a live WebSocket. It also writes down your spoken request. |
| Prism | Labels each line as a menu, a hold message, a person, a request for private details or a goodbye. It tells a request for an OTP from a warning never to share one. It gives every key in the menu a probability. |
| Sarvam 105B | Shortens your spoken request to one clear sentence and writes the first sentence you can say. |
| Bulbul v4 | Speaks the sentence that asks the person to wait. It also made the practice call voices. |

[How Proxy works](docs/how-it-works.md) explains the decisions, the rules behind them and how Proxy hears a call.

## Results

We wrote 24 helpline calls with their correct answers and committed them before the first run. Prism then judged each line, using the same decision code as the app.

| | First run, 24 calls | Now, 111 calls |
| --- | --- | --- |
| Calls with no mistake | 23 | 111 |
| Right keys | 21 of 21 | 73 of 73 |
| People noticed | 10 of 10 | 27 of 27 |
| Recordings taken for a person | 1 | 0 |

The mistake was a Hindi advert that asks "Did you know?". The 87 newer calls came with later fixes and languages, and some of them failed at first. The 111 calls cover all 11 languages. These are text simulations, which are easier than a noisy phone line. [Evaluation](docs/evaluation.md) covers the method and its limits.

On a real call to Jio's 199 helpline from a Samsung Galaxy S24, Proxy pressed 3 for "my internet is slow", which was the right key. It then took noise for a person and missed the second menu. After that fix, a second call went through two menus by itself with 3 and 1, both right. At a third menu it was not sure and asked the user. We fixed that too. The next call failed after 12 seconds, because Proxy took the digits of a data balance for a menu. That is fixed as well.

**Real call with the fixes, version 0.3.1.** On 27 December 2026 Proxy got through the whole call by itself. It pressed 3, 1 and 9, waited on hold, and noticed the Jio agent 3 minutes and 12 seconds after the call connected. This is one call to one helpline, and the phone was not locked. We do not know yet whether the agent heard the "please wait" line.

## Safety

- Proxy never enters or speaks an OTP, PIN, CVV, password or card number. When the call asks for one, Proxy stops listening and calls you. It listens again only after you tap **Done, Proxy can listen**.
- Proxy places a call only when you tap the button. Emergency numbers go to your phone's own dialer.
- Call audio goes to Sarvam to be written down. Proxy never saves it. [Privacy](docs/privacy.md) lists what is sent and what stays on the phone.

## Install

You need Android 10 or later and an API key from [dashboard.sarvam.ai](https://dashboard.sarvam.ai). Follow the [setup guide](docs/setup.md).

Proxy is shared as an APK because Google Play restricts apps that use an accessibility service to hear calls.

## Build from source

You need JDK 17 and the Android SDK.

```bash
git clone https://github.com/gurnoorpannu/Proxy.git
cd Proxy
./gradlew check :app:installDebug
```

You can enter your Sarvam key in the app. To skip that step in debug builds, add this line to `local.properties`, which Git ignores:

```properties
sarvam.api.key=YOUR_KEY
```

A debug APK built this way contains your key, so do not share it. `./gradlew :app:assembleRelease` builds an APK without the key.

| Module | Contents |
| --- | --- |
| `core` | Call states and decisions, in plain Kotlin with no Android code |
| `sarvam` | Clients for the four Sarvam products |
| `app` | Screens, calling, audio capture and alerts |
| `eval` | Scripted calls and transcript replay. These spend Sarvam credits. |

## Known limits

- We have tested real calls on one phone model, with one company.
- We have tested the alert, the spoken request and the "please wait" sentence only on an emulator. We do not know yet whether the other side can hear that sentence.
- The call must stay on loudspeaker and unmuted while Proxy listens.
- Proxy must be the default phone app while you use it.
- Proxy handles menus that use keys. It cannot answer a menu that asks you to speak.
- Error messages from Sarvam appear in English. The rest of the app is in all 11 languages.
- The eight newest languages have been tested with clear computer voices, not on a real call.
