package com.proxy.app.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.proxy.app.R
import com.proxy.app.agent.ApiKeyStore
import com.proxy.app.agent.VoiceResult
import com.proxy.app.agent.recordRequest
import com.proxy.app.agent.understand
import com.proxy.sarvam.CallPlan
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

private enum class Speaking { NO, RECORDING, WRITING_DOWN }

/** One tap starts recording and the next tap ends it. */
@Composable
fun SpeakButton(onUnderstood: (CallPlan) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isRecording = remember { MutableStateFlow(false) }
    var speaking by remember { mutableStateOf(Speaking.NO) }
    var problem by remember { mutableStateOf<Int?>(null) }
    var failure by remember { mutableStateOf<String?>(null) }

    fun start() {
        val apiKey = ApiKeyStore(context).read()
        failure = null
        problem = when {
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) !=
                PackageManager.PERMISSION_GRANTED -> R.string.error_microphone
            apiKey.isEmpty() -> R.string.error_key
            else -> null
        }
        if (problem != null) return
        isRecording.value = true
        speaking = Speaking.RECORDING
        scope.launch {
            val clip = recordRequest(isRecording)
            speaking = Speaking.WRITING_DOWN
            when (val result = clip?.let { understand(it, apiKey) } ?: VoiceResult.NoMicrophone) {
                is VoiceResult.Understood -> onUnderstood(result.plan)
                is VoiceResult.Failed -> failure = result.message
                VoiceResult.NothingHeard -> problem = R.string.speak_nothing
                VoiceResult.NoMicrophone -> problem = R.string.speak_no_microphone
            }
            speaking = Speaking.NO
        }
    }

    val fill = Modifier.fillMaxWidth()
    when (speaking) {
        Speaking.NO -> QuietButton(stringResource(R.string.speak), ::start, fill, icon = R.drawable.ic_mic)
        Speaking.RECORDING -> Status(R.string.speak_stop, Queue.LISTENING, EndRed, Color.White, fill) { isRecording.value = false }
        Speaking.WRITING_DOWN -> Status(
            text = R.string.speak_working,
            queue = Queue.WAITING,
            container = MaterialTheme.colorScheme.surfaceContainerHigh,
            content = MaterialTheme.colorScheme.onSurface,
            modifier = fill,
            onClick = null,
        )
    }
    (problem?.let { stringResource(it) } ?: failure)?.let { Problem(it) }
}

/** Shows that Proxy is listening or working. Without [onClick] there is nothing to tap. */
@Composable
private fun Status(@StringRes text: Int, queue: Queue, container: Color, content: Color, modifier: Modifier, onClick: (() -> Unit)?) {
    Surface(
        onClick = onClick ?: {},
        enabled = onClick != null,
        modifier = modifier.heightIn(min = 54.dp),
        shape = MaterialTheme.shapes.medium,
        color = container,
        contentColor = content,
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            QueueDots(queue, 20.dp)
            Text(stringResource(text), style = MaterialTheme.typography.titleMedium)
        }
    }
}
