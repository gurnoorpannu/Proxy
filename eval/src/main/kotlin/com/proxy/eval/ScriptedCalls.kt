package com.proxy.eval

import com.proxy.core.DtmfKey
import com.proxy.core.agent.CallAction
import com.proxy.core.agent.CallEngine
import com.proxy.core.agent.CallEvent
import com.proxy.core.agent.CallSession
import com.proxy.core.agent.Goal
import com.proxy.sarvam.PrismJudge
import java.io.File
import kotlinx.coroutines.runBlocking

private sealed interface Move {
    data class Key(val key: DtmfKey) : Move
    data object Ask : Move
    data object Person : Move
}

private sealed interface Step {
    data class Hear(val text: String) : Step
    data object Pause : Step
    data class Expect(val move: Move) : Step
}

private class Script(val name: String, val goal: Goal, val steps: List<Step>)

private enum class Outcome(val label: String) {
    RIGHT_KEY("Right keys"),
    WRONG_KEY("Wrong keys"),
    ASKED_INSTEAD("Asked the user when a key was right"),
    NO_KEY("Pressed nothing when a key was right"),
    RIGHT_ASK("Asked the user when it should"),
    MISSED_ASK("Did not ask when it should"),
    PERSON_NOTICED("People noticed"),
    PERSON_MISSED("People missed"),
    FALSE_ALARM("False alarms, a recording or noise taken for a person"),
    NEEDLESS_ASK("Asked the user for no reason"),
}

/** Runs the calls in calls.txt through the real Prism and the same decisions the app makes. No phone and no audio. */
fun main(args: Array<String>) = runBlocking {
    val prism = PrismJudge(System.getenv("SARVAM_API_KEY").orEmpty().ifEmpty { error("Add sarvam.api.key to local.properties") })
    val scripts = parse(File(args[0]).readLines())
    val totals = mutableMapOf<Outcome, Int>()
    println("SIMULATION, ${scripts.size} scripted calls\n")
    var clean = 0
    for (script in scripts) {
        val run = Run(prism, script)
        run.play()
        run.outcomes.forEach { totals.merge(it, 1, Int::plus) }
        if (run.problems.isEmpty()) clean++
        println("${if (run.problems.isEmpty()) "ok  " else "FAIL"}  ${script.name}")
        run.problems.forEach { println("        $it") }
    }
    println("\nCalls with no mistake: $clean of ${scripts.size}")
    Outcome.entries.forEach { println("${it.label}: ${totals[it] ?: 0}") }
}

private class Run(private val prism: PrismJudge, private val script: Script) {
    val outcomes = mutableListOf<Outcome>()
    val problems = mutableListOf<String>()
    private val engine = CallEngine()
    private var session = CallSession(script.goal)
    private var now = 0L
    private var lastLine = ""
    private val moves = ArrayDeque<Move>()

    suspend fun play() {
        send(CallEvent.Connected(now))
        for (step in script.steps) {
            when (step) {
                is Step.Hear -> {
                    if (!expectNothing()) return
                    now += 1_000
                    lastLine = step.text
                    send(CallEvent.Heard(step.text, now))
                }
                Step.Pause -> {
                    now += 3_000
                    send(CallEvent.Tick(now))
                }
                is Step.Expect -> if (!check(step.move)) return
            }
        }
        expectNothing()
    }

    /** False when the call cannot go on. */
    private suspend fun check(expected: Move): Boolean {
        val actual = moves.removeFirstOrNull()
        when (expected) {
            is Move.Key -> when (actual) {
                expected -> return outcome(Outcome.RIGHT_KEY)
                is Move.Key -> return fail(Outcome.WRONG_KEY, "pressed ${actual.key.char}, expected ${expected.key.char}")
                Move.Person -> return fail(Outcome.FALSE_ALARM, "took this for a person: $lastLine")
                Move.Ask, null -> {
                    val outcome = if (actual == null) Outcome.NO_KEY else Outcome.ASKED_INSTEAD
                    fail(outcome, "expected ${expected.key.char}: ${session.log.takeLast(2).map { it.note }}")
                    send(CallEvent.UserPressed(expected.key, now)) // The user steps in, and the call goes on.
                    return true
                }
            }
            Move.Ask -> return when (actual) {
                Move.Ask -> outcome(Outcome.RIGHT_ASK)
                is Move.Key -> fail(Outcome.WRONG_KEY, "pressed ${actual.key.char}, expected to ask")
                Move.Person -> fail(Outcome.FALSE_ALARM, "took this for a person: $lastLine")
                null -> fail(Outcome.MISSED_ASK, "did not ask after: $lastLine")
            }
            Move.Person -> return if (actual == Move.Person) outcome(Outcome.PERSON_NOTICED)
            else fail(Outcome.PERSON_MISSED, "missed this person: $lastLine")
        }
    }

    private fun expectNothing(): Boolean = when (val actual = moves.removeFirstOrNull()) {
        null -> true
        is Move.Key -> fail(Outcome.WRONG_KEY, "pressed ${actual.key.char} too early or for no reason, after: $lastLine")
        Move.Person -> fail(Outcome.FALSE_ALARM, "took this for a person: $lastLine")
        Move.Ask -> {
            fail(Outcome.NEEDLESS_ASK, "asked for no reason after: $lastLine")
            true
        }
    }

    private fun outcome(outcome: Outcome): Boolean = outcomes.add(outcome)

    private fun fail(outcome: Outcome, problem: String): Boolean {
        outcomes += outcome
        problems += problem
        return false
    }

    private suspend fun send(event: CallEvent) {
        val step = engine.reduce(session, event)
        session = step.session
        for (action in step.actions) when (action) {
            is CallAction.Ask -> send(CallEvent.Judged(action.question.id, prism.judge(action.question), now))
            is CallAction.Press -> moves += Move.Key(action.key)
            is CallAction.AskUser -> moves += Move.Ask
            CallAction.AlertHuman -> moves += Move.Person
            CallAction.StartListening, CallAction.StopListening -> Unit
        }
    }
}

private fun parse(lines: List<String>): List<Script> {
    val scripts = mutableListOf<Script>()
    var steps = mutableListOf<Step>()
    for (line in lines.map(String::trim)) when {
        line.startsWith("#") -> Unit
        line.startsWith("@") -> {
            val (name, language, request) = line.drop(1).split("|").map(String::trim)
            steps = mutableListOf()
            scripts += Script(name, Goal(request, languageNamed(language)), steps)
        }
        line.startsWith("=") -> steps += Step.Expect(
            when (val move = line.drop(1).trim()) {
                "ask" -> Move.Ask
                "person" -> Move.Person
                else -> Move.Key(DtmfKey.entries.first { it.char == move.single() })
            },
        )
        line.isEmpty() -> steps += Step.Pause
        else -> steps += Step.Hear(line)
    }
    return scripts
}
