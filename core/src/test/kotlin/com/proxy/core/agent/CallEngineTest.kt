package com.proxy.core.agent

import com.proxy.core.DtmfKey
import com.proxy.core.Language
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CallEngineTest {
    private val call = Call()

    @Test
    fun `presses the chosen key only after the whole menu has played`() {
        call.hear("For balance, press 1.", menu(DtmfKey.ONE, 0.75))
        call.pass(1_000)
        call.hear("To block your card, press 2.", menu(DtmfKey.TWO, 0.95))
        assertEquals(emptyList<DtmfKey>(), call.pressed)
        call.pass(3_000)
        assertEquals(listOf(DtmfKey.TWO), call.pressed)
        assertEquals(CallState.MENU, call.state)
    }

    @Test
    fun `does not press while someone is still speaking`() {
        call.hear("For balance, press 1.", menu(DtmfKey.ONE, 0.95))
        repeat(10) {
            call.pass(500)
            call.send { CallEvent.Speaking(it) }
        }
        assertEquals(emptyList<DtmfKey>(), call.pressed)
    }

    @Test
    fun `presses at once when the menu starts over`() {
        call.hear("To check your balance, press 1.", menu(DtmfKey.TWO, 0.4))
        call.hear("To block your card, press 2.", menu(DtmfKey.TWO, 0.95))
        call.hear("To check your balance, press 1.", menu(DtmfKey.TWO, 0.95))
        assertEquals(listOf(DtmfKey.TWO), call.pressed)
    }

    @Test
    fun `asks the user below the threshold`() {
        call.hear("For loans press 1, for cards press 2.", menu(DtmfKey.TWO, 0.69))
        call.pass(3_000)
        assertEquals(emptyList<DtmfKey>(), call.pressed)
        assertEquals(CallState.NEEDS_USER, call.state)
    }

    @Test
    fun `asks the user when no option fits`() {
        call.hear("For loans press 1, for deposits press 2.", Verdict(kinds(LineKind.MENU), mapOf(KeyOption.NoneFit to 0.9)))
        call.pass(3_000)
        assertEquals(CallState.NEEDS_USER, call.state)
    }

    @Test
    fun `asks for a person when no option clearly fits`() {
        val unsure = mapOf<KeyOption, Double>(KeyOption.Press(DtmfKey.NINE) to 0.43, KeyOption.Press(DtmfKey.ZERO) to 0.4)
        for (keys in listOf<Map<KeyOption, Double>>(unsure, mapOf(KeyOption.NoneFit to 0.9))) {
            val call = Call()
            call.hear(
                "To hear this again press 0, to talk to our advisor press 9.",
                Verdict(kinds(LineKind.MENU), keys, personKeys = mapOf(KeyOption.Press(DtmfKey.NINE) to 0.9)),
            )
            call.pass(3_000)
            assertEquals(listOf(DtmfKey.NINE), call.pressed)
            assertNull(call.session.needsUser)
        }
    }

    @Test
    fun `an option that fits comes before a person`() {
        val fits = menu(DtmfKey.TWO, 0.9).copy(personKeys = mapOf(KeyOption.Press(DtmfKey.NINE) to 0.95))
        call.hear("To block your card press 2, to talk to our advisor press 9.", fits)
        call.pass(3_000)
        assertEquals(listOf(DtmfKey.TWO), call.pressed)
    }

    @Test
    fun `asks the user when it is not clear which key leads to a person`() {
        val unclear = menu(DtmfKey.TWO, 0.4).copy(personKeys = mapOf(KeyOption.Press(DtmfKey.NINE) to 0.6))
        val nobody = menu(DtmfKey.TWO, 0.4).copy(personKeys = mapOf(KeyOption.NoneFit to 0.95))
        for (verdict in listOf(unclear, nobody)) {
            val call = Call()
            call.hear("For loans press 2, for partners press 9.", verdict)
            call.pass(3_000)
            assertEquals(emptyList<DtmfKey>(), call.pressed)
            assertEquals(CallState.NEEDS_USER, call.state)
        }
    }

    @Test
    fun `asks the user before it calls a person who costs money`() {
        val nine = KeyOption.Press(DtmfKey.NINE)
        val paid = Verdict(kinds(LineKind.MENU), personKeys = mapOf(nine to 0.95), personCostsMoney = 0.6)
        for (keys in listOf<Map<KeyOption, Double>>(mapOf(KeyOption.NoneFit to 0.9), mapOf(nine to 0.95))) {
            val call = Call()
            call.hear("To talk to our advisor press 9, at 2 rupees a minute.", paid.copy(keys = keys))
            call.pass(3_000)
            assertEquals(emptyList<DtmfKey>(), call.pressed)
            assertEquals(Reason.CostsMoney, call.session.needsUser)
        }
    }

    @Test
    fun `a charge for a person does not stop another key`() {
        val verdict = menu(DtmfKey.TWO, 0.9)
            .copy(personKeys = mapOf(KeyOption.Press(DtmfKey.NINE) to 0.95), personCostsMoney = 0.95)
        call.hear("To block your card press 2. To talk to our advisor press 9, at 2 rupees a minute.", verdict)
        call.pass(3_000)
        assertEquals(listOf(DtmfKey.TWO), call.pressed)
    }

    @Test
    fun `an introduction without keys is not a problem`() {
        call.hear("Welcome to customer care, please listen carefully.", Verdict(kinds(LineKind.MENU)))
        call.pass(3_000)
        assertEquals(CallState.MENU, call.state)
        assertNull(call.session.needsUser)
    }

    @Test
    fun `when the same menu returns it leaves out the key it already tried`() {
        val menuText = "For balance press 1, to block your card press 2."
        call.hear(menuText, menu(DtmfKey.TWO, 0.9))
        call.pass(3_000)
        call.hear(menuText, menu(DtmfKey.ONE, 0.9))
        assertEquals(setOf(DtmfKey.ONE), call.asked.last().keys)
        call.pass(3_000)
        assertEquals(listOf(DtmfKey.TWO, DtmfKey.ONE), call.pressed)
        call.hear(menuText, Verdict(kinds(LineKind.MENU)))
        call.pass(3_000)
        assertEquals(CallState.NEEDS_USER, call.state)
    }

    @Test
    fun `alerts for a person who greets the caller while on hold`() {
        call.hear("All agents are busy, please stay on the line.", Verdict(kinds(LineKind.HOLD)))
        assertEquals(CallState.HOLD, call.state)
        call.hear("Hello, my name is Rahul, how may I help you?", Verdict(kinds(LineKind.HUMAN, 0.6)))
        assertEquals(CallState.HUMAN, call.state)
        assertTrue(CallAction.AlertHuman in call.actions)
        assertTrue(CallAction.StopListening in call.actions)
    }

    @Test
    fun `an unsure human answer without a greeting is not enough`() {
        call.hear("Did you know about our new savings plan", Verdict(kinds(LineKind.HUMAN, 0.6)))
        assertFalse(CallAction.AlertHuman in call.actions)
    }

    @Test
    fun `a repeated line is a recording even if Prism calls it a person`() {
        val line = "Hello, thank you for calling, how may we help you today?"
        call.hear(line, Verdict(kinds(LineKind.HOLD)))
        call.hear(line, Verdict(kinds(LineKind.HUMAN, 0.95)))
        assertFalse(CallAction.AlertHuman in call.actions)
    }

    @Test
    fun `a stray word after a key press is not a person`() {
        // From a real call: noise after the key became one word, and Proxy missed the second menu.
        call.hear("For recharge press 1, for network problems press 3.", menu(DtmfKey.THREE, 0.9))
        call.pass(3_000)
        call.hear("हाँ।", Verdict(kinds(LineKind.HUMAN, 0.95)))
        assertEquals(CallState.MENU, call.state)
        call.hear("For slow internet press 1, for calls press 2.", menu(DtmfKey.ONE, 0.9))
        call.pass(3_000)
        assertEquals(listOf(DtmfKey.THREE, DtmfKey.ONE), call.pressed)
    }

    @Test
    fun `carries on when a line only sounds like the end of the call`() {
        // Noise often comes back as "Thank you" or "Bye".
        call.hear("धन्यवाद।", Verdict(kinds(LineKind.ENDING, 0.95)))
        call.hear("For slow internet press 1, for calls press 2.", menu(DtmfKey.ONE, 0.9))
        call.pass(3_000)
        assertEquals(listOf(DtmfKey.ONE), call.pressed)
    }

    @Test
    fun `a short hello is a person in every language`() {
        listOf("Hello.", "हैलो।", "हेलो", "ਹੈਲੋ।").forEach { hello ->
            val call = Call()
            call.hear(hello, Verdict(kinds(LineKind.HUMAN, 0.6)))
            assertEquals(hello, CallState.HUMAN, call.state)
        }
    }

    @Test
    fun `hands over when asked for private details`() {
        call.hear("Please enter your 4 digit PIN, or press 1 to go back.", Verdict(
            mapOf(LineKind.MENU to 0.65, LineKind.PRIVATE_DETAILS to 0.35), mapOf(KeyOption.Press(DtmfKey.ONE) to 0.99),
        ))
        call.pass(5_000)
        assertEquals(CallState.NEEDS_USER, call.state)
        assertEquals(emptyList<DtmfKey>(), call.pressed)
    }

    @Test
    fun `stops listening while the user gives private details`() {
        call.hear("Please say or enter your OTP.", Verdict(kinds(LineKind.PRIVATE_DETAILS)))
        assertEquals(CallAction.StopListening, call.actions[call.actions.lastIndex - 1])
        assertEquals(CallAction.AskUser(Reason.PrivateDetails), call.actions.last())
        call.pass(30_000)
        assertEquals("Proxy did not listen", 0, call.session.proxyMillis)
    }

    @Test
    fun `stops listening for private details even when it already needs the user`() {
        call.hear("For loans press 1, for cards press 2.", menu(DtmfKey.TWO, 0.5))
        call.pass(3_000)
        call.hear("Please say or enter your OTP.", Verdict(kinds(LineKind.PRIVATE_DETAILS)))
        assertEquals(Reason.PrivateDetails, call.session.needsUser)
        assertTrue(CallAction.StopListening in call.actions)
    }

    @Test
    fun `typing private details neither starts listening nor leaves the digits in the log`() {
        call.hear("Please say or enter your OTP.", Verdict(kinds(LineKind.PRIVATE_DETAILS)))
        val before = call.session.log
        listOf(DtmfKey.FOUR, DtmfKey.SEVEN, DtmfKey.ONE).forEach { key -> call.send { CallEvent.UserPressed(key, it) } }
        assertEquals(before, call.session.log)
        assertEquals(Reason.PrivateDetails, call.session.needsUser)
        assertEquals(1, call.actions.count { it == CallAction.StartListening })
    }

    @Test
    fun `listens again when the user hands the call back after private details`() {
        call.hear("Please say or enter your OTP.", Verdict(kinds(LineKind.PRIVATE_DETAILS)))
        call.send { CallEvent.UserHandedBack(it) }
        assertEquals(CallAction.StartListening, call.actions.last())
        assertNull(call.session.needsUser)
        call.hear("For balance press 1.", menu(DtmfKey.ONE, 0.9))
        call.pass(3_000)
        assertEquals(listOf(DtmfKey.ONE), call.pressed)
    }

    @Test
    fun `carries on after the user presses a key`() {
        call.hear("For loans press 1, for cards press 2.", menu(DtmfKey.TWO, 0.5))
        call.pass(3_000)
        call.send { CallEvent.UserPressed(DtmfKey.TWO, it) }
        assertEquals(CallState.MENU, call.state)
        assertNull(call.session.needsUser)
        call.hear("To block your card, press 3.", menu(DtmfKey.THREE, 0.9))
        call.pass(3_000)
        assertEquals(listOf(DtmfKey.THREE), call.pressed)
    }

    @Test
    fun `waits for the menu while a balance is read out`() {
        val noneFit = Verdict(kinds(LineKind.MENU), mapOf(KeyOption.NoneFit to 0.9))
        call.hear("Tuhada maujuda data balance 1.", noneFit)
        call.hear("4.", noneFit)
        call.pass(5_000)
        assertNull(call.session.needsUser)
        call.hear("For network problems, press 3.", menu(DtmfKey.THREE, 0.9))
        call.pass(3_000)
        assertEquals(listOf(DtmfKey.THREE), call.pressed)
    }

    @Test
    fun `still asks the user when a menu never says press`() {
        call.hear("Loans 1, deposits 2.", menu(DtmfKey.TWO, 0.4))
        call.pass(9_000)
        assertEquals(Reason.NotSure, call.session.needsUser)
    }

    @Test
    fun `carries on by itself when a clear option comes after it asked the user`() {
        call.hear("For offers, press 1.", menu(DtmfKey.ONE, 0.5))
        call.pass(6_000)
        assertEquals(CallState.NEEDS_USER, call.state)
        call.hear("For recharge, press 2.", menu(DtmfKey.TWO, 0.5))
        call.pass(6_000)
        assertEquals("asks only once", 1, call.actions.count { it is CallAction.AskUser })
        assertEquals("one guess, one question", 2, call.session.log.count { it.note is Note.BestGuess || it.note is Note.NeedsUser })
        call.hear("To block your card, press 3.", menu(DtmfKey.THREE, 0.9))
        call.pass(3_000)
        assertEquals(listOf(DtmfKey.THREE), call.pressed)
        assertEquals(CallState.MENU, call.state)
        assertNull(call.session.needsUser)
    }

    @Test
    fun `carries on by itself after trouble with the connection`() {
        call.send { CallEvent.Trouble("No internet", it) }
        assertEquals(CallState.NEEDS_USER, call.state)
        call.hear("To block your card, press 3.", menu(DtmfKey.THREE, 0.9))
        call.pass(3_000)
        assertEquals(listOf(DtmfKey.THREE), call.pressed)
    }

    @Test
    fun `leaves a charge to the user even when it had already asked`() {
        call.hear("For offers, press 1.", menu(DtmfKey.ONE, 0.5))
        call.pass(3_000)
        val nine = KeyOption.Press(DtmfKey.NINE)
        val paid = Verdict(kinds(LineKind.MENU), mapOf(nine to 0.9), personKeys = mapOf(nine to 0.9), personCostsMoney = 0.9)
        call.hear("To talk to us press 9, at 2 rupees a minute.", paid)
        call.pass(6_000)
        assertEquals(emptyList<DtmfKey>(), call.pressed)
        assertEquals(Reason.CostsMoney, call.session.needsUser)
        assertEquals(2, call.actions.count { it is CallAction.AskUser })
    }

    @Test
    fun `still notices a person while waiting for the user`() {
        call.send { CallEvent.Trouble("No internet", it) }
        call.hear("Hello, how can I help you?", Verdict(kinds(LineKind.HUMAN, 0.9)))
        assertEquals(CallState.HUMAN, call.state)
    }

    @Test
    fun `ignores an answer about an earlier line`() {
        call.hear("For balance press 1.", verdict = null)
        val stale = call.asked.last().id
        call.hear("To block your card press 2.", verdict = null)
        call.send { CallEvent.Judged(stale, menu(DtmfKey.ONE, 0.99), it) }
        call.pass(5_000)
        assertEquals(emptyList<DtmfKey>(), call.pressed)
    }

    @Test
    fun `long silence after a key means waiting`() {
        call.pass(21_000)
        assertEquals(CallState.HOLD, call.state)
    }

    @Test
    fun `does nothing more once the user takes over`() {
        call.send { CallEvent.UserTookOver(it) }
        assertTrue(CallAction.StopListening in call.actions)
        call.hear("For balance press 1.", menu(DtmfKey.ONE, 0.99))
        call.pass(5_000)
        assertEquals(listOf(CallAction.StartListening, CallAction.StopListening), call.actions)
    }

    @Test
    fun `remembers the hold message until the hold is over`() {
        call.hear("Please stay on the line.", Verdict(kinds(LineKind.HOLD)))
        call.hear("Did you know? You can now pay in our app.", Verdict(kinds(LineKind.HOLD)))
        assertEquals("Please stay on the line.", call.asked.last().holdMessage)
        call.hear("For loans press 1, for cards press 2.", menu(DtmfKey.TWO, 0.9))
        assertEquals("Did you know? You can now pay in our app.", call.asked.last().holdMessage)
        call.pass(3_000)
        call.hear("To block a card press 1.", menu(DtmfKey.ONE, 0.9))
        assertNull(call.asked.last().holdMessage)
    }

    @Test
    fun `counts only the time Proxy listened for the user`() {
        call.pass(60_000)
        call.send { CallEvent.UserTookOver(it) }
        call.pass(30_000)
        call.send { CallEvent.UserHandedBack(it) }
        call.pass(10_000)
        call.send { CallEvent.Ended(it) }
        assertEquals(70_000, call.session.proxyMillis)
    }

    /** Plays a call against the engine, with the test standing in for Prism. */
    private class Call {
        private val engine = CallEngine()
        private var now = 0L
        val actions = mutableListOf<CallAction>()
        var session = CallSession(Goal("block my card", Language.HINDI))
            private set
        val state get() = session.state
        val pressed get() = actions.filterIsInstance<CallAction.Press>().map { it.key }
        val asked get() = actions.filterIsInstance<CallAction.Ask>().map { it.question }

        init {
            send { CallEvent.Dialing(it) }
            send { CallEvent.Connected(it) }
        }

        fun send(event: (Long) -> CallEvent) {
            val step = engine.reduce(session, event(now))
            session = step.session
            actions += step.actions
        }

        fun hear(text: String, verdict: Verdict?) {
            val before = asked.size
            send { CallEvent.Heard(text, it) }
            if (verdict != null && asked.size > before) send { CallEvent.Judged(asked.last().id, verdict, it) }
        }

        fun pass(millis: Long) = repeat((millis / 250).toInt()) {
            now += 250
            send { CallEvent.Tick(it) }
        }
    }

    private fun kinds(kind: LineKind, chance: Double = 0.95) =
        mapOf(kind to chance) + (LineKind.entries - kind).associateWith { (1 - chance) / 4 }

    private fun menu(key: DtmfKey, chance: Double) =
        Verdict(kinds(LineKind.MENU), mapOf(KeyOption.Press(key) to chance, KeyOption.Wait to 1 - chance))
}
