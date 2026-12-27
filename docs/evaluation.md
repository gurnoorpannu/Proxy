# Evaluation

Most of this page is about simulated calls. Real phone calls are listed at the end.

## Scripted calls

[eval/calls.txt](../eval/calls.txt) holds made-up helpline calls in 11 languages. Each one lists the sentences the helpline says and what Proxy must do at each point. The run uses the real Sarvam Prism and the same decision code as the app. No phone and no audio are involved.

The first 24 calls and their expected answers were committed before the first run.

| | First run, 24 calls | After one fix, same 24 plus 8 new calls |
| --- | --- | --- |
| Calls with no mistake | 23 of 24 | 32 of 32 |
| Right keys | 21 of 21 | 23 of 23 |
| Wrong keys | 0 | 0 |
| Asked the user when it should | 4 of 4 | 4 of 4 |
| People noticed | 10 of 10 | 18 of 18 |
| People missed | 0 | 0 |
| False alarms | 1 | 0 |

The false alarm was a Hindi advert on hold: "क्या आप जानते हैं? अब आप हमारे ऐप से घर बैठे बिल भर सकते हैं।" ("Did you know? You can now pay your bill from home in our app."). Proxy took it for a person.

The cause was missing context. Proxy forgot each hold message before it asked Prism about the next line. We measured Prism's "person" score for 5 adverts and 9 real openings, with and without the hold message. With it, the highest advert fell from 50% to 27%, and the lowest person rose from 65% to 86%. Proxy now keeps the last hold message.

The 8 new calls were written together with that fix, before running them.

### Private details

Later we made Proxy stop listening when a call asks for an OTP or a PIN, and added 4 more calls. Two of them play a warning such as "Never share your OTP".

| Version | Calls with no mistake |
| --- | --- |
| Before the change | 34 of 36. Both warnings counted as requests. |
| One reworded question | 35 of 36. The warnings were right, but an advert was taken for a person. |
| A separate question for private details | 36 of 36 |

### Eight more languages

We then added Bengali, Gujarati, Kannada, Malayalam, Marathi, Odia, Tamil and Telugu, with two calls each. One call goes through a menu and a hold message to a person. The other asks for an OTP or a PIN. We wrote all 16 calls before running them.

| | First run, 16 new calls | After one fix, all 52 calls |
| --- | --- | --- |
| Calls with no mistake | 15 of 16 | 52 of 52 |
| Right keys | 15 of 16 | 42 of 42 |
| Wrong keys | 0 | 0 |
| Asked the user when it should | 8 of 8 | 13 of 13 |
| People noticed | 8 of 8 | 27 of 27 |
| False alarms | 0 | 0 |

The miss was a Tamil menu. Tamil joins an ending to a spoken number, so "one" was "ஒன்றை" and Proxy did not see a key. It pressed nothing. Proxy now knows these forms in Tamil and Kannada.

To test sound as well as text, Bulbul spoke every line of these 16 calls and Saaras wrote them down. Prism then got the same result from those transcripts: 16 of 16 calls with no mistake. The voices are clear and have no line noise.

We also had Bulbul speak the "please wait" sentence in all 11 languages and gave the sound to Saaras. Saaras named the right language each time and wrote the same sentence, apart from punctuation, spelling and "1" for "one".

### When nothing fits the request

On a real call Jio's third menu offered only repeat, go back, main menu and an advisor. Proxy gave the advisor 43% and asked the user. It now presses the option for a person when no other option clearly fits.

We wrote 7 calls for this before the fix. The old version passed 6 and failed a Tamil one, and the new version passed all 7. The text of the real call showed a new mistake: on Jio's first menu, "recharge problem" made Proxy press 0, which only repeats the menu. Prism took 0 for an operator, as on many helplines. We added 5 calls where 0 repeats the menu or really is the operator.

| Version | The 12 new calls | Text of the real call |
| --- | --- | --- |
| First version of the rule | 11 of 12, one wrong key | 3, 1, 9. "Recharge problem" pressed 0, which is wrong. |
| Prism told to go by the words next to each key, and 80% needed | 12 of 12 | 3, 1, 9. "Recharge problem" asks the user. |

We then tested that rule on menus it had not seen, and wrote other menus to fool it.

| Calls | Before the rule | First version of the rule | Now |
| --- | --- | --- | --- |
| Text of the real call, four wordings of the request | 0 of 4 got past the third menu | 4 of 4 | One wording run again: 3, 1, 9 |
| 20 unseen menus in 11 languages | 16 | 20 | 20 |
| 14 menus written to fool it | 9 | 7 | 14 |
| 8 unseen menus about charges, written last | not run | not run | 8 |

The first version had a real fault. In 5 of the 14 it pressed a key for a person who costs money, and in 2 it chose a person for jobs. The version before the rule had pressed a paid line once too. Prism now gets a separate question about charges. If the person costs money, Proxy asks the user, also when that option fits the request.

We also ran two of the unseen menus as speech, in Bengali and Gujarati with added noise, through live Saaras and Prism. The version before the rule asked the user on both. The first version of the rule pressed the right key and noticed the person on both.

All 106 calls then had no mistake: 68 of 68 keys, 42 of 42 times it should ask, 27 of 27 people, no false alarms.

### A balance read out before the menu

The next real call failed after 12 seconds. Jio read out the data balance first, slowly. Proxy took its digits for menu keys, found none that fit and asked the user. It then ignored the real menu, because it only waited for the user.

The scripted calls had missed this, because none of them began with a number and a pause. Proxy now waits 8 seconds instead of 2.5 until something was said about pressing a key. After it asks the user, it keeps following the menu and presses a key when one clearly fits.

| | Before | After |
| --- | --- | --- |
| 5 new calls, two of them about carrying on after asking | 2 of 5 | 5 of 5 |
| A spoken call with a slow balance, three menus, a hold and a person, with added noise | Asked at 0:11, pressed nothing | 3, 1, 9, noticed the person |

All 111 calls then had no mistake: 73 of 73 keys, 44 of 44 times it should ask, 27 of 27 people, no false alarms.

Run it again:

```bash
./gradlew :eval:calls
```

## Single lines, original language against English

`./gradlew :eval:run` gives Prism 16 made-up lines, once in the language spoken and once in English. Both got 16 of 16 kinds and 6 of 6 keys right. Proxy uses the original language, which keeps the caller's own words and needs no translation. We had changed one question after an earlier run got 5 of 6 keys.

## What these numbers do not show

- The scripted lines are clean text. A real call adds noise, cut words and transcription mistakes.
- We wrote the calls ourselves, so they reflect the problems we thought of.
- 111 calls are few. No mistakes in 111 calls does not mean no mistakes on real ones.

## Real calls

Samsung Galaxy S24, Android 17, calling Jio on 199, 26 and 27 December 2026:

| Call | What happened |
| --- | --- |
| 1 and 2 | Heard the whole Punjabi menu but pressed nothing. For "recharge problem" Proxy was not sure and asked the user. |
| 3 | Pressed 3 for "my internet is slow", the right key. Then took noise for a person and missed the second menu. |
| 4 | Pressed 3, then 1, 92% and 93% sure, both right. At the third menu it was not sure and asked the user, who took over. No person was reached. |
| 5 | Pressed nothing. After 12 seconds it took the digits of a data balance for a menu and asked the user, who hung up after 33 seconds. |
| 6 | Version 0.3.1. Pressed 3, 1 and 9, all right, 81%, 96% and 85% sure. Waited on hold and noticed the agent. |

We have changed Proxy after each of these problems. Its text is in [eval/transcripts](../eval/transcripts), without the caller's account details. The balance in `jio-balance-first.txt` is made up.

### The call that reached a person

Times are from the moment the call connected, as in Proxy's own log.

| Time | What happened |
| --- | --- |
| 0:03 to 0:33 | Jio read out the data balance. Proxy waited. |
| 1:23 | Pressed 3, for network and internet problems |
| 2:03 | Pressed 1, for slow speed |
| 2:41 | Pressed 9, for an advisor |
| 2:57 | A recording asked the caller to stay on the line. Proxy kept waiting. |
| 3:12 | The agent greeted the caller. Proxy vibrated and played the "please wait" line. |
| 3:27 | The user stopped the alert, and hung up 2 seconds later. |

This is one call to one helpline. The phone was not locked, so the locked-screen alert is still untested on a real call. The phone played the "please wait" line, but we do not know whether the agent heard it.
