# Milestone 0 phone test

This test answers two questions. Can Proxy hear the other side of a call on your phone? Does a key press move the menu?

## Install

1. On the phone, turn on Developer options and USB debugging, connect the cable and accept the prompt.
2. Check that the phone is listed: `adb devices`.
3. Build and install:

   ```bash
   JAVA_HOME=/opt/homebrew/opt/openjdk@17 ./gradlew :app:installDebug
   ```

## Set up, before any call

4. Open Proxy. On **Setup**, make Proxy the phone app and allow the permissions.
5. Turn on **Proxy call listening** in Accessibility. Android's warning mentions full control. Proxy asks for no screen access. If the switch is greyed out, use **Open app info**, tap the three dots, then **Allow restricted settings**.
6. All three steps should say **Done**.
7. Tap **Check the microphone without a call**, speak for 5 seconds, then **Stop and save**. Expect "Unmuted: sound present". If this fails, stop here and report it.

## Test call

Use a helpline number that you typed yourself from the company's official site.

8. On **Dial**, enter the number and tap **Call**. Choose a SIM if asked.
9. Turn on **Loudspeaker** and set the volume to maximum.
10. Tap **Record this call**. Stay silent so that the recording holds only the menu.
11. Listen for 20 seconds. Then press a key that the menu offers and note whether the menu moved.
12. Tap **Mute me**, wait 10 seconds while the menu speaks, then unmute.
13. Lock the screen for 10 seconds, then unlock it.
14. Tap **End call**. The recording saves itself.

## Check the result

15. On **Recordings**, tap **Play**. Judge by ear whether the words are clear.
16. Move the slider to a part with speech and tap **Send ... to Saaras**. This uploads that clip to Sarvam and costs at most 0.25 rupees.

## Report back

17. Phone model and Android version.
18. Is the menu speech clear: yes, faint or silent?
19. Did the key press move the menu?
20. The report text shown on the recording, and the Saaras text. The report does not contain the phone number.

You can also copy the files to the laptop. Git ignores this folder.

```bash
adb pull /sdcard/Android/data/com.proxy.app/files/recordings recordings
```

## Reading the report

| Report says | Meaning |
| --- | --- |
| Unmuted `SOUND_PRESENT` and the words are clear | Capture works. |
| `BLOCKED` and "Android reported silencing: yes" | The system blocked capture. Check that step 5 says Done. |
| `BLOCKED` and "Android reported silencing: no" | The phone maker blocks it below Android's own rule. |
| `TOO_QUIET` | Capture is allowed, but the microphone hears little of the loudspeaker. Raise the volume. |
| Muted `BLOCKED` | Muting stops capture, so Proxy must stay unmuted while it listens. |

When you finish, set your usual phone app back in Settings, Apps, Default apps.
