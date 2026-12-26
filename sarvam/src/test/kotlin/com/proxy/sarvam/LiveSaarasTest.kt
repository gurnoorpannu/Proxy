package com.proxy.sarvam

import com.proxy.core.agent.SpeechEvent
import java.io.IOException
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class LiveSaarasTest {
    private val server = MockWebServer()
    private val received = LinkedBlockingQueue<ByteString>()
    private val audio = flow {
        emit(byteArrayOf(1, 2, 3, 4))
        awaitCancellation()
    }

    @Before
    fun start() = server.start()

    @After
    fun stop() = server.close()

    @Test
    fun `streams raw audio and reads speech events`() = runBlocking {
        serve(
            """{"event":"session.begin"}""",
            """{"event":"vad.speech_start"}""",
            """{"event":"transcript.partial","text":"कार्ड"}""",
            """{"event":"vad.speech_end"}""",
            """{"event":"error","code":"invalid_config","is_fatal":false,"message":"ignored"}""",
            """{"event":"transcript.final","utterance_idx":0,"text":"To block a card, press 2.","language":"hi-IN"}""",
        )
        val events = withTimeout(5_000) { client().transcribe(audio, listOf("press 1")).take(4).toList() }
        assertEquals(
            listOf(
                SpeechEvent.Started, SpeechEvent.Partial("कार्ड"), SpeechEvent.Ended,
                SpeechEvent.Final("To block a card, press 2."),
            ),
            events,
        )
        assertArrayEquals(byteArrayOf(1, 2, 3, 4), received.poll(5, TimeUnit.SECONDS)!!.toByteArray())

        val request = server.takeRequest()
        assertEquals("test-key", request.headers["api-subscription-key"])
        val url = request.url
        assertEquals("saaras:v4", url.queryParameter("model"))
        assertEquals("auto", url.queryParameter("language_code"))
        assertEquals("translate", url.queryParameter("mode"))
        assertEquals("16000", url.queryParameter("sample_rate"))
        assertEquals("""["press 1"]""", url.queryParameter("keyterms"))
    }

    @Test
    fun `a fatal error ends the stream with its message`() {
        serve("""{"event":"error","code":"invalid_subscription_key","is_fatal":true,"message":"Bad key"}""")
        val error = assertThrows(IOException::class.java) { collectAll() }
        assertTrue(error.message, error.message!!.contains("Bad key"))
    }

    @Test
    fun `a refused connection is reported`() {
        server.enqueue(MockResponse(code = 403))
        val error = assertThrows(IOException::class.java) { collectAll() }
        assertEquals("Sarvam rejected the API key.", error.message)
    }

    private fun collectAll() = runBlocking { withTimeout(5_000) { client().transcribe(audio).toList() } }

    private fun client() = LiveSaaras("test-key", TranscriptLanguage.ENGLISH, server.url("/ws").toString())

    private fun serve(vararg messages: String) = server.enqueue(
        MockResponse.Builder().webSocketUpgrade(object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: okhttp3.Response) {
                messages.forEach(webSocket::send)
            }

            override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                received += bytes
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(code, reason)
            }
        }).build(),
    )
}
