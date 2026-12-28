# Proxy

Android app that calls a helpline from the user's own phone, presses through the menu, waits on hold, and alerts the user when a real person answers. The user does the talking. Built for the Sarvam AI Year-End Hackathon, "Stop Procrastinating" track. Submissions close 12 AM IST, 30 December 2026.

## Status

Milestone 0 passed on a real phone. Milestone 1 pressed the right key by itself on a real call. On 27 December version 0.3.1 got through a whole real Jio call with 3, 1 and 9 and noticed the agent. Milestone 2 is built and checked on the emulator. On the phone the practice call and the human alert have run. The locked-screen alert, whether the other side hears the "please wait" line, and a spoken request are untested there. Milestone 3 lacks a real-call video. The APK is published as GitHub release v0.3.1. Version 0.4.0 has a new look, checked on the emulator only and not yet released. Next real call: `docs/phone-test.md`.

Added 27 December 2026, emulator and real Sarvam, not a phone:

- 11 languages in the app, the word lists, the "please wait" line and the scripted calls. First run of the 16 new calls 15 of 16, after the fix 52 of 52. No native speaker has checked the eight new translations.
- A call that asks for an OTP or PIN now closes the microphone until the user taps "Done, Proxy can listen". Checked on the emulator: closed 7 s after the request began, no digits in the log.
- `docs/proxy-demo.mp4` shows the practice call and says it is a simulation.

Milestones 2 and 3 evidence, 26 December 2026, emulator and real Sarvam, not a phone:

- 32 scripted calls: first run 23 of 24 with one false alarm, after the fix 32 of 32. Details in `docs/evaluation.md`.
- Practice call: pressed 3 and 1, waited through two holds, noticed the person. Also in Punjabi with large text.
- Full call with a PIN-locked screen: the full-screen alert woke it, and the vibration stopped at "I am here".
- Spoken Hindi request became text and set the call language. It failed once when the test fed sound too early, so retry it on a phone.
- Key entry: a wrong key is refused with a message. A right key has not been typed into the release build.
- The release APK does not contain the key. It is signed with the debug key, so it can update a debug build.

Milestone 1 evidence so far, 26 December 2026:

- Simulated call, made-up audio with Mac voices, real Saaras and Prism: pressed 1 for Hindi, pressed 2 for card block, waited through hold, noticed the agent. Run it with `./gradlew :eval:simulateCall --args="file.wav 'request' Hindi"`.
- Prism on 16 made-up examples: 16 of 16 kinds and 6 of 6 keys right, in both the original language and English. Proxy uses the original, which keeps the caller's words and needs no translation. Run it with `./gradlew :eval:run`.
- Android 17 emulator: capture allowed during a call, released on take over and hang-up, blocked audio explained to the user, 112 goes to the system dialer without starting the agent.
- Real app on the emulator, with a spoken copy of the Jio Punjabi menu fed into its microphone: pressed 3 for slow internet, 6 for a lost SIM on a noisy line with the screen locked, waited through two hold messages and noticed the person. Asked the user for "talk to customer care", which has no option. These voices are synthetic, so a real call is still needed.
- Found that way and fixed: a sentence written down in pieces counted as silence, so Proxy could decide in the middle of a menu. A pause is now the time since the last sign of speech.

Real phone results, Samsung Galaxy S24 (SM-S921E), Android 17, 26 December 2026:

- Confirmed by the user, 27 December 2026, version 0.2.0: the practice call went well on the phone. It places no phone call, so the locked-screen alert and the "please wait" line still need a real call.
- Read from the app's log, fourth call to Jio 199, 27 December 2026: pressed 3 (92%) and 1 (93%), both right. The third menu had only repeat, back, main menu and an advisor on 9. Proxy gave 9 43% and asked the user, who took over. Now, when no option clearly fits, Proxy presses the one for a person at 80% or more. Replaying that call gives 3, 1, 9. The first version of this rule also pressed paid lines, found by calls written to fool it. Now a charge always goes to the user. Passed in the sixth call.
- Read from the app's log, fifth call, 27 December 2026: 12 s in, Proxy took the digits of the data balance for a menu, asked the user, and would have ignored the real menu. Now it waits 8 s until something was said about pressing a key, and it keeps following the menu after it asks. Reproduced with sound before the fix, passes after it. 111 of 111 scripted calls. Passed in the sixth call.
- Sixth call to Jio 199, version 0.3.1, 27 December 2026. Confirmed by the user: it pressed the keys. Read from the app's log: waited through the balance, pressed 3 (81%), 1 (96%) and 9 (85%), waited on hold, noticed the agent at 3:12. Read from the phone's log: it vibrated and played the "please wait" line until the user stopped it 15 s later. The screen was on.
- Confirmed by the user: speech recorded during a call on loudspeaker is clear.
- Measured: muting the call turned the recording into exact zeros. Proxy must listen unmuted.
- Confirmed by the user: pressing 1 on Jio's 199 menu switched it to Punjabi.
- Measured, Milestone 1, two calls to Jio 199: Android did not silence capture, also with the screen off for 70 s, and Saaras wrote down the whole Punjabi menu. Whether words were heard while it was locked is not confirmed.
- Confirmed by the user, third call: Proxy pressed 3 for "my internet is slow" on the real Jio 199 menu, 90% sure.
- Same call: noise after the key became the single word "हाँ।", Prism called it a person, and Proxy stopped listening before the second menu. Now a line under 3 words needs a greeting or a question to count as a person, and the user can hand the call back. Checked in the real app on the emulator with two menus, two holds and a person. Not yet retested on the phone.
- Four of eight stray words tried, such as "Thank you", made Prism say the call was ending, and Proxy stopped to ask the user. An ending line no longer stops Proxy. Checked in the real app on the emulator with two stray words between two menus: pressed 3, then 1, waited, noticed the person.
- Proxy pressed no key in the first two calls. For "recharge problem" it was not sure and asked the user. Replaying the transcripts showed a real bug: "my internet is slow" gave key 2 at 93%, and the right key is 3. Saaras puts a full stop between a Hindi or Punjabi option and its key. `SpokenText.menuRows` repairs that. After the fix, both transcripts give the right key for all requests that have a clear option. Run `./gradlew :eval:replay --args="eval/transcripts/jio-punjabi.txt Punjabi 'my internet is slow'"`.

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
- Automated tests use mocks. The user has about 1,600 Sarvam credits (26 December 2026), so ask before spending many.
- Read the current Sarvam docs before writing each integration.
- Check the licence before reusing any call recorder's code.
- Small commits with clear messages. No AI co-author or attribution lines.

## Build

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk@17
./gradlew check :app:assembleDebug
```

## Facts worth keeping

- Look, from version 0.4.0: pine (`primaryContainer`) is Proxy at work, marigold (`tertiaryContainer`) only ever means that it is the user's turn. `QueueDots` shows what Proxy is doing. Shared parts are in `ui/Parts.kt`. No letter spacing, because it opens gaps in Hindi, Punjabi and Bengali.
- End call stays outside the scrolling part of the call screen, so that large text cannot push it away.
- Jio reads out the data balance before the menu, slowly and with pauses. Saaras may write Punjabi in English letters, so word lists need both scripts.
- Scripted calls hide timing. After a change to pauses, also run `:eval:simulateCall` with sound.
- Prism needs the last hold message to tell an advert from a person. `Question.holdMessage` carries it.
- App text lives in `values` and ten `values-xx` folders. Change all of them together.
- A new language needs `Language`, `speakers`, `PleaseWaitLine`, `Languages.kt`, `locales_config.xml`, `values-xx` and the word lists in `SpokenText`. Odia is `od-IN` for Sarvam and `or` for Android.
- Prism takes 0 for an operator even where 0 repeats the menu. The person question tells it to go by the words. Keep the zero calls in `eval/calls.txt`.
- Prism gets a separate question for charges too. As one more answer to the person question, it missed Hindi, Punjabi and Tamil charges named after the key.
- Prism gets a separate question for private details. Putting it in the main question caused a false alarm on an advert.
- AOSP `AudioPolicyService::updateUidStates_l` silences capture during a call unless the app has an enabled accessibility service, is top or in a foreground service, and records with `VOICE_RECOGNITION`. Read in `main` and Android 14 to 16. Phone makers can change it.
- On the Android 17 emulator, capture during a call was allowed with the accessibility service on and silenced with it off. Muting the call gave exact zeros there, so assume that listening needs an unmuted call.
- `uiautomator dump` suspends other accessibility services. Do not use it while testing capture.
- Compose is pinned to 2026.09.00 because later releases need Android SDK 37.1.
- Silenced capture returns exact zeros, so all-zero audio means the system blocked it.
- Android does not let a microphone foreground service start from the background. Start capture from a tap.
- Saaras live: `language_code=auto`, raw binary PCM frames. The language of each final can vary between lines.
- After any change to the Prism request, rerun `:eval:run` and `:eval:replay`. Naming a state field "menu" once cut line recognition from 16 to 14 of 16.
- Prism has a per-minute request limit on this plan. Send evaluation requests one at a time.
- Set thresholds on Prism `probabilities`, not on `confidence`.
- Feed sound to the emulator microphone with its gRPC `injectAudio`. Start it with `-grpc 8554 -grpc-use-token`; without the token the port is open to the network.
- Keep `injectAudio` running while the app can reopen the microphone. Closing it first crashed the emulator.
- End emulator calls with `input keyevent 6`. `gsm cancel` does not end them.
- Saaras REST: multipart `file`, `model=saaras:v4`, `language_code=unknown` for auto-detect, 30 s at most, 0.49 rupees a minute. A bad key returns 403.
