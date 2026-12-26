package com.proxy.core.agent

import com.proxy.core.DtmfKey

enum class CallState { IDLE, DIALING, MENU, HOLD, HUMAN, NEEDS_USER, ENDED }

data class Goal(val request: String, val language: String)

/** One finished sentence from the other side. [isRepeat] means the same words came earlier in this call. */
data class Line(val text: String, val isRepeat: Boolean)

/** A menu Proxy already answered, so it can tell when the call goes in circles. */
data class MenuVisit(val words: Set<String>, val triedKeys: Set<DtmfKey>, val count: Int)

data class LogEntry(val atMillis: Long, val text: String)

data class CallSession(
    val goal: Goal,
    val state: CallState = CallState.IDLE,
    val lines: List<Line> = emptyList(),
    val heard: List<Set<String>> = emptyList(),
    val question: Question? = null,
    val verdict: Verdict? = null,
    val lastSpeechAtMillis: Long = 0,
    val visits: List<MenuVisit> = emptyList(),
    val needsUserReason: String? = null,
    val log: List<LogEntry> = emptyList(),
)

sealed interface CallEvent {
    val atMillis: Long

    data class Dialing(override val atMillis: Long) : CallEvent
    data class Connected(override val atMillis: Long) : CallEvent

    /** Sent all through a sentence, so that a pause is the time since the last one. */
    data class Speaking(override val atMillis: Long) : CallEvent
    data class Heard(val text: String, override val atMillis: Long) : CallEvent
    data class Judged(val questionId: Int, val verdict: Verdict, override val atMillis: Long) : CallEvent
    data class Trouble(val message: String, override val atMillis: Long) : CallEvent
    data class UserPressed(val key: DtmfKey, override val atMillis: Long) : CallEvent
    data class UserTookOver(override val atMillis: Long) : CallEvent

    /** The person was a recording, or the user is done talking for now. */
    data class UserHandedBack(override val atMillis: Long) : CallEvent
    data class Ended(override val atMillis: Long) : CallEvent

    /** Sent a few times a second, so that the engine can notice silence. */
    data class Tick(override val atMillis: Long) : CallEvent
}

sealed interface CallAction {
    data class Ask(val question: Question) : CallAction
    data class Press(val key: DtmfKey) : CallAction
    data class AskUser(val reason: String) : CallAction
    data object AlertHuman : CallAction
    data object StartListening : CallAction
    data object StopListening : CallAction
}

data class Step(val session: CallSession, val actions: List<CallAction> = emptyList())
