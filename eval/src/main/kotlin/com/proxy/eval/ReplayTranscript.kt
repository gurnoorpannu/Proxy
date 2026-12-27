package com.proxy.eval

import com.proxy.core.agent.CallAction
import com.proxy.core.agent.CallEngine
import com.proxy.core.agent.CallEvent
import com.proxy.core.agent.CallSession
import com.proxy.core.agent.Goal
import com.proxy.sarvam.PrismJudge
import java.io.File
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/** A SIMULATION. Arguments: a transcript with one line per sentence heard and a blank line for a pause, a language, then one or more requests. */
fun main(args: Array<String>) = runBlocking {
    val prism = PrismJudge(System.getenv("SARVAM_API_KEY").orEmpty().ifEmpty { error("Add sarvam.api.key to local.properties") })
    val lines = File(args[0]).readLines()
    println("SIMULATION, not a real call")
    val gate = Semaphore(1) // Faster goes over the Prism rate limit.
    args.drop(2)
        .map { request -> async { request to gate.withPermit { replay(prism, lines, Goal(request, languageNamed(args[1]))) } } }
        .awaitAll()
        .forEach { (request, report) -> println("\n$request\n$report") }
}

private suspend fun replay(prism: PrismJudge, lines: List<String>, goal: Goal): String = buildString {
    val engine = CallEngine()
    var session = CallSession(goal)
    var now = 0L

    suspend fun send(event: CallEvent) {
        val step = engine.reduce(session, event)
        session = step.session
        step.actions.forEach { action ->
            when (action) {
                is CallAction.Ask -> {
                    val verdict = prism.judge(action.question)
                    val keys = verdict.keys.entries.sortedByDescending { it.value }.take(3)
                    val person = verdict.bestPersonKey?.let { "; person: ${it.key} ${"%.2f".format(it.value)}" }.orEmpty()
                    appendLine("  ${verdict.kind} ${"%.2f".format(verdict.chanceOf(verdict.kind))}  " +
                        keys.joinToString { "${it.key} ${"%.2f".format(it.value)}" } + person + "  | ${action.question.lines.last().take(50)}")
                    send(CallEvent.Judged(action.question.id, verdict, now))
                }
                is CallAction.Press -> appendLine("  >>> KEY ${action.key.char}")
                is CallAction.AskUser -> appendLine("  >>> ASKS USER: ${action.reason}")
                CallAction.AlertHuman -> appendLine("  >>> PERSON")
                CallAction.StartListening, CallAction.StopListening -> Unit
            }
        }
    }

    send(CallEvent.Connected(now))
    for (line in lines + "") {
        now += if (line.isBlank()) 3_000 else 1_000
        send(if (line.isBlank()) CallEvent.Tick(now) else CallEvent.Heard(line, now))
    }
}
