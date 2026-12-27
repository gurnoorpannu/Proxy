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
    Language.BENGALI to "নমস্কার, দয়া করে এক মিনিট অপেক্ষা করুন। গ্রাহক এখনই ফোনে আসছেন।",
    Language.GUJARATI to "નમસ્તે, કૃપા કરીને એક મિનિટ રાહ જુઓ. ગ્રાહક હમણાં જ ફોન પર આવે છે.",
    Language.KANNADA to "ನಮಸ್ಕಾರ, ದಯವಿಟ್ಟು ಒಂದು ನಿಮಿಷ ಕಾಯಿರಿ. ಗ್ರಾಹಕರು ಈಗಲೇ ಫೋನ್‌ಗೆ ಬರುತ್ತಿದ್ದಾರೆ.",
    Language.MALAYALAM to "നമസ്കാരം, ദയവായി ഒരു മിനിറ്റ് കാത്തിരിക്കൂ. ഉപഭോക്താവ് ഇപ്പോൾ ഫോണിലേക്ക് വരുന്നുണ്ട്.",
    Language.MARATHI to "नमस्कार, कृपया एक मिनिट थांबा. ग्राहक आत्ताच फोनवर येत आहेत.",
    Language.ODIA to "ନମସ୍କାର, ଦୟାକରି ଗୋଟିଏ ମିନିଟ୍ ଅପେକ୍ଷା କରନ୍ତୁ। ଗ୍ରାହକ ଏବେ ଫୋନକୁ ଆସୁଛନ୍ତି।",
    Language.TAMIL to "வணக்கம், தயவுசெய்து ஒரு நிமிடம் காத்திருங்கள். வாடிக்கையாளர் இப்போது போனுக்கு வருகிறார்.",
    Language.TELUGU to "నమస్కారం, దయచేసి ఒక్క నిమిషం ఆగండి. కస్టమర్ ఇప్పుడే ఫోన్ దగ్గరకు వస్తున్నారు.",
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
