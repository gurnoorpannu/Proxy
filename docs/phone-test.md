# Phone test

On 27 December 2026 Proxy got through a whole Jio call and noticed the agent. This test checks what that call did not. Does the alert reach you with the phone locked? Can the other side hear the "please wait" line? Does a spoken request work? Does the public APK work with a key typed in by hand?

A five-minute call costs about 2.50 rupees of Sarvam credit.

## Install

1. Connect the phone by USB and run:

   ```bash
   JAVA_HOME=/opt/homebrew/opt/openjdk@17 ./gradlew :app:installDebug
   ```

2. Open Proxy. Every step on **Setup** must say **Done**.

## The public APK, on a phone without Proxy

Judges get this version, and it does not contain a key. If the phone has a debug build, uninstall Proxy first, so that you start with no saved key.

- Install the APK from the [latest release](https://github.com/gurnoorpannu/Proxy/releases/latest).
- Finish every step on **Setup** and type your Sarvam key yourself.
- Run the practice call below.

## Practice call, no phone call placed

3. On **Call**, tap **Start practice call**. Turn the volume up.
4. It should press 3, then 1, wait, and show **A person answered** after about a minute.
5. Check that the phone vibrates and that you hear the "please wait" line. Tap **I am here**. Both must stop.

## Real call: Jio on 199

6. Tap **Say it instead**, say that your internet is slow, then tap **I am done speaking**. Check the text.
7. Choose ਪੰਜਾਬੀ, turn the call volume to maximum and tap **Call with Proxy**. Stay silent and press nothing.
8. It should press 3, then 1, then 9 for an advisor.
9. Lock the phone while it waits.
10. When the alert comes, tap **I am here**. Ask the person whether they heard a voice asking them to wait. Then say you called by mistake, thank them and hang up.

## If you film the call

- Film the screen with a second phone. Use the [demo script](demo-script.md).
- Cut or blur your phone number, the data balance that Jio reads out, and any screen with the Sarvam key.
- Mute the agent's voice and hide their name, unless they agree to be in the video.
- Say on screen where you cut the waiting time.

## Second phone, for the "please wait" line

If no person answers on 199, call a friend with **Call with Proxy**. Ask them to pick up and say "Hello, how can I help you?", and then to tell you what they heard.

## Report back

11. Which keys did it press, and were they right?
12. Did the locked phone light up and vibrate?
13. Did the other side hear the line?
14. A screenshot of **Last call** helps.

If the card says "Unmute the call so Proxy can hear it", unmute the call. If it still hears nothing, check step 3 on **Setup**.
