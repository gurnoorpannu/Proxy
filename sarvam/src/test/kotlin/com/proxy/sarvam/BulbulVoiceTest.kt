package com.proxy.sarvam

import com.proxy.core.Language
import java.io.IOException
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class BulbulVoiceTest {
    private val server = MockWebServer()
    private val url by lazy { server.url("/").toString() }

    @Before fun start() = server.start()

    @After fun stop() = server.close()

    @Test
    fun `asks for the language and decodes the audio`() = runBlocking {
        server.enqueue(MockResponse(body = """{"request_id":"r","audios":["AQID"]}"""))
        assertArrayEquals(byteArrayOf(1, 2, 3), BulbulVoice("test-key", url).speak("ਰੁਕੋ", Language.PUNJABI))
        val body = server.takeRequest().body!!.utf8()
        assertTrue(body, "\"language_code\":\"pa-IN\"" in body && "ਰੁਕੋ" in body)
    }

    @Test
    fun `explains a refusal`() {
        server.enqueue(MockResponse(code = 402, body = "{}"))
        val error = assertThrows(IOException::class.java) {
            runBlocking { BulbulVoice("test-key", url).speak("ਰੁਕੋ", Language.PUNJABI) }
        }
        assertEquals("Your Sarvam credits are used up.", error.message)
    }

    @Test
    fun `tells a good key from a bad one`() = runBlocking {
        server.enqueue(MockResponse(code = 400, body = """{"error":{"message":"'model' is required"}}"""))
        assertNull(checkApiKey("good", url))
        server.enqueue(MockResponse(code = 403, body = "{}"))
        assertEquals("Sarvam rejected the API key.", checkApiKey("bad", url))
    }
}
