package com.proxy.app.agent

import com.proxy.core.Language
import com.proxy.core.Pcm
import com.proxy.sarvam.CallPlan
import com.proxy.sarvam.CallPlanner
import com.proxy.sarvam.SaarasClient
import com.proxy.sarvam.Transcription
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.takeWhile

sealed interface VoiceResult {
    data class Understood(val plan: CallPlan) : VoiceResult
    data object NothingHeard : VoiceResult
    data object NoMicrophone : VoiceResult
    data class Failed(val message: String) : VoiceResult
}

/** Records until [isRecording] turns false. The clip stays in memory. Returns null when there was no sound. */
suspend fun recordRequest(isRecording: StateFlow<Boolean>): ByteArray? {
    val clip = ByteArrayOutputStream()
    try {
        microphone().takeWhile { isRecording.value && clip.size() < MAX_SECONDS * Pcm.BYTES_PER_SECOND }
            .collect(clip::write)
    } catch (_: IOException) {
        return null
    }
    return clip.toByteArray()
}

/** Saaras writes the clip down, then Sarvam 105B turns it into a clear request. */
suspend fun understand(clip: ByteArray, apiKey: String): VoiceResult {
    val heard = when (val result = SaarasClient(apiKey).transcribe(Pcm.toWav(clip))) {
        is Transcription.Failure -> return VoiceResult.Failed(result.message)
        is Transcription.Success -> result
    }
    if (heard.text.isBlank()) return VoiceResult.NothingHeard
    val plan = try {
        CallPlanner(apiKey).plan(heard.text)
    } catch (_: IOException) {
        // The user's own words are enough to make the call.
        CallPlan(heard.text, Language.ofCode(heard.languageCode) ?: Language.HINDI, sayFirst = "")
    }
    return VoiceResult.Understood(plan)
}

private const val MAX_SECONDS = 25
