# Proxy

Android app that calls a helpline from the user's own phone, presses through the menu, waits on hold, and alerts the user when a real person answers. The user does the talking. Built for the Sarvam AI Year-End Hackathon, "Stop Procrastinating" track. Submissions close 12 AM IST, 30 December 2026.

## Status

Milestone 0 passed on a real phone. Milestone 1 is built and waits for a real phone test: `docs/phone-test.md`.

Milestone 1 evidence so far, 26 December 2026:

- Simulated call, made-up audio with Mac voices, real Saaras and Prism: pressed 1 for Hindi, pressed 2 for card block, waited through hold, noticed the agent. Run it with `./gradlew :eval:simulateCall --args="file.wav 'request' Hindi"`.
- Prism on 16 made-up examples: 16 of 16 kinds and 6 of 6 keys right, in both the original language and English. Proxy uses the original, which keeps the caller's words and needs no translation. Run it with `./gradlew :eval:run`.
- Android 17 emulator: capture allowed during a call, released on take over and hang-up, blocked audio explained to the user, 112 goes to the system dialer without starting the agent.

Real phone results, Samsung Galaxy S24 (SM-S921E), Android 17, 26 December 2026:

- Confirmed by the user: speech recorded during a call on loudspeaker is clear.
- Measured: muting the call turned the recording into exact zeros. Proxy must listen unmuted.
- Confirmed by the user: pressing 1 on Jio's 199 menu switched it to Punjabi.
- Still open: capture with the screen locked.

The realme 10 Pro 5G (RMX3660, Android 15) has the app installed but has not been tested.

Milestone 0 checks on the Android 17 emulator: dialer role, outgoing and incoming calls, 112 going to the system dialer, capture during a call, WAV and report, and one Saaras clip.

## Milestones

- **0, feasibility:** dialer role, call screens, loudspeaker, tone keys, call capture, WAV, Saaras clip button. Then stop.
- **1, core loop:** state machine IDLE, DIALING, MENU, HOLD, HUMAN, NEEDS_USER, ENDED. Live Saaras, Prism decisions, loop detection.
- **2, full experience:** voice request, live call screen, human alert, Bulbul line, summary, Hindi/English/Punjabi.
- **3, proof:** replay mode, evaluation of 15+ scripted examples, README, release APK, demo script.

If time runs short, cut Milestone 2 features before reliability.

## Rules

- Kotlin, Compose, coroutines and Flow. No backend. Decision logic goes in `:core` and Sarvam clients in `:sarvam`, both without Android imports. `:eval` holds tools that spend real credits.
- Never commit the API key. Debug builds read `sarvam.api.key` from `local.properties`. Release builds take it from Settings and store it encrypted.
- Never enter or speak an OTP, PIN, CVV, password or card number. Hand over to the user.
- Never save call audio. It stays in memory. Only the Milestone 0 build, tag `milestone-0`, saved it.
- Tell the user that call audio goes to Sarvam.
- Never invent a helpline number. Link any listed number to the company's official page.
- Never place a call without a tap. Emergency numbers go to the system dialer.
- Never claim something works on a phone until the user has tested it and said so.
- Automated tests use mocks. The user has 1,000 Sarvam credits, so ask before spending many.
- Read the current Sarvam docs before writing each integration.
- Check the licence before reusing any call recorder's code.
- Small commits with clear messages. No AI co-author or attribution lines.

## Build

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk@17
./gradlew check :app:assembleDebug
```

## Facts worth keeping

- AOSP `AudioPolicyService::updateUidStates_l` silences capture during a call unless the app has an enabled accessibility service, is top or in a foreground service, and records with `VOICE_RECOGNITION`. Read in `main` and Android 14 to 16. Phone makers can change it.
- On the Android 17 emulator, capture during a call was allowed with the accessibility service on and silenced with it off. Muting the call gave exact zeros there, so assume that listening needs an unmuted call.
- `uiautomator dump` suspends other accessibility services. Do not use it while testing capture.
- Compose is pinned to 2026.09.00 because later releases need Android SDK 37.1.
- Silenced capture returns exact zeros, so all-zero audio means the system blocked it.
- Android does not let a microphone foreground service start from the background. Start capture from a tap.
- Saaras live: `language_code=auto`, raw binary PCM frames. The language of each final can vary between lines.
- Set thresholds on Prism `probabilities`, not on `confidence`.
- End emulator calls with `input keyevent 6`. `gsm cancel` does not end them.
- Saaras REST: multipart `file`, `model=saaras:v4`, `language_code=unknown` for auto-detect, 30 s at most, 0.49 rupees a minute. A bad key returns 403.
