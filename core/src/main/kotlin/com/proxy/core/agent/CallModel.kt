package com.proxy.core.agent

import com.proxy.core.DtmfKey
import com.proxy.core.Language

enum class CallState { IDLE, DIALING, MENU, HOLD, HUMAN, NEEDS_USER, ENDED }

data class Goal(val request: String, val language: Language)

/** One finished sentence from the other side. [isRepeat] means the same words came earlier in this call. */
data class Line(val text: String, val isRepeat: Boolean)

/** A menu Proxy already answered, so it can tell when the call goes in circles. */
data class MenuVisit(val words: Set<String>, val triedKeys: Set<DtmfKey>, val count: Int)

/** Why Proxy stopped and asked the user to press a key. */
sealed interface Reason {
    data object PrivateDetails : Reason
    data object SameMenuAgain : Reason
    data object NothingLeftToTry : Reason
    data object NotSure : Reason
    data object CostsMoney : Reason
    data class Trouble(val message: String) : Reason
}

/** Something that happened on the call. The app turns it into words in the user's language. */
sealed interface Note {
    data object Connected : Note
    data class Heard(val text: String) : Note
    data class Pressed(val key: DtmfKey, val chance: Double) : Note
    data class BestGuess(val option: KeyOption, val chance: Double) : Note
    data class NeedsUser(val reason: Reason) : Note
    data class UserPressed(val key: DtmfKey) : Note
    data object PersonAnswered : Note
    data object UserTookOver : Note
    data object UserHandedBack : Note
    data object Ended : Note
}

data class LogEntry(val atMillis: Long, val note: Note)

data class CallSession(
    val goal: Goal,
    val state: CallState = CallState.IDLE,
    val lines: List<Line> = emptyList(),
    val heard: List<Set<String>> = emptyList(),
    val holdMessage: String? = null,
    val question: Question? = null,
    val verdict: Verdict? = null,
    val lastSpeechAtMillis: Long = 0,
    val visits: List<MenuVisit> = emptyList(),
    val needsUser: Reason? = null,
    val log: List<LogEntry> = emptyList(),
    /** How long Proxy has listened so that the user did not have to. */
    val proxyMillis: Long = 0,
    val updatedAtMillis: Long = 0,
) {
    /** True after the call asked for private details. No audio leaves the phone until the user hands the call back. */
    val isPrivate: Boolean get() = state == CallState.NEEDS_USER && needsUser == Reason.PrivateDetails

    val isListening: Boolean
        get() = !isPrivate && (state == CallState.MENU || state == CallState.HOLD || state == CallState.NEEDS_USER)
}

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

    /** The person was a recording, or the user is done with the part only they could do. */
    data class UserHandedBack(override val atMillis: Long) : CallEvent
    data class Ended(override val atMillis: Long) : CallEvent

    /** Sent a few times a second, so that the engine can notice silence. */
    data class Tick(override val atMillis: Long) : CallEvent
}

sealed interface CallAction {
    data class Ask(val question: Question) : CallAction
    data class Press(val key: DtmfKey) : CallAction
    data class AskUser(val reason: Reason) : CallAction
    data object AlertHuman : CallAction
    data object StartListening : CallAction
    data object StopListening : CallAction
}

data class Step(val session: CallSession, val actions: List<CallAction> = emptyList())
