package com.proxy.sarvam

import java.io.IOException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.channels.trySendBlocking
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString.Companion.toByteString

sealed interface SpeechEvent {
    data object Started : SpeechEvent
    data object Ended : SpeechEvent

    /** Words so far, in the language spoken. */
    data class Partial(val text: String) : SpeechEvent
    data class Final(val text: String) : SpeechEvent
}

enum class TranscriptLanguage(internal val mode: String) { ORIGINAL("transcribe"), ENGLISH("translate") }

/** Live transcription. https://docs.sarvam.ai/api/api-guides-tutorials/speech-to-text/realtime-streaming */
class LiveSaaras(
    private val apiKey: String,
    private val finals: TranscriptLanguage,
    private val endpoint: String = "https://api.sarvam.ai/speech-to-text-realtime/ws",
) {
    /**
     * Sends [audio], 16 kHz mono 16-bit PCM in pieces of about 100 ms, until collection stops.
     * Fails with an [IOException] whose message is for the user when the connection is lost.
     */
    fun transcribe(audio: Flow<ByteArray>, keyterms: List<String> = emptyList()): Flow<SpeechEvent> = callbackFlow {
        val url = endpoint.toHttpUrl().newBuilder()
            .addQueryParameter("model", "saaras:v4")
            .addQueryParameter("language_code", "auto")
            .addQueryParameter("mode", finals.mode)
            .addQueryParameter("stream_type", "fast")
            .addQueryParameter("encoding", "linear16")
            .addQueryParameter("sample_rate", "16000")
            .addQueryParameter("silence_duration_ms", SENTENCE_GAP_MILLIS.toString())
            .apply {
                if (keyterms.isNotEmpty()) {
                    addQueryParameter("keyterms", JsonArray(keyterms.map(::JsonPrimitive)).toString())
                }
            }
            .build()
        val listener = object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    parse(text)?.let { trySendBlocking(it) }
                } catch (e: IOException) {
                    close(e)
                }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                close(IOException("Sarvam closed the live connection ($code)."))
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                val message = response?.let { explainFailure(it.code, "") } ?: "Lost the connection to Sarvam."
                close(IOException(message, t))
            }
        }
        val socket = sarvamHttp.newWebSocket(
            Request.Builder().url(url).header(API_KEY_HEADER, apiKey).build(), listener,
        )
        launch { audio.collect { socket.send(it.toByteString()) } }
        awaitClose {
            socket.send("""{"event":"end"}""")
            socket.close(NORMAL_CLOSE, null)
        }
    }

    private fun parse(message: String): SpeechEvent? {
        val json = parseObject(message)
        val text = json.string("text").orEmpty()
        return when (json.string("event")) {
            "vad.speech_start" -> SpeechEvent.Started
            "vad.speech_end" -> SpeechEvent.Ended
            "transcript.partial" -> SpeechEvent.Partial(text)
            "transcript.final" -> SpeechEvent.Final(text)
            "error" ->
                if (json.string("is_fatal") == "false") null
                else throw IOException("Sarvam stopped listening: ${json.string("message") ?: json.string("code")}")
            else -> null
        }
    }

    private companion object {
        /** Menus pause briefly between options. A short gap gives one line per option. */
        const val SENTENCE_GAP_MILLIS = 600
        const val NORMAL_CLOSE = 1000
    }
}
