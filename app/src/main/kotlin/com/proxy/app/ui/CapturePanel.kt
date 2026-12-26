package com.proxy.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.proxy.app.capture.CaptureService
import com.proxy.app.capture.CaptureState
import com.proxy.app.capture.ProxyAccessibilityService
import com.proxy.core.SignalStats
import com.proxy.core.SignalVerdict
import com.proxy.core.clock
import kotlin.math.roundToInt

@Composable
fun CapturePanel(startLabel: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val state by CaptureService.state.collectAsStateWithLifecycle()
    val accessibilityOn by ProxyAccessibilityService.isConnected.collectAsStateWithLifecycle()

    Card(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (val current = state) {
                is CaptureState.Recording -> {
                    Text(
                        "Recording ${clock(current.report.durationMillis)}",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    LevelMeter(current.level)
                    if (current.isSilenced) {
                        Text("Android is silencing this recording.", color = MaterialTheme.colorScheme.error)
                    }
                    Text("Unmuted: ${describe(current.report.unmuted.verdict)}")
                    Text("Muted: ${describe(current.report.muted.verdict)}")
                    Button(onClick = { CaptureService.stop(context) }) { Text("Stop and save") }
                }

                CaptureState.Idle, is CaptureState.Failed -> {
                    if (current is CaptureState.Failed) {
                        Text(current.message, color = MaterialTheme.colorScheme.error)
                    }
                    if (!accessibilityOn) {
                        Text(
                            "The accessibility service is off, so expect silence during a call.",
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    Button(onClick = { CaptureService.start(context) }) { Text(startLabel) }
                    Text(
                        "Test build: the recording is saved on this phone.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}

@Composable
private fun LevelMeter(level: SignalStats) {
    val fraction = ((level.rmsDbfs + METER_RANGE_DB) / METER_RANGE_DB).toFloat().coerceIn(0f, 1f)
    LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
    Text("${level.rmsDbfs.roundToInt()} dBFS", style = MaterialTheme.typography.bodySmall)
}

private fun describe(verdict: SignalVerdict): String = when (verdict) {
    SignalVerdict.NO_AUDIO -> "not tested yet"
    SignalVerdict.BLOCKED -> "all zeros, blocked"
    SignalVerdict.TOO_QUIET -> "almost silent"
    SignalVerdict.SOUND_PRESENT -> "sound present"
}

private const val METER_RANGE_DB = 70.0
