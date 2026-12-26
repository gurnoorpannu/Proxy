package com.kataar.core

import java.util.Locale

data class CaptureEvent(val atMillis: Long, val text: String)

/** What one recording proved. It never holds the phone number, so it is safe to share. */
data class CaptureReport(
    val device: String,
    val unmuted: SignalStats = SignalStats(),
    val muted: SignalStats = SignalStats(),
    val silencedByAndroid: Boolean = false,
    val events: List<CaptureEvent> = emptyList(),
) {
    val durationMillis: Long get() = unmuted.durationMillis + muted.durationMillis

    fun add(stats: SignalStats, isMuted: Boolean): CaptureReport =
        if (isMuted) copy(muted = muted + stats) else copy(unmuted = unmuted + stats)

    fun log(text: String): CaptureReport = copy(events = events + CaptureEvent(durationMillis, text))

    fun toText(): String = buildString {
        appendLine("Kataar capture report")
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
}

fun clock(millis: Long): String =
    String.format(Locale.ROOT, "%d:%02d", millis / 60_000, millis / 1000 % 60)
