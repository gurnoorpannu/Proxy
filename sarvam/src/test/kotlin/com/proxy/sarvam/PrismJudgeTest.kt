package com.proxy.sarvam

import com.proxy.core.DtmfKey
import com.proxy.core.Language
import com.proxy.core.agent.Goal
import com.proxy.core.agent.KeyOption
import com.proxy.core.agent.LineKind
import com.proxy.core.agent.Question
import java.io.IOException
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class PrismJudgeTest {
    private val server = MockWebServer()
    private lateinit var judge: PrismJudge
    private val question = Question(
        7, Goal("block my card", Language.HINDI), listOf("For balance press 1.", "To block a card press 2."),
        setOf(DtmfKey.ONE, DtmfKey.TWO),
    )
    private val answer = """{"model":"sarvam-prism","answers":{
        "kind":{"type":"choice","choice":"menu","confidence":0.9,"probabilities":{"menu":0.92,"hold":0.05,"human":0.03}},
        "key":{"type":"choice","choice":"press_2","confidence":0.5,"probabilities":{"press_1":0.1,"press_2":0.85,"wait":0.03,"none_fit":0.02}},
        "person":{"type":"choice","choice":"none_fit","confidence":0.5,"probabilities":{"press_1":0.04,"press_2":0.06,"none_fit":0.9}},
        "cost":{"type":"choice","choice":"costs_money","confidence":0.5,"probabilities":{"costs_money":0.7,"no_charge":0.3}}
        },"usage":{"input_tokens":300,"output_tokens":0}}"""

    @Before
    fun start() {
        server.start()
        judge = PrismJudge("test-key", server.url("/v2/systemone").toString(), retryDelayMillis = 1)
    }

    @After
    fun stop() = server.close()

    @Test
    fun `reads probabilities, not the confidence field`() = runBlocking {
        server.enqueue(MockResponse(body = answer))
        val verdict = judge.judge(question)
        assertEquals(LineKind.MENU, verdict.kind)
        assertEquals(0.92, verdict.chanceOf(LineKind.MENU), 0.0)
        assertEquals(KeyOption.Press(DtmfKey.TWO), verdict.bestKey?.key)
        assertEquals(0.85, verdict.bestKey?.value)
        assertEquals(KeyOption.NoneFit, verdict.bestPersonKey?.key)
        assertEquals(0.7, verdict.personCostsMoney, 0.0)
    }

    @Test
    fun `offers only the keys the menu named`() = runBlocking {
        server.enqueue(MockResponse(body = answer))
        judge.judge(question)
        val request = server.takeRequest()
        assertEquals("test-key", request.headers["api-subscription-key"])
        val json = parseObject(request.body!!.utf8())!!
        assertEquals("sarvam-prism", json["model"]!!.jsonPrimitive.content)
        assertEquals("To block a card press 2.", json["state"]!!.jsonObject["latest_line"]!!.jsonPrimitive.content)
        assertEquals("For balance press 1. To block a card press 2.", json["state"]!!.jsonObject["options_so_far"]!!.jsonPrimitive.content)
        val options = json["questions"]!!.jsonObject["key"]!!.jsonObject["criteria"]!!.jsonObject.keys
        assertEquals(setOf("press_1", "press_2", "wait", "none_fit"), options)
        val people = json["questions"]!!.jsonObject["person"]!!.jsonObject["criteria"]!!.jsonObject.keys
        assertEquals(setOf("press_1", "press_2", "other_matter", "none_fit"), people)
    }

    @Test
    fun `asks only what was heard when no key was named`() = runBlocking {
        server.enqueue(MockResponse(body = answer))
        judge.judge(question.copy(keys = emptySet()))
        val json = parseObject(server.takeRequest().body!!.utf8())!!
        assertEquals(setOf("kind"), json["questions"]!!.jsonObject.keys)
    }

    @Test
    fun `asks separately whether a line that mentions an OTP wants it now`() = runBlocking {
        fun reply(now: Double, secret: Double) = MockResponse(
            body = """{"answers":{"kind":{"probabilities":{"menu":0.3,"hold":0.1,"human":0.6}},
                "mention":{"probabilities":{"give_it_now":$now,"keep_it_secret":$secret,"menu_option":0.0}}}}""",
        )
        val line = question.copy(lines = listOf("Hello. Never share your OTP with anyone."), keys = emptySet())
        server.enqueue(reply(now = 0.02, secret = 0.98))
        val warning = judge.judge(line)
        assertEquals(0.02, warning.chanceOf(LineKind.PRIVATE_DETAILS), 0.001)
        assertEquals("a warning is a recording", 0.0, warning.chanceOf(LineKind.HUMAN), 0.001)
        val questions = parseObject(server.takeRequest().body!!.utf8())!!["questions"]!!.jsonObject
        assertEquals(setOf("kind", "mention"), questions.keys)
        assertTrue("private_details" !in questions["kind"]!!.jsonObject["criteria"]!!.jsonObject.keys)

        server.enqueue(reply(now = 0.9, secret = 0.05))
        assertEquals(LineKind.PRIVATE_DETAILS, judge.judge(line).kind)
    }

    @Test
    fun `tries again when Sarvam is busy`() = runBlocking {
        server.enqueue(MockResponse(code = 503))
        server.enqueue(MockResponse(code = 429))
        server.enqueue(MockResponse(body = answer))
        assertEquals(LineKind.MENU, judge.judge(question).kind)
    }

    @Test
    fun `does not retry a rejected key`() {
        server.enqueue(MockResponse(code = 403, body = """{"error":{"message":"Bad key"}}"""))
        val error = assertThrows(IOException::class.java) { runBlocking { judge.judge(question) } }
        assertEquals("Sarvam rejected the API key. Bad key", error.message)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `rejects a reply without probabilities`() {
        server.enqueue(MockResponse(body = """{"answers":{}}"""))
        val error = assertThrows(IOException::class.java) { runBlocking { judge.judge(question) } }
        assertTrue(error.message!!.contains("could not read"))
    }
}
