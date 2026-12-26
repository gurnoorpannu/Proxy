# Phone test, Milestone 1

This test answers three questions. Does Proxy press the right key by itself? Does it notice hold messages and a real person? Does it still hear with the screen locked?

Proxy sends the call audio to Sarvam to turn it into text. It does not save the audio. A five-minute call costs about 2.50 rupees of Sarvam credit.

## Install

1. Connect the phone by USB.
2. Build and install:

   ```bash
   JAVA_HOME=/opt/homebrew/opt/openjdk@17 ./gradlew :app:installDebug
   ```

3. Open Proxy. All three steps on **Setup** must say **Done**.

## Call 1: the menu

4. On **Dial**, enter a helpline number from the company's official site. Do not use a bank for this test.
5. Type what you need, such as "recharge problem", and choose the menu language.
6. Turn the call volume to maximum and tap **Call with Proxy**. Stay silent.
7. Do not press any key. Watch the log on the card. It shows what Proxy heard, the key it pressed and how sure it was.
8. If the card says **Proxy needs you**, press the key yourself. Proxy carries on after that.
9. If a person answers, check that the card says **Your turn to talk**. Say that you called by mistake, thank them and hang up.

## Call 2: the locked screen

10. Call again. As soon as the card says **Listening to the menu**, lock the screen for 20 seconds.
11. Unlock it. Check whether the log has lines from the time the screen was locked.

## Report back

12. Which keys did it press, and were they right?
13. Did it ask for you when it should have? Did it miss a person, or call a recording a person?
14. Did it hear anything while the screen was locked?
15. A screenshot of the card helps.

If the card says "Proxy cannot hear the call", unmute the call and check step 3.
