package com.proxy.sarvam

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TranscriptionTest {
    @Test
    fun `reads the transcript and language`() {
        val body = """{"request_id":"r","transcript":"हिंदी के लिए 1 दबाएं","language_code":"hi-IN","language_probability":0.98}"""
        assertEquals(Transcription.Success("हिंदी के लिए 1 दबाएं", "hi-IN"), Transcription.parse(200, body))
    }

    @Test
    fun `accepts a reply with no detected language`() {
        val body = """{"request_id":null,"transcript":"","language_code":null}"""
        assertEquals(Transcription.Success("", null), Transcription.parse(200, body))
    }

    @Test
    fun `explains a bad key and keeps the server message`() {
        val body = """{"error":{"message":"Invalid key","code":"invalid_api_key_error","request_id":"r"}}"""
        assertEquals(
            Transcription.Failure("Sarvam rejected the API key. Invalid key"),
            Transcription.parse(403, body),
        )
    }

    @Test
    fun `reads the older detail error shape`() {
        val result = Transcription.parse(400, """{"detail":"Model deprecated"}""") as Transcription.Failure
        assertTrue(result.message, result.message.endsWith("Model deprecated"))
    }

    @Test
    fun `survives bodies that are not JSON objects`() {
        listOf("", "<html>502</html>", "[]", "null").forEach {
            assertTrue(it, Transcription.parse(200, it) is Transcription.Failure)
            assertTrue(it, Transcription.parse(502, it) is Transcription.Failure)
        }
    }
}
