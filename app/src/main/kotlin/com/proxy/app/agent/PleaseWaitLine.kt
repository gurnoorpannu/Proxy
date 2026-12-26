package com.proxy.app.agent

import android.content.Context
import com.proxy.core.Language
import com.proxy.core.Pcm
import com.proxy.sarvam.BulbulVoice
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The only thing Proxy ever says on a call. It asks the person to wait while the user comes to the phone. */
private val words = mapOf(
    Language.HINDI to "नमस्ते, कृपया एक मिनट रुकिए। ग्राहक अभी फ़ोन पर आ रहे हैं।",
    Language.ENGLISH to "Hello, please hold on for a moment. The customer is coming to the phone.",
    Language.PUNJABI to "ਸਤਿ ਸ਼੍ਰੀ ਅਕਾਲ, ਕਿਰਪਾ ਕਰਕੇ ਇੱਕ ਮਿੰਟ ਰੁਕੋ। ਗਾਹਕ ਹੁਣੇ ਫ਼ੋਨ ਤੇ ਆ ਰਹੇ ਹਨ।",
)

/**
 * Returns the spoken line as samples, or null when Sarvam cannot make it now.
 * It is made once for each language and kept, so that it can play the moment a person answers.
 */
suspend fun pleaseWaitLine(context: Context, voice: BulbulVoice, language: Language): ByteArray? =
    withContext(Dispatchers.IO) {
        val file = File(context.cacheDir, "please-wait-${language.code}.wav")
        try {
            if (!file.exists()) {
                val fresh = File(context.cacheDir, "${file.name}.new")
                fresh.writeBytes(voice.speak(words.getValue(language), language))
                fresh.renameTo(file)
            }
            Pcm.fromWav(file.readBytes())
        } catch (_: IOException) {
            null
        }
    }
