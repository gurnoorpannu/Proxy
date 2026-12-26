package com.proxy.app.speech

import com.proxy.core.Transcription
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/** https://docs.sarvam.ai/api-reference/speech-to-text/transcribe */
class SaarasClient(
    private val apiKey: String,
    private val endpoint: HttpUrl = "https://api.sarvam.ai/speech-to-text".toHttpUrl(),
) {
    private val http = OkHttpClient.Builder().readTimeout(60, TimeUnit.SECONDS).build()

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
            .header("api-subscription-key", apiKey)
            .post(body)
            .build()
        try {
            http.newCall(request).execute().use { Transcription.parse(it.code, it.body.string()) }
        } catch (e: IOException) {
            Transcription.Failure("Could not reach Sarvam: ${e.message}")
        }
    }

    companion object {
        const val MAX_CLIP_MILLIS = 30_000L
    }
}
