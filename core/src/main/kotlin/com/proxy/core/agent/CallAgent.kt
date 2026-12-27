package com.proxy.core.agent

import com.proxy.core.DtmfKey
import java.io.IOException
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class PhoneStatus { DIALING, CONNECTED, ENDED }

interface Phone {
    val status: Flow<PhoneStatus>

    /** Called each time before listening starts. */
    fun prepareToListen()

    fun press(key: DtmfKey)

    /** A person is on the line and is waiting for the user. */
    fun personAnswered()

    fun needsUser(reason: Reason)
}

data class AgentView(val session: CallSession, val partial: String = "")

/** Runs one call: feeds events to [CallEngine] one at a time and carries out its actions. */
class CallAgent(
    goal: Goal,
    private val phone: Phone,
    private val listen: () -> Flow<SpeechEvent>,
    private val judge: suspend (Question) -> Verdict,
    private val clock: () -> Long,
    private val engine: CallEngine = CallEngine(),
) {
    private val inbox = Channel<CallEvent>(Channel.UNLIMITED)
    private val _view = MutableStateFlow(AgentView(CallSession(goal)))
    val view: StateFlow<AgentView> = _view.asStateFlow()

    fun press(key: DtmfKey) {
        phone.press(key)
        inbox.trySend(CallEvent.UserPressed(key, clock()))
    }

    fun takeOver() {
        inbox.trySend(CallEvent.UserTookOver(clock()))
    }

    fun handBack() {
        inbox.trySend(CallEvent.UserHandedBack(clock()))
    }

    /** Returns when the call has ended. */
    suspend fun run() = coroutineScope {
        launch { phone.status.collect { inbox.send(it.toEvent()) } }
        launch {
            while (isActive) {
                delay(TICK_MILLIS)
                inbox.send(CallEvent.Tick(clock()))
            }
        }
        var listening: Job? = null
        var judging: Job? = null
        for (event in inbox) {
            val step = engine.reduce(_view.value.session, event)
            _view.update { it.copy(session = step.session) }
            step.actions.forEach { action ->
                when (action) {
                    is CallAction.Ask -> {
                        judging?.cancel()
                        judging = launch { inbox.send(answer(action.question)) }
                    }
                    is CallAction.Press -> phone.press(action.key)
                    CallAction.StartListening -> {
                        phone.prepareToListen()
                        listening?.cancel()
                        listening = launch { keepListening() }
                    }
                    CallAction.StopListening -> {
                        listening?.cancel()
                        judging?.cancel()
                        _view.update { it.copy(partial = "") }
                    }
                    is CallAction.AskUser -> phone.needsUser(action.reason)
                    CallAction.AlertHuman -> phone.personAnswered()
                }
            }
            if (step.session.state == CallState.ENDED) break
        }
        coroutineContext.cancelChildren()
    }

    private suspend fun answer(question: Question): CallEvent = try {
        val verdict = judge(question)
        CallEvent.Judged(question.id, verdict, clock())
    } catch (e: IOException) {
        CallEvent.Trouble(e.message ?: "Could not reach Sarvam.", clock())
    }

    /** A dropped connection is normal on a long hold, so it reconnects before it bothers the user. */
    private suspend fun keepListening() {
        var failures = 0
        while (true) {
            try {
                listen().collect {
                    failures = 0
                    hear(it)
                }
                return
            } catch (e: IOException) {
                if (++failures > MAX_RECONNECTS) {
                    inbox.send(CallEvent.Trouble(e.message ?: "Lost the connection to Sarvam.", clock()))
                    failures = 0
                }
                delay(RECONNECT_MILLIS * failures.coerceAtLeast(1))
            }
        }
    }

    private suspend fun hear(event: SpeechEvent) {
        when (event) {
            SpeechEvent.Started, SpeechEvent.Ended -> inbox.send(CallEvent.Speaking(clock()))
            is SpeechEvent.Partial -> {
                _view.update { it.copy(partial = event.text) }
                inbox.send(CallEvent.Speaking(clock()))
            }
            is SpeechEvent.Final -> {
                _view.update { it.copy(partial = "") }
                inbox.send(CallEvent.Heard(event.text, clock()))
            }
        }
    }

    private fun PhoneStatus.toEvent(): CallEvent = when (this) {
        PhoneStatus.DIALING -> CallEvent.Dialing(clock())
        PhoneStatus.CONNECTED -> CallEvent.Connected(clock())
        PhoneStatus.ENDED -> CallEvent.Ended(clock())
    }

    private companion object {
        const val TICK_MILLIS = 250L
        const val MAX_RECONNECTS = 3
        const val RECONNECT_MILLIS = 1_000L
    }
}
