package com.proxy.app.speech

import com.proxy.core.Transcription
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SaarasClientTest {
    private val server = MockWebServer()
    private lateinit var client: SaarasClient

    @Before
    fun start() {
        server.start()
        client = SaarasClient("test-key", server.url("/speech-to-text"))
    }

    @After
    fun stop() = server.close()

    @Test
    fun `sends the clip in the shape Sarvam documents`() = runBlocking {
        server.enqueue(MockResponse(body = """{"transcript":"press 1","language_code":"en-IN"}"""))

        assertEquals(Transcription.Success("press 1", "en-IN"), client.transcribe("RIFFdata".toByteArray()))

        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("test-key", request.headers["api-subscription-key"])
        assertTrue(request.headers["Content-Type"]!!.startsWith("multipart/form-data"))
        val body = request.body!!.utf8()
        assertTrue(body, Regex("name=\"model\"\\s+(.*\\s+)*?saaras:v4").containsMatchIn(body))
        assertTrue(body, Regex("name=\"language_code\"\\s+(.*\\s+)*?unknown").containsMatchIn(body))
        assertTrue(body, "name=\"file\"; filename=\"clip.wav\"" in body)
        assertTrue(body, "RIFFdata" in body)
    }

    @Test
    fun `reports a rejected key`() = runBlocking {
        server.enqueue(MockResponse(code = 403, body = """{"error":{"message":"Invalid key"}}"""))
        assertEquals(
            Transcription.Failure("Sarvam rejected the API key. Invalid key"),
            client.transcribe(ByteArray(4)),
        )
    }

    @Test
    fun `reports a lost connection instead of crashing`() = runBlocking {
        server.close()
        assertTrue(client.transcribe(ByteArray(4)) is Transcription.Failure)
    }
}
