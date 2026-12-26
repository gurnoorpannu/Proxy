package com.proxy.core.agent

/** What live transcription reports. */
sealed interface SpeechEvent {
    data object Started : SpeechEvent
    data object Ended : SpeechEvent

    /** Words so far. They can still change. */
    data class Partial(val text: String) : SpeechEvent
    data class Final(val text: String) : SpeechEvent
}
