package com.proxy.core.agent

import com.proxy.core.DtmfKey
import kotlin.math.roundToInt

data class EngineConfig(
    val keyThreshold: Double = 0.7,
    val humanThreshold: Double = 0.8,
    /** Used when the line also has a greeting or an open question. */
    val humanThresholdWithCue: Double = 0.5,
    val minWordsWithoutCue: Int = 3,
    val privateThreshold: Double = 0.6,
    /** Used when the line also names an OTP, PIN, CVV, password or card number. */
    val privateThresholdWithCue: Double = 0.3,
    /** How long the other side must be quiet before a menu counts as finished. */
    val menuPauseMillis: Long = 2_500,
    /** Silence after which a menu must have turned into waiting. */
    val silenceMeansHoldMillis: Long = 20_000,
    val maxMenuVisits: Int = 3,
)

/**
 * Decides what to do on a call. It does no I/O: give it a session and an event, then carry out the actions.
 * It can press only a single key that a menu offered, so it has no way to enter a PIN, an OTP or a card number.
 */
class CallEngine(private val config: EngineConfig = EngineConfig()) {

    fun reduce(session: CallSession, event: CallEvent): Step {
        val at = event.atMillis
        return when (event) {
            is CallEvent.Dialing -> Step(session.copy(state = CallState.DIALING))
            is CallEvent.Connected -> Step(
                session.copy(state = CallState.MENU, lastSpeechAtMillis = at).log(at, "Connected"),
                listOf(CallAction.StartListening),
            )
            is CallEvent.UserHandedBack -> if (session.state == CallState.HUMAN) handedBack(session, at) else Step(session)
            is CallEvent.Ended ->
                Step(session.copy(state = CallState.ENDED).log(at, "Call ended"), listOf(CallAction.StopListening))
            else -> if (session.isListening) listen(session, event) else Step(session)
        }
    }

    private fun handedBack(session: CallSession, at: Long): Step = Step(
        session.copy(state = CallState.MENU, lines = emptyList(), verdict = null, lastSpeechAtMillis = at)
            .log(at, "You handed the call back"),
        listOf(CallAction.StartListening),
    )

    private fun listen(session: CallSession, event: CallEvent): Step {
        val at = event.atMillis
        return when (event) {
            is CallEvent.Speaking -> Step(session.copy(lastSpeechAtMillis = at))
            is CallEvent.Heard -> heard(session, event.text, at)
            is CallEvent.Judged ->
                if (event.questionId == session.question?.id) judged(session, event.verdict, at) else Step(session)
            is CallEvent.Trouble -> askUser(session, event.message, at)
            is CallEvent.UserPressed ->
                Step(afterKey(session, event.key, at).copy(needsUserReason = null).log(at, "You pressed ${event.key.char}"))
            is CallEvent.UserTookOver -> Step(
                session.copy(state = CallState.HUMAN, needsUserReason = null).log(at, "You took over"),
                listOf(CallAction.StopListening),
            )
            is CallEvent.Tick -> tick(session, at)
            else -> Step(session)
        }
    }

    private fun heard(session: CallSession, text: String, at: Long): Step {
        val words = SpokenText.words(text)
        if (words.isEmpty()) return Step(session)
        val lines = (session.lines + Line(text, SpokenText.isRepeat(words, session.heard))).takeLast(MAX_LINES)
        val menu = lines.joinToString(" ") { it.text }
        val question = Question(
            id = (session.question?.id ?: 0) + 1,
            goal = session.goal,
            lines = lines.map(Line::text),
            keys = SpokenText.offeredKeys(menu) - session.visitTo(menu)?.triedKeys.orEmpty(),
        )
        return Step(
            session.copy(
                lines = lines,
                heard = session.heard + listOf(words),
                question = question,
                verdict = null,
                lastSpeechAtMillis = at,
            ).log(at, "Heard: $text"),
            listOf(CallAction.Ask(question)),
        )
    }

    private fun judged(session: CallSession, verdict: Verdict, at: Long): Step {
        val line = session.lines.last()
        val isWaitingForUser = session.state == CallState.NEEDS_USER
        return when {
            isHuman(line, verdict) -> Step(
                session.copy(state = CallState.HUMAN, needsUserReason = null).log(at, "A person answered"),
                listOf(CallAction.StopListening, CallAction.AlertHuman),
            )
            isWaitingForUser -> Step(session)
            asksForPrivateDetails(line, verdict) ->
                askUser(session, "The call is asking for private details. Only you should enter them.", at)
            verdict.kind == LineKind.ENDING -> askUser(session, "The call sounds like it is about to end.", at)
            verdict.kind == LineKind.HOLD -> Step(session.copy(state = CallState.HOLD, lines = emptyList()))
            verdict.kind == LineKind.MENU -> answerMenu(session.copy(state = CallState.MENU, verdict = verdict), at)
            else -> Step(session)
        }
    }

    /**
     * A recording repeats itself, so a repeated line is never a person. Noise and hold music often come back as one
     * stray word, so a line that short needs a greeting or a question. A real person goes on to say more.
     */
    private fun isHuman(line: Line, verdict: Verdict): Boolean {
        if (line.isRepeat) return false
        val hasCue = SpokenText.soundsLikeAPerson(line.text)
        if (!hasCue && SpokenText.words(line.text).size < config.minWordsWithoutCue) return false
        return verdict.chanceOf(LineKind.HUMAN) >= if (hasCue) config.humanThresholdWithCue else config.humanThreshold
    }

    private fun asksForPrivateDetails(line: Line, verdict: Verdict): Boolean {
        val hasCue = SpokenText.mentionsPrivateDetails(line.text)
        return verdict.chanceOf(LineKind.PRIVATE_DETAILS) >=
            if (hasCue) config.privateThresholdWithCue else config.privateThreshold
    }

    private fun tick(session: CallSession, at: Long): Step {
        val silence = at - session.lastSpeechAtMillis
        val hasGoneQuiet = session.lines.isEmpty() && silence >= config.silenceMeansHoldMillis
        return if (session.state == CallState.MENU && hasGoneQuiet) Step(session.copy(state = CallState.HOLD))
        else answerMenu(session, at)
    }

    /** Waits for the whole menu: either a pause, or the menu starting over. */
    private fun answerMenu(session: CallSession, at: Long): Step {
        val verdict = session.verdict ?: return Step(session)
        val hasPaused = at - session.lastSpeechAtMillis >= config.menuPauseMillis
        if (session.state != CallState.MENU || !(hasPaused || session.hasMenuStartedOver)) return Step(session)

        val visit = session.visitTo(session.menuText)
        if (visit != null && visit.count + 1 >= config.maxMenuVisits) {
            return askUser(session, "The same menu keeps coming back.", at)
        }
        val (option, chance) = verdict.bestKey ?: return if (visit != null) {
            askUser(session, "The same menu came back and Proxy has tried what it offered.", at)
        } else {
            Step(session.copy(verdict = null)) // An introduction. The options come next.
        }
        return when {
            chance < config.keyThreshold || option == KeyOption.NoneFit -> askUser(
                session.log(at, "Best guess: ${describe(option)}, ${percent(chance)} sure"),
                "Proxy is not sure which key fits your request.",
                at,
            )
            option is KeyOption.Press -> Step(
                afterKey(session, option.key, at)
                    .log(at, "Pressed ${option.key.char}, ${percent(chance)} sure"),
                listOf(CallAction.Press(option.key)),
            )
            else -> Step(session.remember(emptySet()).copy(lines = emptyList(), verdict = null))
        }
    }

    private fun describe(option: KeyOption): String = when (option) {
        is KeyOption.Press -> "key ${option.key.char}"
        KeyOption.Wait -> "wait"
        KeyOption.NoneFit -> "no option fits"
    }

    private fun percent(chance: Double): String = "${(chance * 100).roundToInt()}%"

    private fun afterKey(session: CallSession, key: DtmfKey, at: Long): CallSession =
        session.remember(setOf(key)).copy(
            state = CallState.MENU,
            lines = emptyList(),
            verdict = null,
            question = session.question?.copy(id = session.question.id + 1), // Drops answers about the old menu.
            lastSpeechAtMillis = at,
        )

    private fun askUser(session: CallSession, reason: String, at: Long): Step {
        if (session.state == CallState.NEEDS_USER) return Step(session)
        return Step(
            session.copy(state = CallState.NEEDS_USER, needsUserReason = reason, verdict = null).log(at, reason),
            listOf(CallAction.AskUser(reason)),
        )
    }

    private val CallSession.isListening: Boolean
        get() = state == CallState.MENU || state == CallState.HOLD || state == CallState.NEEDS_USER

    private val CallSession.menuText: String get() = lines.joinToString(" ") { it.text }

    private val CallSession.hasMenuStartedOver: Boolean
        get() = lines.size > 1 && SpokenText.isRepeat(
            SpokenText.words(lines.last().text), lines.dropLast(1).map { SpokenText.words(it.text) },
        )

    private fun CallSession.visitTo(menu: String): MenuVisit? {
        val words = SpokenText.words(menu)
        return visits.firstOrNull { SpokenText.isSameMenu(words, it.words) }
    }

    private fun CallSession.remember(keys: Set<DtmfKey>): CallSession {
        if (lines.isEmpty()) return this
        val visit = visitTo(menuText) ?: MenuVisit(SpokenText.words(menuText), emptySet(), 0)
        val updated = visit.copy(triedKeys = visit.triedKeys + keys, count = visit.count + 1)
        return copy(visits = visits - visit + updated)
    }

    private fun CallSession.log(at: Long, text: String): CallSession = copy(log = log + LogEntry(at, text))

    private companion object {
        const val MAX_LINES = 12
    }
}
