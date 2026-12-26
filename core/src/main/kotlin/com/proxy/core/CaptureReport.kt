package com.proxy.core

import java.util.Locale

data class CaptureEvent(val atMillis: Long, val text: String)

/** What one recording proved. It never holds the phone number, so it is safe to share. */
data class CaptureReport(
    val device: String,
    val unmuted: SignalStats = SignalStats(),
    val muted: SignalStats = SignalStats(),
    val silencedByAndroid: Boolean = false,
    val events: List<CaptureEvent> = emptyList(),
    private val settling: SignalStats = SignalStats(),
    private val settledAtMillis: Long = 0,
    private val wasMuted: Boolean? = null,
) {
    val durationMillis: Long
        get() = unmuted.durationMillis + muted.durationMillis + settling.durationMillis

    /** Sets aside the first second after a mute change, because it still holds audio from before it. */
    fun add(stats: SignalStats, isMuted: Boolean): CaptureReport {
        val changed = wasMuted != null && wasMuted != isMuted
        val settledAt = if (changed) durationMillis + SETTLE_MILLIS else settledAtMillis
        val next = copy(wasMuted = isMuted, settledAtMillis = settledAt)
        return when {
            durationMillis < settledAt -> next.copy(settling = settling + stats)
            isMuted -> next.copy(muted = muted + stats)
            else -> next.copy(unmuted = unmuted + stats)
        }
    }

    fun log(text: String): CaptureReport = copy(events = events + CaptureEvent(durationMillis, text))

    fun toText(): String = buildString {
        appendLine("Proxy capture report")
        appendLine("Device: $device")
        appendLine("Length: ${clock(durationMillis)}")
        appendLine("Android reported silencing: ${if (silencedByAndroid) "yes" else "no"}")
        appendLine("Unmuted: ${describe(unmuted)}")
        appendLine("Muted: ${describe(muted)}")
        events.forEach { appendLine("${clock(it.atMillis)} ${it.text}") }
    }

    private fun describe(stats: SignalStats): String =
        if (stats.samples == 0L) "not tested"
        else String.format(
            Locale.ROOT,
            "%s, %s, average %.1f dBFS, peak %.1f dBFS, %.1f%% zeros",
            stats.verdict, clock(stats.durationMillis), stats.rmsDbfs, stats.peakDbfs, stats.zeroPercent,
        )

    private companion object {
        const val SETTLE_MILLIS = 1000L
    }
}

fun clock(millis: Long): String =
    String.format(Locale.ROOT, "%d:%02d", millis / 60_000, millis / 1000 % 60)
