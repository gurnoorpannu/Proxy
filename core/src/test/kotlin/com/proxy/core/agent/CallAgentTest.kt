package com.proxy.core.agent

import com.proxy.core.DtmfKey
import com.proxy.core.Language
import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CallAgentTest {
    private val phone = FakePhone()
    private var isListening = false

    private val judge: suspend (Question) -> Verdict = { question ->
        delay(300)
        val line = question.lines.last()
        when {
            "press" in line -> Verdict(mapOf(LineKind.MENU to 0.95), question.keys.associate { KeyOption.Press(it) to 0.9 })
            "busy" in line -> Verdict(mapOf(LineKind.HOLD to 0.95))
            else -> Verdict(mapOf(LineKind.HUMAN to 0.95))
        }
    }

    @Test
    fun `goes from menu to hold to a person`() = runTest {
        val agent = agent {
            say(1_000, "To block your card, press 2.")
            say(8_000, "All our agents are busy, please wait.")
            say(60_000, "Hello, this is Rahul, how may I help?")
            awaitCancellation()
        }
        val run = launch { agent.run() }
        advanceTimeBy(100)
        assertTrue(phone.isPrepared)
        advanceTimeBy(6_000)
        assertEquals(listOf(DtmfKey.TWO), phone.pressed)
        advanceTimeBy(5_000)
        assertEquals(CallState.HOLD, agent.view.value.session.state)
        assertTrue(isListening)
        advanceTimeBy(60_000)
        assertEquals(CallState.HUMAN, agent.view.value.session.state)
        assertFalse("the microphone is released once a person answers", isListening)
        assertEquals(listOf("person"), phone.alerts)
        phone.status.value = PhoneStatus.ENDED
        advanceTimeBy(100)
        assertTrue(run.isCompleted)
    }

    @Test
    fun `waits when a new sentence starts before the last one is written down`() = runTest {
        val agent = agent {
            emit(SpeechEvent.Started)
            emit(SpeechEvent.Ended)
            emit(SpeechEvent.Started)
            emit(SpeechEvent.Final("For balance, press 1."))
            keepTalking()
            emit(SpeechEvent.Final("To block your card, press 2."))
            awaitCancellation()
        }
        val run = launch { agent.run() }
        advanceTimeBy(8_000)
        assertEquals("the menu is still playing", emptyList<DtmfKey>(), phone.pressed)
        advanceTimeBy(5_000)
        assertEquals(1, phone.pressed.size)
        run.cancel()
    }

    @Test
    fun `waits when one long sentence is written down in pieces`() = runTest {
        val agent = agent {
            emit(SpeechEvent.Started)
            emit(SpeechEvent.Final("For balance, press 1."))
            keepTalking()
            emit(SpeechEvent.Final("To block your card, press 2."))
            emit(SpeechEvent.Ended)
            awaitCancellation()
        }
        val run = launch { agent.run() }
        advanceTimeBy(8_000)
        assertEquals("the menu is still playing", emptyList<DtmfKey>(), phone.pressed)
        advanceTimeBy(5_000)
        assertEquals(1, phone.pressed.size)
        run.cancel()
    }

    @Test
    fun `taking over stops listening at once`() = runTest {
        val agent = agent { awaitCancellation() }
        val run = launch { agent.run() }
        advanceTimeBy(100)
        assertTrue(isListening)
        agent.takeOver()
        advanceTimeBy(1)
        assertFalse(isListening)
        assertEquals("the user is already there", emptyList<String>(), phone.alerts)
        run.cancel()
    }

    @Test
    fun `sends no audio while the user gives private details`() = runTest {
        val asksForOtp = Verdict(mapOf(LineKind.PRIVATE_DETAILS to 0.95))
        val agent = agent(judge = { asksForOtp }) {
            say(1_000, "Please say your OTP.")
            awaitCancellation()
        }
        val run = launch { agent.run() }
        advanceTimeBy(2_000)
        assertFalse("the microphone is released", isListening)
        assertEquals(listOf("needs user"), phone.alerts)
        agent.press(DtmfKey.FOUR)
        advanceTimeBy(30_000)
        assertEquals("the key still reaches the call", listOf(DtmfKey.FOUR), phone.pressed)
        assertFalse(isListening)
        agent.handBack()
        advanceTimeBy(100)
        assertTrue(isListening)
        run.cancel()
    }

    @Test
    fun `carries on with the menu after the user hands the call back`() = runTest {
        var connections = 0
        val agent = agent {
            if (++connections == 1) say(100, "Hello, welcome, how may we help you today?")
            else say(100, "To block your card, press 2.")
            awaitCancellation()
        }
        val run = launch { agent.run() }
        advanceTimeBy(2_000)
        assertEquals(CallState.HUMAN, agent.view.value.session.state)
        agent.handBack()
        advanceTimeBy(5_000)
        assertEquals(listOf(DtmfKey.TWO), phone.pressed)
        run.cancel()
    }

    @Test
    fun `reconnects after a dropped connection without asking the user`() = runTest {
        var connections = 0
        val agent = agent {
            if (++connections < 3) throw IOException("dropped")
            say(100, "To block your card, press 2.")
            awaitCancellation()
        }
        val run = launch { agent.run() }
        advanceTimeBy(10_000)
        assertEquals(listOf(DtmfKey.TWO), phone.pressed)
        assertNull(agent.view.value.session.needsUser)
        run.cancel()
    }

    @Test
    fun `asks the user when Sarvam stays unreachable`() = runTest {
        val agent = agent { throw IOException("Lost the connection to Sarvam.") }
        val run = launch { agent.run() }
        advanceTimeBy(20_000)
        assertEquals(Reason.Trouble("Lost the connection to Sarvam."), agent.view.value.session.needsUser)
        assertEquals(listOf("needs user"), phone.alerts)
        run.cancel()
    }

    private fun TestScope.agent(
        judge: suspend (Question) -> Verdict = this@CallAgentTest.judge,
        speech: suspend FlowCollector<SpeechEvent>.() -> Unit,
    ) = CallAgent(
        goal = Goal("block my card", Language.ENGLISH),
        phone = phone,
        listen = {
            flow {
                isListening = true
                try {
                    speech()
                } finally {
                    isListening = false
                }
            }
        },
        judge = judge,
        clock = { currentTime },
    )

    private suspend fun FlowCollector<SpeechEvent>.keepTalking() = repeat(20) {
        delay(400)
        emit(SpeechEvent.Partial("more words"))
    }

    private suspend fun FlowCollector<SpeechEvent>.say(afterMillis: Long, text: String) {
        delay(afterMillis)
        emit(SpeechEvent.Started)
        emit(SpeechEvent.Partial(text.take(5)))
        emit(SpeechEvent.Ended)
        emit(SpeechEvent.Final(text))
    }

    private class FakePhone : Phone {
        override val status = MutableStateFlow(PhoneStatus.CONNECTED)
        val pressed = mutableListOf<DtmfKey>()
        val alerts = mutableListOf<String>()
        var isPrepared = false

        override fun prepareToListen() {
            isPrepared = true
        }

        override fun press(key: DtmfKey) {
            pressed += key
        }

        override fun personAnswered() {
            alerts += "person"
        }

        override fun needsUser(reason: Reason) {
            alerts += "needs user"
        }
    }
}
