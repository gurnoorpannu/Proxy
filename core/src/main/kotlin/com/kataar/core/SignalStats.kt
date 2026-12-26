package com.kataar.core

import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.sqrt

enum class SignalVerdict {
    NO_AUDIO,

    /** Every sample is exactly zero. A live microphone never does this, so the system blocked it. */
    BLOCKED,
    TOO_QUIET,

    /** Loud enough to hold speech. Only listening to it proves that it does. */
    SOUND_PRESENT,
}

data class SignalStats(
    val samples: Long = 0,
    val zeroSamples: Long = 0,
    val peak: Int = 0,
    val sumOfSquares: Double = 0.0,
) {
    val durationMillis: Long get() = samples * 1000 / Pcm.SAMPLE_RATE
    val rmsDbfs: Double get() = if (samples == 0L) FLOOR_DBFS else toDbfs(sqrt(sumOfSquares / samples))
    val peakDbfs: Double get() = toDbfs(peak.toDouble())
    val zeroPercent: Double get() = if (samples == 0L) 0.0 else 100.0 * zeroSamples / samples

    val verdict: SignalVerdict
        get() = when {
            samples == 0L -> SignalVerdict.NO_AUDIO
            peak == 0 -> SignalVerdict.BLOCKED
            peakDbfs < QUIET_PEAK_DBFS -> SignalVerdict.TOO_QUIET
            else -> SignalVerdict.SOUND_PRESENT
        }

    operator fun plus(other: SignalStats) = SignalStats(
        samples = samples + other.samples,
        zeroSamples = zeroSamples + other.zeroSamples,
        peak = max(peak, other.peak),
        sumOfSquares = sumOfSquares + other.sumOfSquares,
    )

    companion object {
        const val FLOOR_DBFS = -96.0
        const val QUIET_PEAK_DBFS = -50.0

        fun of(buffer: ShortArray, count: Int = buffer.size): SignalStats {
            var zeros = 0L
            var peak = 0
            var squares = 0.0
            for (i in 0 until count) {
                val sample = buffer[i].toInt()
                if (sample == 0) zeros++
                peak = max(peak, abs(sample))
                squares += sample.toDouble() * sample
            }
            return SignalStats(count.toLong(), zeros, peak, squares)
        }

        private fun toDbfs(amplitude: Double): Double =
            if (amplitude <= 0.0) FLOOR_DBFS else max(FLOOR_DBFS, 20 * log10(amplitude / 32768.0))
    }
}
