package com.proxy.sarvam

import com.proxy.core.Language
import java.io.IOException
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class CallPlannerTest {
    private val server = MockWebServer()
    private val planner by lazy { CallPlanner("test-key", server.url("/").toString()) }

    @Before fun start() = server.start()

    @After fun stop() = server.close()

    @Test
    fun `reads the plan inside the reply`() = runBlocking {
        reply("""{\"request\":\"Mera net slow hai\",\"language\":\"Hindi\",\"say_first\":\"नमस्ते, मेरा नेट धीमा है।\"}""")
        assertEquals(CallPlan("Mera net slow hai", Language.HINDI, "नमस्ते, मेरा नेट धीमा है।"), planner.plan("um net slow"))
        val request = server.takeRequest()
        assertEquals("test-key", request.headers["api-subscription-key"])
        assertTrue("um net slow" in request.body!!.utf8())
    }

    @Test
    fun `refuses a reply that is cut short or in another language`() {
        listOf("""{\"request\":\"Mera""", """{\"request\":\"x\",\"language\":\"French\",\"say_first\":\"x\"}""").forEach {
            reply(it)
            assertThrows(IOException::class.java) { runBlocking { planner.plan("net slow") } }
        }
    }

    private fun reply(content: String) =
        server.enqueue(MockResponse(body = """{"choices":[{"message":{"role":"assistant","content":"$content"}}]}"""))
}
