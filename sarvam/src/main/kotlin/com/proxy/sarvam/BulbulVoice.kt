package com.proxy.sarvam

import com.proxy.core.Language
import com.proxy.core.Pcm
import java.io.IOException
import java.util.Base64
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Speaks a sentence with Sarvam Bulbul. https://docs.sarvam.ai/api-reference/text-to-speech/convert */
class BulbulVoice(
    private val apiKey: String,
    private val endpoint: String = "https://api.sarvam.ai/text-to-speech",
) {
    /** Returns a 16 kHz mono WAV file. @throws IOException with a message for the user when there is no audio. */
    suspend fun speak(text: String, language: Language): ByteArray {
        val request = buildJsonObject {
            put("model", "bulbul:v4-flash")
            put("text", text)
            put("language_code", language.code)
            put("speaker", speakers.getValue(language))
            put("speech_sample_rate", Pcm.SAMPLE_RATE)
        }
        val reply = parseObject(postJson(endpoint, apiKey, request).orThrow())
        val audio = (reply?.get("audios") as? JsonArray)?.firstOrNull() as? JsonPrimitive
            ?: throw IOException("Sarvam Bulbul sent a reply without audio.")
        return Base64.getDecoder().decode(audio.content)
    }

    private companion object {
        val speakers = mapOf(
            Language.HINDI to "kavya_hi_conversational",
            Language.ENGLISH to "simran_en_customer",
            Language.PUNJABI to "anand_pa_conversation",
            Language.BENGALI to "roopa_bn_conversational",
            Language.GUJARATI to "pooja_gu_customer",
            Language.KANNADA to "sahana_kn_customer",
            Language.MALAYALAM to "sreejith_ml_customer",
            Language.MARATHI to "ishita_mr_conversational",
            Language.ODIA to "snigdha_or_customer",
            Language.TAMIL to "nila_ta_customer",
            Language.TELUGU to "bindu_te_customer",
        )
    }
}
