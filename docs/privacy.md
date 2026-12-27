# Privacy

Proxy has no server of its own. It talks only to Sarvam, with your API key.

## What goes to Sarvam

| Data | When | Product |
| --- | --- | --- |
| Call audio | From when the call connects until a person answers, the call asks for private details, you take over or the call ends | Saaras |
| Your spoken request | When you tap **Say it instead** | Saaras |
| The menu text, your request and the call language | While Proxy listens to a call | Prism |
| Your request as text | After you speak, or when a call starts with a typed request | Sarvam 105B |
| A fixed "please wait" sentence with nothing personal in it | Once for each language | Bulbul |

When the call asks for an OTP, PIN, CVV, password or card number, Proxy stops sending audio and calls you. It sends audio again only after you tap **Done, Proxy can listen**. The keys you press in between are not written into the call log.

Proxy reacts after the request is spoken, which takes a second or two. Wait for the message **Proxy has stopped listening** before you say anything private.

For other questions, such as which key to press, Proxy keeps listening so that it can carry on after you press one.

Call audio includes anything the microphone picks up in the room. Sarvam's own terms cover what it does with this data.

The person on the call may be heard for a moment before Proxy stops listening. Rules about recording and transcribing calls differ by place, so check the ones that apply to you.

## What stays on the phone

- **Sarvam key.** Encrypted with a key held in the Android Keystore.
- **"Please wait" sentence.** Saved as sound, so that it plays without a delay.
- **Last call.** The text of the call and the keys pressed stay in memory until Proxy closes.

Proxy never writes call audio or your spoken request to storage. Android backup is turned off for the app.

## What Proxy does not do

- It does not listen to calls you answer or place with **Call without Proxy**.
- It does not read your screen. Android requires the accessibility service for call audio, and Proxy ignores everything else that service offers.
- It does not enter or speak an OTP, PIN, CVV, password or card number.
- It does not place emergency calls. Those numbers open your phone's own dialer.
