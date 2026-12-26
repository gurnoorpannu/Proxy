package com.proxy.sarvam

import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/** https://docs.sarvam.ai/api-reference/speech-to-text/transcribe */
class SaarasClient(
    private val apiKey: String,
    private val endpoint: String = "https://api.sarvam.ai/speech-to-text",
) {
    suspend fun transcribe(wav: ByteArray): Transcription = withContext(Dispatchers.IO) {
        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("model", "saaras:v4")
            .addFormDataPart("mode", "transcribe")
            .addFormDataPart("language_code", "unknown")
            .addFormDataPart("file", "clip.wav", wav.toRequestBody("audio/wav".toMediaType()))
            .build()
        val request = Request.Builder()
            .url(endpoint)
            .header(API_KEY_HEADER, apiKey)
            .post(body)
            .build()
        try {
            sarvamHttp.newCall(request).execute().use { Transcription.parse(it.code, it.body.string()) }
        } catch (e: IOException) {
            Transcription.Failure("Could not reach Sarvam: ${e.message}")
        }
    }

    companion object {
        const val MAX_CLIP_MILLIS = 30_000L
    }
}
