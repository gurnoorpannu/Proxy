package com.proxy.app.ui

import android.media.MediaPlayer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.proxy.app.BuildConfig
import com.proxy.app.capture.CaptureService
import com.proxy.app.capture.CaptureState
import com.proxy.app.capture.Recording
import com.proxy.app.capture.RecordingStore
import com.proxy.app.speech.SaarasClient
import com.proxy.core.Transcription
import com.proxy.core.Wav
import com.proxy.core.clock
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun RecordingsScreen() {
    val context = LocalContext.current
    val store = remember { RecordingStore(context) }
    val capture by CaptureService.state.collectAsStateWithLifecycle()
    val isRecording = capture is CaptureState.Recording
    var recordings by remember { mutableStateOf(emptyList<Recording>()) }
    var deletions by remember { mutableIntStateOf(0) }
    LaunchedEffect(isRecording, deletions) {
        recordings = if (isRecording) emptyList() else withContext(Dispatchers.IO) { store.list() }
    }

    if (isRecording) Text("Recording now. Stop it to see it here.")
    else if (recordings.isEmpty()) Text("No recordings yet.")
    recordings.forEach { recording ->
        key(recording.wav.name) {
            RecordingCard(recording, onDelete = {
                store.delete(recording)
                deletions++
            })
        }
    }
}

@Composable
private fun RecordingCard(recording: Recording, onDelete: () -> Unit) {
    val scope = rememberCoroutineScope()
    var startMillis by remember { mutableFloatStateOf(0f) }
    var result by remember { mutableStateOf<String?>(null) }
    var isSending by remember { mutableStateOf(false) }
    val lastStart = (recording.durationMillis - SaarasClient.MAX_CLIP_MILLIS).coerceAtLeast(0)
    val clipEnd = (startMillis.toLong() + SaarasClient.MAX_CLIP_MILLIS).coerceAtMost(recording.durationMillis)

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(recording.wav.nameWithoutExtension, style = MaterialTheme.typography.titleMedium)
            recording.report?.let {
                SelectionContainer { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PlayButton(recording)
                TextButton(onClick = onDelete) { Text("Delete") }
            }
            if (lastStart > 0) {
                Text("Clip starts at ${clock(startMillis.toLong())}")
                Slider(startMillis, { startMillis = it }, valueRange = 0f..lastStart.toFloat())
            }
            Button(
                enabled = !isSending,
                onClick = {
                    isSending = true
                    result = null
                    scope.launch {
                        result = send(recording, startMillis.toLong())
                        isSending = false
                    }
                },
            ) {
                Text(if (isSending) "Sending" else "Send ${clock(startMillis.toLong())} to ${clock(clipEnd)} to Saaras")
            }
            Text(
                "This uploads that part of the call audio to Sarvam AI to turn it into text.",
                style = MaterialTheme.typography.bodySmall,
            )
            result?.let { SelectionContainer { Text(it) } }
        }
    }
}

@Composable
private fun PlayButton(recording: Recording) {
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    DisposableEffect(Unit) { onDispose { player?.release() } }
    OutlinedButton(onClick = {
        val playing = player
        if (playing != null) {
            playing.release()
            player = null
        } else {
            player = MediaPlayer().apply {
                setDataSource(recording.wav.path)
                setOnCompletionListener {
                    it.release()
                    player = null
                }
                prepare()
                start()
            }
        }
    }) { Text(if (player == null) "Play" else "Stop") }
}

private suspend fun send(recording: Recording, startMillis: Long): String {
    if (BuildConfig.SARVAM_API_KEY.isEmpty()) {
        return "Add sarvam.api.key to local.properties and install the app again."
    }
    val clip = try {
        withContext(Dispatchers.IO) { Wav.clip(recording.wav, startMillis, SaarasClient.MAX_CLIP_MILLIS) }
    } catch (e: IOException) {
        return "Could not read the recording: ${e.message}"
    }
    return when (val reply = SaarasClient(BuildConfig.SARVAM_API_KEY).transcribe(clip)) {
        is Transcription.Success ->
            if (reply.text.isBlank()) "Saaras heard no words." else "${reply.languageCode ?: "unknown"}: ${reply.text}"
        is Transcription.Failure -> reply.message
    }
}
